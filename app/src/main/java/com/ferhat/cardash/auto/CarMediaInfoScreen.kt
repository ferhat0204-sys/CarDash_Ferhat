package com.ferhat.cardash.auto

import androidx.annotation.OptIn
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.ferhat.cardash.model.MediaState
import com.ferhat.cardash.service.CarMediaNotificationListener
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Calan radyo (ornegin Radyo 7) veya Spotify / YouTube Music oturumunun bilgisini gosterir.
 */
@OptIn(UnstableApi::class)
class CarMediaInfoScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private var mediaState = MediaState()

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        lifecycleScope.launch {
            combine(
                CarDashMediaLibraryService.radioNowPlaying,
                CarMediaNotificationListener.mediaState
            ) { radio, external ->
                CarDashboardScreen.resolveDisplayedMedia(radio, external)
            }.collectLatest { state ->
                if (state.title != mediaState.title ||
                    state.artist != mediaState.artist ||
                    state.sourceApp != mediaState.sourceApp ||
                    state.isPlaying != mediaState.isPlaying ||
                    state.hasPermission != mediaState.hasPermission
                ) {
                    mediaState = state
                    invalidate()
                }
            }
        }
    }

    override fun onGetTemplate(): Template {
        val isRadio = mediaState.sourceApp == "Canlı Radyo"
        val statusText = when {
            isRadio && mediaState.isPlaying -> "Çalıyor • ${mediaState.title}"
            isRadio -> "Duraklatıldı • ${mediaState.title}"
            mediaState.isPlaying -> "Çalıyor • ${mediaState.sourceApp}"
            !mediaState.hasPermission -> "Bildirim erişimini telefondan açın"
            else -> "Beklemede"
        }

        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(mediaState.title)
                    .addText(mediaState.artist)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("Durum")
                    .addText(statusText)
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (mediaState.isPlaying) "Duraklat" else "Oynat")
                    .setBackgroundColor(CarColor.BLUE)
                    .setOnClickListener {
                        if (isRadio) {
                            CarDashMediaLibraryService.activeInstance?.togglePlayPause()
                        } else {
                            CarMediaNotificationListener.instance?.playPause()
                        }
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (isRadio) "Radyolar" else "Sonraki")
                    .setOnClickListener {
                        if (isRadio) {
                            screenManager.push(CarRadioListScreen(carContext))
                        } else {
                            CarMediaNotificationListener.instance?.skipNext()
                        }
                    }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setTitle("Medya Kontrolü")
            .setHeaderAction(Action.BACK)
            .build()
    }
}
