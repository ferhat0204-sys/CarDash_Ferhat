package com.ferhat.cardash.auto

import android.content.ComponentName
import androidx.annotation.OptIn
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ferhat.cardash.data.RadioRepository
import com.ferhat.cardash.model.RadioStation
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

/**
 * Android Auto uzerinde tum populer ve API radyo istasyonlarini sayfalayarak listeler.
 * 6 satir siniri olan arac ekranlarinda bile tum kanallara (Radyo 7, Kral FM vb.) ulasilabilir.
 */
@OptIn(UnstableApi::class)
class CarRadioListScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private var stations: List<RadioStation> = RadioRepository.popularTurkishStations
    private var currentPage = 0
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        val token = SessionToken(
            carContext,
            ComponentName(carContext, CarDashMediaLibraryService::class.java)
        )
        val future = MediaController.Builder(carContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                mediaController = runCatching { future.get() }.getOrNull()
            },
            ContextCompat.getMainExecutor(carContext)
        )

        lifecycleScope.launch {
            stations = RadioRepository.fetchTurkishStations(limit = 40)
            invalidate()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    override fun onGetTemplate(): Template {
        val totalPages = ((stations.size + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
        val safePage = currentPage.coerceIn(0, totalPages - 1)
        val from = safePage * PAGE_SIZE
        val to = (from + PAGE_SIZE).coerceAtMost(stations.size)
        val pageItems = stations.subList(from, to)

        val listBuilder = ItemList.Builder()
        pageItems.forEach { station ->
            val subtitle = buildString {
                append(station.tags.ifBlank { "Canlı Radyo • ${station.country}" })
                if (!station.backupUrl.isNullOrBlank()) append(" • Yedekli")
            }
            listBuilder.addItem(
                Row.Builder()
                    .setTitle(station.name)
                    .addText(subtitle)
                    .setOnClickListener { playStation(station) }
                    .build()
            )
        }

        // Sayfalama kontrolleri (toplam <= 6 satir kuralina uyumlu)
        if (safePage < totalPages - 1) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Sonraki Sayfa → (${safePage + 2}/$totalPages)")
                    .setOnClickListener {
                        currentPage = safePage + 1
                        invalidate()
                    }
                    .build()
            )
        } else if (safePage > 0) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("← Başa Dön (1/$totalPages)")
                    .setOnClickListener {
                        currentPage = 0
                        invalidate()
                    }
                    .build()
            )
        }

        return ListTemplate.Builder()
            .setTitle("Canlı Radyolar (${safePage + 1}/$totalPages)")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }

    private fun playStation(station: RadioStation) {
        val controller = mediaController
        if (controller == null) {
            CarToast.makeText(carContext, "Radyo servisine bağlanılıyor...", CarToast.LENGTH_SHORT)
                .show()
            return
        }
        val item = MediaItem.Builder()
            .setMediaId(CarDashMediaLibraryService.STATION_PREFIX + station.url)
            .setUri(station.url)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(station.name)
                    .setArtist(station.tags.ifBlank { "Canlı Yayın" })
                    .build()
            )
            .build()
        controller.setMediaItem(item)
        controller.prepare()
        controller.play()
        CarToast.makeText(carContext, "${station.name} başlatıldı", CarToast.LENGTH_SHORT).show()
    }

    companion object {
        private const val PAGE_SIZE = 5
    }
}
