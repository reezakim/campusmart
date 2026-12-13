package id.campusmart.app.domain

import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Trial
import kotlin.math.abs
import kotlin.math.ceil

data class CachedRouteEstimate(
    val transportMode: String,
    val originLat: Double,
    val originLng: Double,
    val destLat: Double,
    val destLng: Double,
    val baselineDurationSeconds: Int,
    val historicalP80Seconds: Int?,
    val estimateSource: String,
    val sampleCount: Int,
    val expiresAtMs: Long,
)

object RouteCommuteResolver {
    private const val COORD_MATCH_TOLERANCE = 0.002 // ~220 m

    fun toRouteMode(commuteTransport: String): String? = when (commuteTransport) {
        "motorcycle" -> "motorcycle"
        "car" -> "car"
        "bicycle" -> "bicycle"
        "walk", "walking" -> "walking"
        else -> null
    }

    /**
     * Resolves the effective commute Estimate for PlanCalculator/AlarmScheduler.
     * - Prefers a valid, fresh route estimate matching the user's home/campus coordinates & primary mode.
     * - Uses P80 historical duration when >= 5 opted-in personal samples exist; otherwise routing baseline.
     * - Falls back 100% identically to PlanCalculator.commuteEstimate() when coordinates are absent,
     *   estimate is expired/stale, or mode does not match.
     * - Does NOT add trafficBuffer here (PlanCalculator adds user's configured trafficBuffer once).
     */
    fun resolve(
        primaryOption: CommuteOption?,
        trials: List<Trial>,
        cachedRoute: CachedRouteEstimate?,
        homeCoords: Pair<Double, Double>?,
        campusCoords: Pair<Double, Double>?,
        nowMs: Long,
        minHistoricalSamples: Int = 5,
    ): Estimate {
        val fallback = PlanCalculator.commuteEstimate(primaryOption, trials)
        if (primaryOption == null || cachedRoute == null || homeCoords == null || campusCoords == null) {
            return fallback
        }
        val expectedMode = toRouteMode(primaryOption.transport) ?: return fallback
        if (cachedRoute.transportMode != expectedMode) return fallback
        if (nowMs >= cachedRoute.expiresAtMs) return fallback

        val originMatches = abs(cachedRoute.originLat - homeCoords.first) <= COORD_MATCH_TOLERANCE &&
            abs(cachedRoute.originLng - homeCoords.second) <= COORD_MATCH_TOLERANCE
        val destMatches = abs(cachedRoute.destLat - campusCoords.first) <= COORD_MATCH_TOLERANCE &&
            abs(cachedRoute.destLng - campusCoords.second) <= COORD_MATCH_TOLERANCE
        if (!originMatches || !destMatches) return fallback

        if (cachedRoute.estimateSource == "historical_personal" &&
            cachedRoute.historicalP80Seconds != null &&
            cachedRoute.historicalP80Seconds > 0 &&
            cachedRoute.sampleCount >= minHistoricalSamples
        ) {
            return Estimate(
                minutes = ceil(cachedRoute.historicalP80Seconds / 60.0).toInt().coerceAtLeast(1),
                source = EstimateSource.ROUTE_HISTORICAL,
                trialCount = cachedRoute.sampleCount,
            )
        }

        if (cachedRoute.baselineDurationSeconds > 0) {
            return Estimate(
                minutes = ceil(cachedRoute.baselineDurationSeconds / 60.0).toInt().coerceAtLeast(1),
                source = EstimateSource.ROUTE_BASELINE,
                trialCount = 0,
            )
        }

        return fallback
    }
}
