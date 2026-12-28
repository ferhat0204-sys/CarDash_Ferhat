package com.ferhat.cardash.model

import android.graphics.Bitmap

data class LocationState(
    val latitude: Double = 41.0082,   // Varsayilan: Istanbul
    val longitude: Double = 28.9784,
    val speedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val bearing: Float = 0f,
    val altitudeMeters: Double = 0.0,
    val tripDistanceMeters: Float = 0f,
    val accuracyMeters: Float = 0f,
    val hasGpsFix: Boolean = false
)

data class MediaState(
    val title: String = "Çalan medya yok",
    val artist: String = "Spotify veya YouTube Music açın",
    val sourceApp: String = "",
    val packageName: String = "",
    val isPlaying: Boolean = false,
    val artwork: Bitmap? = null,
    val hasPermission: Boolean = false
)

data class RadioStation(
    val name: String,
    val url: String,
    val backupUrl: String? = null,
    val tags: String = "",
    val country: String = "TR"
)

data class RadioState(
    val stations: List<RadioStation> = emptyList(),
    val currentStation: RadioStation? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val error: String? = null
)

enum class ActivePanel {
    MAP,
    RADIO,
    VIDEO
}

object DrivingSafety {
    const val VIDEO_LOCK_SPEED_KMH = 5f
}
