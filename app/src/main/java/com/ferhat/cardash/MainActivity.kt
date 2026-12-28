package com.ferhat.cardash

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.ferhat.cardash.data.LocationSpeedManager
import com.ferhat.cardash.data.RadioPlayerManager
import com.ferhat.cardash.data.RadioRepository
import com.ferhat.cardash.service.CarMediaNotificationListener
import com.ferhat.cardash.ui.CarDashScreen
import com.ferhat.cardash.ui.theme.CarDashTheme
import com.ferhat.cardash.util.AppLauncher
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {

    private lateinit var locationManager: LocationSpeedManager
    private lateinit var radioPlayer: RadioPlayerManager
    private var selectedVideoUri by mutableStateOf<Uri?>(null)

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            locationManager.start(granted)
        }

    private val pickVideoLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                selectedVideoUri = uri
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        locationManager = LocationSpeedManager(this)
        radioPlayer = RadioPlayerManager(this)

        requestLocationAndStart()
        loadRadioStations()

        setContent {
            CarDashTheme {
                val locationState by locationManager.state.collectAsState()
                val mediaState by CarMediaNotificationListener.mediaState.collectAsState()
                val radioState by radioPlayer.state.collectAsState()

                CarDashScreen(
                    locationState = locationState,
                    mediaState = mediaState,
                    radioState = radioState,
                    selectedVideoUri = selectedVideoUri,
                    onMediaPlayPause = { CarMediaNotificationListener.instance?.playPause() },
                    onMediaPrev = { CarMediaNotificationListener.instance?.skipPrevious() },
                    onMediaNext = { CarMediaNotificationListener.instance?.skipNext() },
                    onOpenNotificationPermission = {
                        AppLauncher.openNotificationListenerSettings(this)
                    },
                    onOpenSpotify = { AppLauncher.openSpotify(this) },
                    onOpenYouTubeMusic = { AppLauncher.openYouTubeMusic(this) },
                    onOpenYouTube = { AppLauncher.openYouTube(this) },
                    onPlayRadioStation = { radioPlayer.playStation(it) },
                    onToggleRadioPlayPause = { radioPlayer.togglePlayPause() },
                    onStopRadio = { radioPlayer.stop() },
                    onRefreshRadio = { loadRadioStations() },
                    onPickLocalVideo = { pickVideoLauncher.launch(arrayOf("video/*")) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        CarMediaNotificationListener.updatePermissionFlag(this)
        locationManager.start(hasLocationPermission())
    }

    override fun onDestroy() {
        locationManager.stop()
        radioPlayer.release()
        super.onDestroy()
    }

    private fun loadRadioStations() {
        lifecycleScope.launch {
            val stations = RadioRepository.fetchTurkishStations()
            radioPlayer.setStations(stations)
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun requestLocationAndStart() {
        if (hasLocationPermission()) {
            locationManager.start(true)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
