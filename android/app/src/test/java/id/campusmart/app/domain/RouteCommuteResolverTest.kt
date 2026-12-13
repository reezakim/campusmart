package id.campusmart.app.domain

import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class RouteCommuteResolverTest {
    private val nowMs = 1_700_000_000_000L
    private val home = -6.9312 to 107.7175
    private val campus = -6.8914 to 107.6106
    private val primaryMoto = CommuteOption(transport = "motorcycle", mode = Mode.MANUAL, manualMinutes = 30, isPrimary = true)

    @Test
    fun `falls back identically to manual estimate when user has no saved coordinates`() {
        val cached = CachedRouteEstimate(
            transportMode = "motorcycle",
            originLat = home.first,
            originLng = home.second,
            destLat = campus.first,
            destLng = campus.second,
            baselineDurationSeconds = 1200,
            historicalP80Seconds = null,
            estimateSource = "routing_baseline",
            sampleCount = 0,
            expiresAtMs = nowMs + 3_600_000L,
        )

        val resolved = RouteCommuteResolver.resolve(
            primaryOption = primaryMoto,
            trials = emptyList(),
            cachedRoute = cached,
            homeCoords = null,
            campusCoords = campus,
            nowMs = nowMs,
        )

        assertEquals(30, resolved.minutes)
        assertEquals(EstimateSource.MANUAL, resolved.source)
    }

    @Test
    fun `uses fresh baseline route estimate and avoids double-adding traffic buffer in PlanCalculator`() {
        val cached = CachedRouteEstimate(
            transportMode = "motorcycle",
            originLat = home.first,
            originLng = home.second,
            destLat = campus.first,
            destLng = campus.second,
            baselineDurationSeconds = 1260, // 21 min
            historicalP80Seconds = null,
            estimateSource = "routing_baseline",
            sampleCount = 0,
            expiresAtMs = nowMs + 3_600_000L,
        )

        val resolved = RouteCommuteResolver.resolve(primaryMoto, emptyList(), cached, home, campus, nowMs)
        assertEquals(21, resolved.minutes)
        assertEquals(EstimateSource.ROUTE_BASELINE, resolved.source)

        // Verify PlanCalculator applies trafficBuffer ONCE (21 + 5 = 26 min commute)
        val mondayClass = ClassSession(1, "Algoritma", DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), "C-1")
        val shower = RoutineActivity("shower", "Mandi", Mode.MANUAL, 20, true, 1)
        val settings = Settings(arriveEarly = 10, trafficBuffer = 5, wakeGrace = 5)
        val plan = PlanCalculator(
            classes = listOf(mondayClass),
            activities = listOf(shower to Estimator.estimate(Mode.MANUAL, 20, emptyList())),
            commute = resolved,
            settings = settings,
            skipDates = emptySet(),
        ).planFor(LocalDate.of(2026, 12, 14))!! // Monday

        assertEquals(21, plan.commuteMinutes) // 21 min route estimate (trafficBuffer applied once in departAt)
        assertEquals(LocalTime.of(7, 24), plan.departAt.toLocalTime()) // 08:00 - 10 arriveEarly - 21 route - 5 trafficBuffer
        assertEquals(LocalTime.of(6, 59), plan.wakeAt.toLocalTime()) // 07:24 - 20 prep - 5 wakeGrace
    }

    @Test
    fun `uses historical P80 when at least 5 samples exist and falls back when expired`() {
        val freshHistorical = CachedRouteEstimate(
            transportMode = "motorcycle",
            originLat = home.first,
            originLng = home.second,
            destLat = campus.first,
            destLng = campus.second,
            baselineDurationSeconds = 1200,
            historicalP80Seconds = 1680, // 28 min
            estimateSource = "historical_personal",
            sampleCount = 6,
            expiresAtMs = nowMs + 3_600_000L,
        )

        val resolved = RouteCommuteResolver.resolve(primaryMoto, emptyList(), freshHistorical, home, campus, nowMs)
        assertEquals(28, resolved.minutes)
        assertEquals(EstimateSource.ROUTE_HISTORICAL, resolved.source)
        assertEquals(6, resolved.trialCount)

        // Expired route estimate must fall back cleanly to manual estimate
        val expired = freshHistorical.copy(expiresAtMs = nowMs - 1_000L)
        val afterExpiry = RouteCommuteResolver.resolve(primaryMoto, emptyList(), expired, home, campus, nowMs)
        assertEquals(30, afterExpiry.minutes)
        assertEquals(EstimateSource.MANUAL, afterExpiry.source)
    }

    @Test
    fun `ignores cached route when transport mode or coordinates do not match`() {
        val carCached = CachedRouteEstimate(
            transportMode = "car",
            originLat = home.first,
            originLng = home.second,
            destLat = campus.first,
            destLng = campus.second,
            baselineDurationSeconds = 2400,
            historicalP80Seconds = null,
            estimateSource = "routing_baseline",
            sampleCount = 0,
            expiresAtMs = nowMs + 3_600_000L,
        )
        val resolvedModeMismatch = RouteCommuteResolver.resolve(primaryMoto, emptyList(), carCached, home, campus, nowMs)
        assertEquals(EstimateSource.MANUAL, resolvedModeMismatch.source)

        val shiftedOrigin = carCached.copy(transportMode = "motorcycle", originLat = home.first + 0.05)
        val resolvedCoordMismatch = RouteCommuteResolver.resolve(primaryMoto, emptyList(), shiftedOrigin, home, campus, nowMs)
        assertEquals(EstimateSource.MANUAL, resolvedCoordMismatch.source)
    }
}
