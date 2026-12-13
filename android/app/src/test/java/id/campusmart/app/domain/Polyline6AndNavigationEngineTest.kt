package id.campusmart.app.domain

import id.campusmart.app.core.location.LocationFix
import id.campusmart.app.core.location.LocationQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Polyline6AndNavigationEngineTest {

    @Test
    fun `polyline6 round-trip preserves 6-digit precision for Bandung coordinates`() {
        val original = listOf(
            GeoPoint(-6.931234, 107.717567),
            GeoPoint(-6.925100, 107.690250),
            GeoPoint(-6.891480, 107.610659),
        )
        val encoded = Polyline6Decoder.encode(original)
        val decoded = Polyline6Decoder.decode(encoded)

        assertEquals(original.size, decoded.size)
        original.indices.forEach { i ->
            assertEquals(original[i].lat, decoded[i].lat, 0.000002)
            assertEquals(original[i].lng, decoded[i].lng, 0.000002)
        }
    }

    @Test
    fun `plannedAverageSpeedKmh computes truthful distance over duration ratio`() {
        assertEquals(24.0, NavigationEngine.plannedAverageSpeedKmh(8000, 1200)!!, 0.01)
        assertNull(NavigationEngine.plannedAverageSpeedKmh(0, 1200))
        assertNull(NavigationEngine.plannedAverageSpeedKmh(8000, 0))
    }

    @Test
    fun `navigation engine ignores GPS jitter and degraded fixes before triggering reroute`() {
        val polyline = listOf(
            GeoPoint(-6.9310, 107.7170),
            GeoPoint(-6.9310, 107.7190),
            GeoPoint(-6.9310, 107.7210),
        )
        val maneuvers = listOf(
            RouteManeuver("Lurus ke timur", 220, 40, 1, 0, 1),
            RouteManeuver("Belok kanan ke gerbang kampus", 220, 40, 10, 1, 2),
        )
        var state = NavigationEngine.initialState(440, 80, maneuvers)
        val now = 1_700_000_000_000L

        // 1. Degraded GPS far off route MUST NOT increment off-route or trigger reroute
        val degradedFar = LocationFix(-6.9400, 107.7180, accuracyMeters = 75f, timestampMs = now, provider = "network")
        repeat(5) {
            state = NavigationEngine.onLocationFix(state, degradedFar, now + 1_000L, polyline, maneuvers, 440, 80)
            assertFalse(state.shouldReroute)
            assertEquals(LocationQuality.DEGRADED, state.gpsQuality)
            assertNull(state.currentSpeedKmh)
        }

        // 2. Two accurate off-route fixes followed by one on-route fix resets hysteresis (no false reroute)
        val accurateOff = LocationFix(-6.9325, 107.7180, accuracyMeters = 10f, timestampMs = now, provider = "gps")
        val accurateOn = LocationFix(-6.9310, 107.7185, accuracyMeters = 10f, timestampMs = now, provider = "gps")

        state = NavigationEngine.onLocationFix(state, accurateOff, now + 1_000L, polyline, maneuvers, 440, 80)
        assertEquals(1, state.consecutiveOffRouteCount)
        assertFalse(state.shouldReroute)

        state = NavigationEngine.onLocationFix(state, accurateOff, now + 2_000L, polyline, maneuvers, 440, 80)
        assertEquals(2, state.consecutiveOffRouteCount)
        assertFalse(state.shouldReroute)

        state = NavigationEngine.onLocationFix(state, accurateOn, now + 3_000L, polyline, maneuvers, 440, 80)
        assertEquals(0, state.consecutiveOffRouteCount)
        assertFalse(state.shouldReroute)

        // 3. Three consecutive accurate off-route fixes DO trigger reroute and reset counter
        state = NavigationEngine.onLocationFix(state, accurateOff, now + 4_000L, polyline, maneuvers, 440, 80)
        state = NavigationEngine.onLocationFix(state, accurateOff, now + 5_000L, polyline, maneuvers, 440, 80)
        assertFalse(state.shouldReroute)
        state = NavigationEngine.onLocationFix(state, accurateOff, now + 6_000L, polyline, maneuvers, 440, 80)
        assertTrue(state.shouldReroute)
        assertEquals(0, state.consecutiveOffRouteCount)
    }

    @Test
    fun `navigation engine detects arrival at destination on accurate fix`() {
        val polyline = listOf(
            GeoPoint(-6.9310, 107.7170),
            GeoPoint(-6.9310, 107.7200),
        )
        val maneuvers = listOf(RouteManeuver("Lurus menuju tujuan", 330, 60, 1, 0, 1))
        val init = NavigationEngine.initialState(330, 60, maneuvers)
        val now = 1_700_000_000_000L

        val atDest = LocationFix(-6.9310, 107.7200, accuracyMeters = 8f, timestampMs = now, provider = "gps")
        val next = NavigationEngine.onLocationFix(init, atDest, now + 1_000L, polyline, maneuvers, 330, 60)

        assertTrue(next.arrived)
        assertFalse(next.shouldReroute)
        assertEquals(0, next.remainingDistanceMeters)
    }
}
