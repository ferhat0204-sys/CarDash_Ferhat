package com.ferhat.cardash.auto

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.ferhat.cardash.data.RadioRepository
import com.ferhat.cardash.model.MediaState
import com.ferhat.cardash.model.RadioStation
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Tekil, kesintiye dayanikli canli radyo oynatma ve Android Auto medya servisi.
 *  - Ilk acilista otomatik oynatma KAPALIDIR (onPlaybackResumption engellenir).
 *  - AudioFocus tam yonetimi (Spotify / YouTube / arama acilinca otomatik durur).
 *  - Buyuk ag tamponu (DefaultLoadControl) + WAKE_MODE_NETWORK.
 *  - Radyo 7 gibi canli akislarda kopma olursa yedek akisa (backupUrl) gecip otomatik baglanir.
 *  - Calan radyonun adini radioNowPlaying StateFlow ile HUD ekranina dogrudan bildirir.
 */
@UnstableApi
class CarDashMediaLibraryService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null

    private var reconnectJob: Job? = null
    private var retryAttempt = 0
    private var usingBackup = false
    private var userWantsPlay = false
    private var currentStation: RadioStation? = null

    @Volatile
    private var cachedStations: List<RadioStation> = RadioRepository.popularTurkishStations

    override fun onCreate() {
        super.onCreate()
        activeInstance = this

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("CarDash-Android/0.3")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpFactory)

        // Arac ve DHU icin daha istikrarli canli akis tamponu
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 20_000,
                /* maxBufferMs = */ 60_000,
                /* bufferForPlaybackMs = */ 3_500,
                /* bufferForPlaybackAfterRebufferMs = */ 6_000
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        // Acilista kendi kendine medya calmasin
        exoPlayer.playWhenReady = false
        exoPlayer.addListener(playerListener)
        player = exoPlayer

        mediaLibrarySession = MediaLibrarySession.Builder(this, exoPlayer, LibraryCallback())
            .build()

        serviceScope.launch {
            cachedStations = RadioRepository.fetchTurkishStations(limit = 40)
        }
    }

    private fun publishRadioState(isBuffering: Boolean = false) {
        val station = currentStation
        val exo = player
        if (station == null) {
            _radioNowPlaying.value = MediaState(hasPermission = true)
            return
        }
        val playing = exo?.isPlaying == true
        val subtitle = when {
            isBuffering -> "Bağlanıyor…"
            playing -> station.tags.ifBlank { "Canlı Radyo" }
            else -> "Duraklatıldı"
        }
        _radioNowPlaying.value = MediaState(
            title = station.name,
            artist = subtitle,
            sourceApp = "Canlı Radyo",
            packageName = packageName,
            isPlaying = playing || isBuffering,
            hasPermission = true
        )
    }

    private val playerListener = object : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem != null) {
                val url = mediaItem.localConfiguration?.uri?.toString()
                    ?: mediaItem.mediaId.removePrefix(STATION_PREFIX)
                val matched = cachedStations.firstOrNull { it.url == url || it.backupUrl == url }
                    ?: RadioRepository.findByUrl(url)
                if (matched != null) {
                    currentStation = matched
                    usingBackup = (url == matched.backupUrl)
                }
                retryAttempt = 0
                publishRadioState(isBuffering = userWantsPlay)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            publishRadioState(isBuffering = player?.playbackState == Player.STATE_BUFFERING)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            when (reason) {
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> {
                    userWantsPlay = false
                    cancelReconnect()
                }
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> {
                    userWantsPlay = false
                    cancelReconnect()
                }
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> {
                    userWantsPlay = playWhenReady
                    if (!playWhenReady) {
                        cancelReconnect()
                    } else {
                        retryAttempt = 0
                    }
                }
                else -> {
                    if (!playWhenReady) cancelReconnect()
                }
            }
            publishRadioState(isBuffering = userWantsPlay && player?.isPlaying != true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> publishRadioState(isBuffering = userWantsPlay)
                Player.STATE_READY -> {
                    if (player?.isPlaying == true) {
                        retryAttempt = 0
                        cancelReconnect()
                    }
                    publishRadioState(isBuffering = false)
                }
                Player.STATE_ENDED -> {
                    if (userWantsPlay && currentStation != null) {
                        scheduleReconnect()
                    } else {
                        publishRadioState(isBuffering = false)
                    }
                }
                Player.STATE_IDLE -> publishRadioState(isBuffering = false)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (userWantsPlay && currentStation != null) {
                scheduleReconnect()
            } else {
                publishRadioState(isBuffering = false)
            }
        }
    }

    private fun scheduleReconnect() {
        val station = currentStation ?: return
        if (retryAttempt >= RETRY_DELAYS_MS.size) {
            publishRadioState(isBuffering = false)
            return
        }
        val delayMs = RETRY_DELAYS_MS[retryAttempt]
        retryAttempt += 1

        // Ilk denemede ayni akista kisa bekle, sonraki denemelerde yedek akisa gec
        val targetUrl = if (!station.backupUrl.isNullOrBlank() && retryAttempt >= 2) {
            usingBackup = !usingBackup
            if (usingBackup) station.backupUrl else station.url
        } else {
            if (usingBackup && !station.backupUrl.isNullOrBlank()) station.backupUrl else station.url
        }

        cancelReconnect()
        publishRadioState(isBuffering = true)
        reconnectJob = serviceScope.launch {
            delay(delayMs)
            val exo = player ?: return@launch
            if (!userWantsPlay) return@launch
            val item = station.toMediaItem(overrideUrl = targetUrl)
            exo.setMediaItem(item)
            exo.prepare()
            exo.playWhenReady = true
        }
    }

    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) {
            userWantsPlay = false
            cancelReconnect()
            exo.pause()
        } else if (currentStation != null) {
            userWantsPlay = true
            retryAttempt = 0
            exo.prepare()
            exo.play()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onDestroy() {
        cancelReconnect()
        serviceScope.cancel()
        if (activeInstance === this) activeInstance = null
        mediaLibrarySession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaLibrarySession = null
        player = null
        super.onDestroy()
    }

    private fun buildRootItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(ROOT_ID)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("CarDash Radyo")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()

    private fun buildFolderItem(id: String, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()

    private fun RadioStation.toMediaItem(overrideUrl: String = url): MediaItem =
        MediaItem.Builder()
            .setMediaId(STATION_PREFIX + url)
            .setUri(Uri.parse(overrideUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(name)
                    .setArtist(tags.ifBlank { "Canlı Yayın • $country" })
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build()
            )
            .build()

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        // Android Auto baglandiginda kendi kendine radyo baslatmasini engelle
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            return Futures.immediateFailedFuture(
                UnsupportedOperationException("Açılışta otomatik oynatma devre dışı")
            )
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            return Futures.immediateFuture(LibraryResult.ofItem(buildRootItem(), params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return when (parentId) {
                ROOT_ID -> Futures.immediateFuture(
                    LibraryResult.ofItemList(
                        ImmutableList.of(
                            buildFolderItem(FOLDER_POPULAR, "Popüler Radyolar (TR)"),
                            buildFolderItem(FOLDER_ALL, "Tüm Canlı Radyolar")
                        ),
                        params
                    )
                )

                FOLDER_POPULAR -> {
                    val items = ImmutableList.copyOf(
                        RadioRepository.popularTurkishStations.map { it.toMediaItem() }
                    )
                    Futures.immediateFuture(LibraryResult.ofItemList(items, params))
                }

                FOLDER_ALL -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    serviceScope.launch {
                        val stations = if (cachedStations.size <= RadioRepository.popularTurkishStations.size) {
                            RadioRepository.fetchTurkishStations(limit = 40).also {
                                cachedStations = it
                            }
                        } else {
                            cachedStations
                        }
                        val items = ImmutableList.copyOf(stations.map { it.toMediaItem() })
                        future.set(LibraryResult.ofItemList(items, params))
                    }
                    future
                }

                else -> Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                )
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            return when (mediaId) {
                ROOT_ID -> Futures.immediateFuture(LibraryResult.ofItem(buildRootItem(), null))
                FOLDER_POPULAR -> Futures.immediateFuture(
                    LibraryResult.ofItem(buildFolderItem(FOLDER_POPULAR, "Popüler Radyolar (TR)"), null)
                )
                FOLDER_ALL -> Futures.immediateFuture(
                    LibraryResult.ofItem(buildFolderItem(FOLDER_ALL, "Tüm Canlı Radyolar"), null)
                )
                else -> {
                    val url = mediaId.removePrefix(STATION_PREFIX)
                    val station = cachedStations.firstOrNull { it.url == url || it.backupUrl == url }
                    if (station != null) {
                        Futures.immediateFuture(LibraryResult.ofItem(station.toMediaItem(), null))
                    } else {
                        Futures.immediateFuture(
                            LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                        )
                    }
                }
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                val rawUrl = item.mediaId.removePrefix(STATION_PREFIX)
                val station = cachedStations.firstOrNull { it.url == rawUrl || it.backupUrl == rawUrl }
                    ?: RadioRepository.findByUrl(rawUrl)
                when {
                    station != null -> {
                        currentStation = station
                        userWantsPlay = true
                        retryAttempt = 0
                        usingBackup = false
                        publishRadioState(isBuffering = true)
                        station.toMediaItem()
                    }
                    item.localConfiguration?.uri != null -> {
                        userWantsPlay = true
                        retryAttempt = 0
                        item
                    }
                    rawUrl.startsWith("http") -> {
                        userWantsPlay = true
                        retryAttempt = 0
                        item.buildUpon().setUri(Uri.parse(rawUrl)).build()
                    }
                    else -> item
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
        }
    }

    companion object {
        const val ROOT_ID = "cardash_root"
        const val FOLDER_POPULAR = "cardash_popular_tr"
        const val FOLDER_ALL = "cardash_all_tr"
        const val STATION_PREFIX = "station:"
        private val RETRY_DELAYS_MS = longArrayOf(1_500L, 2_500L, 4_000L, 6_000L, 10_000L, 15_000L)

        private val _radioNowPlaying = MutableStateFlow(MediaState())
        val radioNowPlaying: StateFlow<MediaState> = _radioNowPlaying.asStateFlow()

        @Volatile
        var activeInstance: CarDashMediaLibraryService? = null
            private set
    }
}
