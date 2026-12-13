package id.campusmart.app.core.location

enum class LocationQuality(val label: String) {
    ACCURATE("GPS akurat"),
    DEGRADED("Lokasi kurang akurat"),
    STALE("Mencari GPS"),
    UNUSABLE("Mencari GPS"),
}

data class LocationFix(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Float,
    val timestampMs: Long,
    val speedMps: Float? = null,
    val speedAccuracyMps: Float? = null,
    val bearingDegrees: Float? = null,
    val provider: String = "unknown",
)

data class LocationQualityThresholds(
    val maxAccurateAgeMs: Long = 10_000L,
    val maxAccurateHorizontalMeters: Float = 50f,
    val maxUsableAgeMs: Long = 60_000L,
    val maxUsableHorizontalMeters: Float = 250f,
    val maxReliableSpeedAccuracyMps: Float = 3.5f,
    val minDisplaySpeedKmh: Float = 2.0f,
)

object LocationQualityEvaluator {

    fun isValidCoordinate(lat: Double, lng: Double): Boolean =
        lat.isFinite() && lng.isFinite() &&
            lat in -90.0..90.0 && lng in -180.0..180.0 &&
            !(lat == 0.0 && lng == 0.0)

    fun evaluate(
        fix: LocationFix?,
        nowMs: Long,
        thresholds: LocationQualityThresholds = LocationQualityThresholds(),
    ): LocationQuality {
        if (fix == null || !isValidCoordinate(fix.lat, fix.lng) || !fix.accuracyMeters.isFinite() || fix.accuracyMeters <= 0f) {
            return LocationQuality.UNUSABLE
        }
        val ageMs = (nowMs - fix.timestampMs).coerceAtLeast(0L)
        if (ageMs > thresholds.maxUsableAgeMs) {
            return LocationQuality.STALE
        }
        if (fix.accuracyMeters > thresholds.maxUsableHorizontalMeters) {
            return LocationQuality.UNUSABLE
        }
        if (ageMs <= thresholds.maxAccurateAgeMs && fix.accuracyMeters <= thresholds.maxAccurateHorizontalMeters) {
            return LocationQuality.ACCURATE
        }
        return LocationQuality.DEGRADED
    }

    /**
     * Selects the best candidate fix for navigation/location display.
     * Never returns STALE or UNUSABLE fixes as live current location.
     */
    fun selectBest(
        candidates: List<LocationFix>,
        nowMs: Long,
        thresholds: LocationQualityThresholds = LocationQualityThresholds(),
    ): LocationFix? {
        val usable = candidates.mapNotNull { fix ->
            val quality = evaluate(fix, nowMs, thresholds)
            if (quality == LocationQuality.ACCURATE || quality == LocationQuality.DEGRADED) {
                fix to quality
            } else {
                null
            }
        }
        if (usable.isEmpty()) return null

        return usable.minWithOrNull(
            compareBy<Pair<LocationFix, LocationQuality>>(
                { if (it.second == LocationQuality.ACCURATE) 0 else 1 },
                { it.first.accuracyMeters },
                { (nowMs - it.first.timestampMs).coerceAtLeast(0L) },
            ),
        )?.first
    }

    /**
     * Returns reliable current GPS speed in km/h, or null when fix/speed accuracy is insufficient.
     */
    fun reliableSpeedKmh(
        fix: LocationFix?,
        nowMs: Long,
        thresholds: LocationQualityThresholds = LocationQualityThresholds(),
    ): Float? {
        if (fix == null) return null
        if (evaluate(fix, nowMs, thresholds) != LocationQuality.ACCURATE) return null
        val mps = fix.speedMps ?: return null
        if (!mps.isFinite() || mps < 0f) return null
        val speedAcc = fix.speedAccuracyMps
        if (speedAcc != null && (!speedAcc.isFinite() || speedAcc > thresholds.maxReliableSpeedAccuracyMps)) {
            return null
        }
        val kmh = mps * 3.6f
        return if (kmh < thresholds.minDisplaySpeedKmh) 0f else kmh
    }
}
