package com.ferhat.cardash.auto

import android.Manifest
import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.ferhat.cardash.R
import com.ferhat.cardash.data.LocationSpeedManager
import com.ferhat.cardash.model.MediaState
import com.ferhat.cardash.service.CarMediaNotificationListener
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Android Auto ana ekrani: NavigationTemplate + dijital cluster HUD Surface.
 * Alt bardaki medya bilgisi onceligi:
 *   1) CarDash Radyo caliyorsa -> dogrudan radyonun adi (ornegin Radyo 7)
 *   2) Spotify / YT Music vb. gercekten caliyorsa -> calan sarki
 *   3) Hicbiri calmiyorsa -> son duraklatilan radyo veya "CarDash • Hazır"
 *      (eski Chrome/YouTube video basligi ekrana takili kalmaz!)
 */
@OptIn(UnstableApi::class)
class CarDashboardScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val surfaceRenderer = CarHudSurfaceRenderer(carContext)
    private val locationManager = LocationSpeedManager(carContext)

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        surfaceRenderer.register()
        val hasLoc = hasLocationPermission()
        locationManager.start(hasLoc)

        lifecycleScope.launch {
            locationManager.state.collectLatest { loc ->
                surfaceRenderer.updateLocation(loc)
            }
        }
        lifecycleScope.launch {
            combine(
                CarDashMediaLibraryService.radioNowPlaying,
                CarMediaNotificationListener.mediaState
            ) { radio, external ->
                resolveDisplayedMedia(radio, external)
            }.collectLatest { chosen ->
                surfaceRenderer.updateMedia(chosen)
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        locationManager.stop()
        surfaceRenderer.unregister()
    }

    override fun onGetTemplate(): Template {
        val radioAction = Action.Builder()
            .setTitle("Radyo")
            .setIcon(
                CarIcon.Builder(
                    IconCompat.createWithResource(carContext, R.drawable.ic_auto_radio)
                ).build()
            )
            .setOnClickListener {
                screenManager.push(CarRadioListScreen(carContext))
            }
            .build()

        val mediaAction = Action.Builder()
            .setTitle("Medya")
            .setIcon(
                CarIcon.Builder(
                    IconCompat.createWithResource(carContext, R.drawable.ic_auto_music)
                ).build()
            )
            .setOnClickListener {
                screenManager.push(CarMediaInfoScreen(carContext))
            }
            .build()

        val actionStrip = ActionStrip.Builder()
            .addAction(radioAction)
            .addAction(mediaAction)
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .build()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            carContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            carContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    companion object {
        fun resolveDisplayedMedia(radio: MediaState, external: MediaState): MediaState {
            val hasRadioStation = radio.sourceApp.isNotBlank() && radio.title.isNotBlank()
            return when {
                hasRadioStation && radio.isPlaying -> radio
                external.isPlaying && external.title != "Çalan medya yok" -> external
                hasRadioStation -> radio
                else -> MediaState(
                    title = "CarDash • Hazır",
                    artist = "Radyo veya Spotify seçin",
                    sourceApp = "",
                    isPlaying = false,
                    hasPermission = external.hasPermission
                )
            }
        }
    }
}
