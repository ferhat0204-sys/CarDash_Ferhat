package com.ferhat.cardash.data

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ferhat.cardash.auto.CarDashMediaLibraryService
import com.ferhat.cardash.model.RadioState
import com.ferhat.cardash.model.RadioStation
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Telefon arayuzu (MainActivity) icin ayri bir ExoPlayer acmak yerine dogrudan
 * CarDashMediaLibraryService'e MediaController ile baglanir.
 * Boylece hem telefon hem Android Auto TEK oynatici paylasir; cift ses ve cakisma olmaz.
 */
@UnstableApi
class RadioPlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _state = MutableStateFlow(
        RadioState(stations = RadioRepository.popularTurkishStations)
    )
    val state: StateFlow<RadioState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromController()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController()
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                error = "Bağlantı koptu, yeniden deneniyor..."
            )
        }
    }

    init {
        connect()
    }

    private fun connect() {
        val token = SessionToken(
            appContext,
            ComponentName(appContext, CarDashMediaLibraryService::class.java)
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val ctrl = runCatching { future.get() }.getOrNull() ?: return@addListener
                controller = ctrl
                ctrl.addListener(listener)
                syncFromController()
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    private fun syncFromController() {
        val ctrl = controller ?: return
        val currentItem = ctrl.currentMediaItem
        val url = currentItem?.mediaId?.removePrefix(CarDashMediaLibraryService.STATION_PREFIX)
            ?: currentItem?.localConfiguration?.uri?.toString()
        val matched = if (url != null) {
            _state.value.stations.firstOrNull { it.url == url || it.backupUrl == url }
                ?: RadioRepository.findByUrl(url)
        } else {
            null
        }
        val buffering = ctrl.playbackState == Player.STATE_BUFFERING
        _state.value = _state.value.copy(
            currentStation = matched ?: _state.value.currentStation,
            isPlaying = ctrl.isPlaying,
            isBuffering = buffering,
            error = if (ctrl.isPlaying || buffering) null else _state.value.error
        )
    }

    fun setStations(stations: List<RadioStation>) {
        _state.value = _state.value.copy(stations = stations)
    }

    fun playStation(station: RadioStation) {
        val ctrl = controller ?: return
        _state.value = _state.value.copy(
            currentStation = station,
            error = null,
            isBuffering = true
        )
        val item = MediaItem.Builder()
            .setMediaId(CarDashMediaLibraryService.STATION_PREFIX + station.url)
            .setUri(Uri.parse(station.url))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(station.name)
                    .setArtist(station.tags.ifBlank { "Canlı Yayın" })
                    .build()
            )
            .build()
        ctrl.setMediaItem(item)
        ctrl.prepare()
        ctrl.play()
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        val current = _state.value.currentStation ?: _state.value.stations.firstOrNull()
        if (ctrl.mediaItemCount == 0 && current != null) {
            playStation(current)
            return
        }
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            ctrl.prepare()
            ctrl.play()
        }
    }

    fun stop() {
        controller?.run {
            pause()
            stop()
            clearMediaItems()
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = false,
            error = null
        )
    }

    fun release() {
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }
}
