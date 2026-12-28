package com.ferhat.cardash.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import com.ferhat.cardash.model.LocationState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Google Play Services gerektirmeden dogrudan Android LocationManager kullanir.
 * Hiz (km/s), maksimum hiz, yon, rakim (m) ve toplam yolculuk mesafesini (m) hesaplar.
 */
class LocationSpeedManager(private val context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _state = MutableStateFlow(LocationState())
    val state: StateFlow<LocationState> = _state.asStateFlow()

    private var listening = false
    private var lastFixLocation: Location? = null
    private var tripDistanceMeters = 0f
    private var maxSpeedKmh = 0f

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val rawKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
            val smoothed = if (rawKmh < 1.5f) 0f else rawKmh
            if (smoothed > maxSpeedKmh) {
                maxSpeedKmh = smoothed
            }

            // Yolculuk mesafesini yalnızca makul dogrulukta ve gurultuyu filtreleyerek ekle
            val prev = lastFixLocation
            if (prev != null && location.accuracy <= 35f) {
                val delta = prev.distanceTo(location)
                if (delta in 3f..500f && smoothed >= 2f) {
                    tripDistanceMeters += delta
                }
            }
            if (location.accuracy <= 50f || prev == null) {
                lastFixLocation = location
            }

            _state.value = LocationState(
                latitude = location.latitude,
                longitude = location.longitude,
                speedKmh = smoothed,
                maxSpeedKmh = maxSpeedKmh,
                bearing = if (location.hasBearing()) location.bearing else _state.value.bearing,
                altitudeMeters = if (location.hasAltitude()) location.altitude else _state.value.altitudeMeters,
                tripDistanceMeters = tripDistanceMeters,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
                hasGpsFix = true
            )
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    @SuppressLint("MissingPermission")
    fun start(hasPermission: Boolean) {
        if (!hasPermission || listening) return
        listening = true

        val last = runCatching {
            locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        }.getOrNull()

        if (last != null) {
            lastFixLocation = last
            listener.onLocationChanged(last)
        }

        runCatching {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    500L,
                    0f,
                    listener
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2000L,
                    5f,
                    listener
                )
            }
        }
    }

    fun stop() {
        if (!listening) return
        runCatching { locationManager.removeUpdates(listener) }
        listening = false
    }
}
