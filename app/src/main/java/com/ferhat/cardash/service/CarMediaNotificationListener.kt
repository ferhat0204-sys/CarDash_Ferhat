package com.ferhat.cardash.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.ferhat.cardash.model.MediaState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Spotify, YouTube Music, VLC veya tarayicida calan aktif medya oturumlarini dinler.
 * Kullanici Ayarlar -> Bildirim Erisimi kismindan CarDash'e izin verdiginde devreye girer.
 */
class CarMediaNotificationListener : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateActiveController(controllers)
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushState()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        attachSessionListener()
    }

    override fun onListenerDisconnected() {
        detachSessionListener()
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        detachSessionListener()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun attachSessionListener() {
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        sessionManager = manager
        val component = ComponentName(this, CarMediaNotificationListener::class.java)
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            updateActiveController(manager.getActiveSessions(component))
        }
    }

    private fun detachSessionListener() {
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        sessionManager?.let { manager ->
            runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
        }
        sessionManager = null
    }

    private fun updateActiveController(controllers: List<MediaController>?) {
        val list = controllers.orEmpty()
        // Oncelik: su an calan oturum, yoksa ilk aktif oturum
        val chosen = list.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: list.firstOrNull()

        if (chosen?.sessionToken != activeController?.sessionToken) {
            activeController?.unregisterCallback(controllerCallback)
            activeController = chosen
            activeController?.registerCallback(controllerCallback)
        }
        pushState()
    }

    private fun pushState() {
        val controller = activeController
        if (controller == null) {
            _mediaState.value = MediaState(hasPermission = true)
            return
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Bilinmeyen parça"
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: friendlyAppName(controller.packageName)
        val artwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING

        _mediaState.value = MediaState(
            title = title,
            artist = artist,
            sourceApp = friendlyAppName(controller.packageName),
            packageName = controller.packageName,
            isPlaying = playing,
            artwork = artwork,
            hasPermission = true
        )
    }

    private fun friendlyAppName(pkg: String): String = when (pkg) {
        "com.spotify.music" -> "Spotify"
        "com.google.android.apps.youtube.music" -> "YouTube Music"
        "com.google.android.youtube" -> "YouTube"
        "org.schabi.newpipe" -> "NewPipe"
        "com.github.libretube" -> "LibreTube"
        packageName -> "CarDash Radyo"
        else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }

    fun playPause() {
        val controller = activeController ?: return
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) controller.transportControls.pause() else controller.transportControls.play()
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun refresh() {
        val component = ComponentName(this, CarMediaNotificationListener::class.java)
        runCatching {
            updateActiveController(sessionManager?.getActiveSessions(component))
        }
    }

    companion object {
        private val _mediaState = MutableStateFlow(MediaState())
        val mediaState: StateFlow<MediaState> = _mediaState.asStateFlow()

        @Volatile
        var instance: CarMediaNotificationListener? = null
            private set

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            return enabled.contains(context.packageName)
        }

        fun updatePermissionFlag(context: Context) {
            val granted = isNotificationAccessEnabled(context)
            _mediaState.value = _mediaState.value.copy(hasPermission = granted)
            if (granted) instance?.refresh()
        }
    }
}
