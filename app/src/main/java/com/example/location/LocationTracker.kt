package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

enum class GpsSignalQuality(val label: String) {
    EXCELLENT("EXCELLENT"),
    GOOD("GOOD"),
    FAIR("FAIR"),
    WEAK("WEAK");

    companion object {
        fun fromAccuracy(accuracyMeters: Float): GpsSignalQuality = when {
            accuracyMeters <= 8f -> EXCELLENT
            accuracyMeters <= 18f -> GOOD
            accuracyMeters <= 35f -> FAIR
            else -> WEAK
        }
    }
}

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val speedMps: Float = 0f,
    val bearingDeg: Float? = null,
    val altitudeMeters: Double? = null,
    val provider: String = "Fused"
) {
    val signalQuality: GpsSignalQuality get() = GpsSignalQuality.fromAccuracy(accuracyMeters)

    val movementLabel: String
        get() = when {
            speedMps < 0.45f -> "Standing"
            speedMps < 2.2f -> "Walking • ${"%.1f".format(speedMps)} m/s"
            else -> "Running • ${"%.1f".format(speedMps)} m/s"
        }
}

data class TrailPoint(
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long
)

class LocationTracker(context: Context) {
    private val appContext = context.applicationContext
    private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private fun Location.toGpsFix(defaultProvider: String): GpsFix = GpsFix(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else 25f,
        timestampMillis = time,
        speedMps = if (hasSpeed()) speed else 0f,
        bearingDeg = if (hasBearing()) bearing else null,
        altitudeMeters = if (hasAltitude()) altitude else null,
        provider = provider ?: defaultProvider
    )

    @SuppressLint("MissingPermission")
    fun observeLocation(): Flow<GpsFix> = callbackFlow {
        var bestRecentAccuracy = Float.MAX_VALUE
        var bestRecentTime = 0L

        fun emitFiltered(loc: Location, sourceLabel: String) {
            val acc = if (loc.hasAccuracy()) loc.accuracy else 30f
            val now = System.currentTimeMillis()
            // Reject sudden noisy >75m jumps if we received a sharp fix within the last 8 seconds
            if (bestRecentAccuracy <= 22f && acc > 75f && (now - bestRecentTime) < 8_000L) {
                return
            }
            if (acc <= bestRecentAccuracy || (now - bestRecentTime) > 8_000L) {
                bestRecentAccuracy = acc
                bestRecentTime = now
            }
            trySend(loc.toGpsFix(sourceLabel))
        }

        // Seed immediately from Fused lastLocation or LocationManager lastKnownLocation
        fusedClient.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) emitFiltered(loc, "Fused")
        }
        try {
            locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                emitFiltered(it, "GPS")
            }
        } catch (_: Exception) {
            // Ignore if provider disabled
        }

        // High-precision 1s Fused GPS stream
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setMinUpdateDistanceMeters(0f)
            .setWaitForAccurateLocation(false)
            .build()

        val fusedCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                emitFiltered(loc, "Fused")
            }
        }

        fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
            .addOnFailureListener {
                // Keep LocationManager listener running if Fused is unavailable on a device
            }

        // Direct GPS_PROVIDER backup listener for fast street/society lock
        val lmListener = LocationListener { loc ->
            emitFiltered(loc, loc.provider ?: "GPS")
        }
        try {
            if (locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1200L,
                    0f,
                    lmListener,
                    Looper.getMainLooper()
                )
            }
        } catch (_: Exception) {
            // Ignore if GPS provider not available
        }

        awaitClose {
            fusedClient.removeLocationUpdates(fusedCallback)
            try {
                locationManager?.removeUpdates(lmListener)
            } catch (_: Exception) {
            }
        }
    }

    fun observeCompassHeading(): Flow<Float?> = callbackFlow {
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensorManager == null || rotationSensor == null) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var lastEmitted = Float.NaN

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    val azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
                    if (lastEmitted.isNaN() || kotlin.math.abs(azimuthDeg - lastEmitted) >= 2f) {
                        lastEmitted = azimuthDeg
                        trySend(azimuthDeg)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    suspend fun resolvePlaceName(latitude: Double, longitude: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            val geocoder = Geocoder(appContext, Locale.getDefault())
            val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses)
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
            }

            val addr = addresses.firstOrNull() ?: return@withContext null
            val parts = listOfNotNull(
                addr.thoroughfare ?: addr.featureName,
                addr.subLocality,
                addr.locality ?: addr.subAdminArea
            ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

            if (parts.isEmpty()) addr.getAddressLine(0) else parts.take(3).joinToString(", ")
        } catch (_: Exception) {
            null
        }
    }
}
