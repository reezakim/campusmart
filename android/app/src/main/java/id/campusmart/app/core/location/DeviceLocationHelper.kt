package id.campusmart.app.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object DeviceLocationHelper {
    fun hasLocationPermission(context: Context): Boolean =
        hasCoarsePermission(context) || hasFinePermission(context)

    fun hasCoarsePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasFinePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun fetchCurrentLocation(context: Context, requirePrecise: Boolean = false): Pair<Double, Double>? {
        val fix = fetchBestFix(context, requirePrecise = requirePrecise) ?: return null
        return fix.lat to fix.lng
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchBestFix(
        context: Context,
        requirePrecise: Boolean = false,
        thresholds: LocationQualityThresholds = LocationQualityThresholds(),
    ): LocationFix? {
        val hasPerm = if (requirePrecise) hasFinePermission(context) else hasLocationPermission(context)
        if (!hasPerm) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null

        val orderedProviders = if (hasFinePermission(context)) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        }.filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

        val candidates = mutableListOf<LocationFix>()

        // Collect recent last-known candidates (subject to quality & age gates)
        orderedProviders.forEach { provider ->
            runCatching { manager.getLastKnownLocation(provider) }
                .getOrNull()
                ?.toLocationFix()
                ?.let { candidates.add(it) }
        }

        // Request a fresh fix from the best enabled provider (GPS first when precise granted)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && orderedProviders.isNotEmpty()) {
            val preferred = orderedProviders.first()
            val fresh = withTimeoutOrNull(8_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        manager.getCurrentLocation(preferred, signal, context.mainExecutor) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            fresh?.toLocationFix()?.let { candidates.add(it) }
        }

        val nowMs = System.currentTimeMillis()
        val best = LocationQualityEvaluator.selectBest(candidates, nowMs, thresholds)
        if (requirePrecise && best != null && LocationQualityEvaluator.evaluate(best, nowMs, thresholds) != LocationQuality.ACCURATE) {
            return best
        }
        return best
    }

    @SuppressLint("MissingPermission")
    fun observeNavigationFixes(
        context: Context,
        minTimeMs: Long = 2_000L,
        minDistanceMeters: Float = 3f,
    ): Flow<LocationFix> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close()
            return@callbackFlow
        }
        val manager = context.getSystemService(LocationManager::class.java)
        if (manager == null) {
            close()
            return@callbackFlow
        }

        val listener = LocationListener { location ->
            trySend(location.toLocationFix())
        }

        val providers = buildList {
            if (hasFinePermission(context) && runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        providers.forEach { provider ->
            runCatching {
                manager.requestLocationUpdates(provider, minTimeMs, minDistanceMeters, listener, Looper.getMainLooper())
            }
        }

        awaitClose {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    private fun Location.toLocationFix(): LocationFix {
        val speedAcc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasSpeedAccuracy()) {
            speedAccuracyMetersPerSecond
        } else {
            null
        }
        return LocationFix(
            lat = latitude,
            lng = longitude,
            accuracyMeters = accuracy,
            timestampMs = time,
            speedMps = if (hasSpeed()) speed else null,
            speedAccuracyMps = speedAcc,
            bearingDegrees = if (hasBearing()) bearing else null,
            provider = provider ?: "unknown",
        )
    }
}
