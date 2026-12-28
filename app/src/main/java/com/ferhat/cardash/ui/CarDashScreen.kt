package com.ferhat.cardash.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ferhat.cardash.model.ActivePanel
import com.ferhat.cardash.model.DrivingSafety
import com.ferhat.cardash.model.LocationState
import com.ferhat.cardash.model.MediaState
import com.ferhat.cardash.model.RadioState
import com.ferhat.cardash.model.RadioStation
import com.ferhat.cardash.ui.components.MediaControlCard
import com.ferhat.cardash.ui.components.OsmMapPanel
import com.ferhat.cardash.ui.components.QuickAppsRow
import com.ferhat.cardash.ui.components.RadioPanel
import com.ferhat.cardash.ui.components.SpeedometerCard
import com.ferhat.cardash.ui.components.TopStatusBar
import com.ferhat.cardash.ui.components.VideoPanel
import com.ferhat.cardash.ui.theme.DashColors

@Composable
fun CarDashScreen(
    locationState: LocationState,
    mediaState: MediaState,
    radioState: RadioState,
    selectedVideoUri: Uri?,
    onMediaPlayPause: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenNotificationPermission: () -> Unit,
    onOpenSpotify: () -> Unit,
    onOpenYouTubeMusic: () -> Unit,
    onOpenYouTube: () -> Unit,
    onPlayRadioStation: (RadioStation) -> Unit,
    onToggleRadioPlayPause: () -> Unit,
    onStopRadio: () -> Unit,
    onRefreshRadio: () -> Unit,
    onPickLocalVideo: () -> Unit
) {
    var activePanel by remember { mutableStateOf(ActivePanel.MAP) }
    val isDrivingLocked = locationState.speedKmh >= DrivingSafety.VIDEO_LOCK_SPEED_KMH

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DashColors.Background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TopStatusBar(
            activePanel = activePanel,
            onSelectPanel = { activePanel = it },
            hasGpsFix = locationState.hasGpsFix,
            isDrivingLocked = isDrivingLocked
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sol Kolon: Hiz gostergesi + aktif muzik kontrolu + hizli uygulama kisayollari
            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpeedometerCard(
                    speedKmh = locationState.speedKmh,
                    maxSpeedKmh = locationState.maxSpeedKmh,
                    bearing = locationState.bearing,
                    altitudeMeters = locationState.altitudeMeters,
                    hasGpsFix = locationState.hasGpsFix,
                    modifier = Modifier.weight(1f)
                )

                MediaControlCard(
                    mediaState = mediaState,
                    onPlayPause = onMediaPlayPause,
                    onPrev = onMediaPrev,
                    onNext = onMediaNext,
                    onOpenPermission = onOpenNotificationPermission
                )

                QuickAppsRow(
                    onOpenSpotify = onOpenSpotify,
                    onOpenYouTubeMusic = onOpenYouTubeMusic,
                    onOpenYouTube = onOpenYouTube
                )
            }

            // Sag Ana Panel: Harita / Radyo / Video
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when (activePanel) {
                    ActivePanel.MAP -> OsmMapPanel(locationState = locationState)
                    ActivePanel.RADIO -> RadioPanel(
                        radioState = radioState,
                        onPlayStation = onPlayRadioStation,
                        onTogglePlayPause = onToggleRadioPlayPause,
                        onStop = onStopRadio,
                        onRefresh = onRefreshRadio
                    )
                    ActivePanel.VIDEO -> VideoPanel(
                        speedKmh = locationState.speedKmh,
                        selectedVideoUri = selectedVideoUri,
                        onPickLocalVideo = onPickLocalVideo,
                        onOpenYouTube = onOpenYouTube
                    )
                }
            }
        }
    }
}
