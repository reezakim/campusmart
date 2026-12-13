package id.campusmart.app.domain

import id.campusmart.app.core.location.LocationFix
import id.campusmart.app.core.location.LocationQuality
import id.campusmart.app.core.location.LocationQualityEvaluator
import id.campusmart.app.core.location.LocationQualityThresholds
import kotlin.math.max
import kotlin.math.roundToInt

data class RouteManeuver(
    val instruction: String,
    val distanceMeters: Int,
    val durationSeconds: Int,
    val type: Int,
    val beginShapeIndex: Int,
    val endShapeIndex: Int,
    val streetNames: List<String> = emptyList(),
)

data class NavigationConfig(
    val baseOffRouteThresholdMeters: Double = 50.0,
    val requiredConsecutiveOffRouteFixes: Int = 3,
    val arrivalThresholdMeters: Double = 35.0,
    val qualityThresholds: LocationQualityThresholds = LocationQualityThresholds(),
)

data class NavigationProgressState(
    val activeManeuverIndex: Int = 0,
    val currentInstruction: String = "",
    val distanceToNextManeuverMeters: Int = 0,
    val remainingDistanceMeters: Int = 0,
    val remainingDurationSeconds: Int = 0,
    val currentSpeedKmh: Float? = null,
    val gpsQuality: LocationQuality = LocationQuality.STALE,
    val consecutiveOffRouteCount: Int = 0,
    val shouldReroute: Boolean = false,
    val arrived: Boolean = false,
)

object NavigationEngine {

    fun plannedAverageSpeedKmh(distanceMeters: Int, durationSeconds: Int): Double? {
        if (distanceMeters <= 0 || durationSeconds <= 0) return null
        return ((distanceMeters.toDouble() / durationSeconds.toDouble()) * 3.6 * 10.0).roundToInt() / 10.0
    }

    fun initialState(
        totalDistanceMeters: Int,
        totalDurationSeconds: Int,
        maneuvers: List<RouteManeuver>,
    ): NavigationProgressState = NavigationProgressState(
        activeManeuverIndex = 0,
        currentInstruction = maneuvers.firstOrNull()?.instruction ?: "Ikuti garis rute menuju tujuan",
        distanceToNextManeuverMeters = maneuvers.firstOrNull()?.distanceMeters ?: totalDistanceMeters,
        remainingDistanceMeters = totalDistanceMeters,
        remainingDurationSeconds = totalDurationSeconds,
        gpsQuality = LocationQuality.STALE,
    )

    fun onLocationFix(
        previous: NavigationProgressState,
        fix: LocationFix,
        nowMs: Long,
        polyline: List<GeoPoint>,
        maneuvers: List<RouteManeuver>,
        totalDistanceMeters: Int,
        totalDurationSeconds: Int,
        config: NavigationConfig = NavigationConfig(),
    ): NavigationProgressState {
        val quality = LocationQualityEvaluator.evaluate(fix, nowMs, config.qualityThresholds)
        val reliableSpeed = LocationQualityEvaluator.reliableSpeedKmh(fix, nowMs, config.qualityThresholds)

        if (quality == LocationQuality.STALE || quality == LocationQuality.UNUSABLE || polyline.isEmpty()) {
            return previous.copy(
                gpsQuality = quality,
                currentSpeedKmh = null,
                shouldReroute = false,
            )
        }

        val currentPoint = GeoPoint(fix.lat, fix.lng)
        val projection = Polyline6Decoder.projectOntoPolyline(currentPoint, polyline)
        val destinationDist = Polyline6Decoder.haversineMeters(currentPoint, polyline.last())

        val arrived = destinationDist <= config.arrivalThresholdMeters && quality == LocationQuality.ACCURATE

        // Only count off-route on ACCURATE fixes (never trigger reroute from degraded/jittery GPS)
        val dynamicThreshold = max(config.baseOffRouteThresholdMeters, fix.accuracyMeters * 1.2)
        val nextOffRouteCount = when {
            arrived -> 0
            quality != LocationQuality.ACCURATE -> previous.consecutiveOffRouteCount
            projection.distanceMeters > dynamicThreshold -> previous.consecutiveOffRouteCount + 1
            else -> 0
        }
        val shouldReroute = !arrived &&
            quality == LocationQuality.ACCURATE &&
            nextOffRouteCount >= config.requiredConsecutiveOffRouteFixes

        // Advance active maneuver based on shape index progression
        val maneuverIndex = if (maneuvers.isEmpty()) {
            0
        } else {
            val matched = maneuvers.indexOfFirst { projection.nearestIndex <= it.endShapeIndex }
            if (matched >= 0) matched else maneuvers.lastIndex
        }

        val nextManeuver = maneuvers.getOrNull((maneuverIndex + 1).coerceAtMost(maneuvers.lastIndex))
            ?: maneuvers.getOrNull(maneuverIndex)

        val distToNext = if (nextManeuver != null && nextManeuver.beginShapeIndex in polyline.indices) {
            Polyline6Decoder.haversineMeters(currentPoint, polyline[nextManeuver.beginShapeIndex]).roundToInt()
        } else {
            projection.remainingMeters.roundToInt()
        }

        val remainingDist = projection.remainingMeters.roundToInt().coerceAtLeast(0)
        val remainingDuration = if (totalDistanceMeters > 0 && totalDurationSeconds > 0) {
            ((remainingDist.toDouble() / totalDistanceMeters.toDouble()) * totalDurationSeconds)
                .roundToInt()
                .coerceIn(0, totalDurationSeconds)
        } else {
            previous.remainingDurationSeconds
        }

        return NavigationProgressState(
            activeManeuverIndex = maneuverIndex,
            currentInstruction = if (arrived) {
                "Kamu sudah tiba di tujuan."
            } else {
                nextManeuver?.instruction ?: previous.currentInstruction
            },
            distanceToNextManeuverMeters = if (arrived) 0 else distToNext,
            remainingDistanceMeters = if (arrived) 0 else remainingDist,
            remainingDurationSeconds = if (arrived) 0 else remainingDuration,
            currentSpeedKmh = reliableSpeed,
            gpsQuality = quality,
            consecutiveOffRouteCount = if (shouldReroute) 0 else nextOffRouteCount,
            shouldReroute = shouldReroute,
            arrived = arrived,
        )
    }
}
