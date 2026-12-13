package id.campusmart.app.core.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocationQualityEvaluatorTest {
    private val now = 1_700_000_000_000L

    @Test
    fun `rejects invalid coordinates and zero-zero null island`() {
        val invalid = LocationFix(lat = 95.0, lng = 107.6, accuracyMeters = 10f, timestampMs = now)
        val nullIsland = LocationFix(lat = 0.0, lng = 0.0, accuracyMeters = 10f, timestampMs = now)

        assertEquals(LocationQuality.UNUSABLE, LocationQualityEvaluator.evaluate(invalid, now))
        assertEquals(LocationQuality.UNUSABLE, LocationQualityEvaluator.evaluate(nullIsland, now))
        assertNull(LocationQualityEvaluator.selectBest(listOf(invalid, nullIsland), now))
    }

    @Test
    fun `classifies accurate degraded and stale fixes properly`() {
        val accurate = LocationFix(-6.9312, 107.7175, accuracyMeters = 12f, timestampMs = now - 3_000L, provider = "gps")
        val degraded = LocationFix(-6.9312, 107.7175, accuracyMeters = 60f, timestampMs = now - 5_000L, provider = "network")
        val stale = LocationFix(-6.9312, 107.7175, accuracyMeters = 8f, timestampMs = now - 65_000L, provider = "gps")
        val poorAcc = LocationFix(-6.9312, 107.7175, accuracyMeters = 300f, timestampMs = now - 2_000L, provider = "network")

        assertEquals(LocationQuality.ACCURATE, LocationQualityEvaluator.evaluate(accurate, now))
        assertEquals(LocationQuality.DEGRADED, LocationQualityEvaluator.evaluate(degraded, now))
        assertEquals(LocationQuality.STALE, LocationQualityEvaluator.evaluate(stale, now))
        assertEquals(LocationQuality.UNUSABLE, LocationQualityEvaluator.evaluate(poorAcc, now))
    }

    @Test
    fun `selectBest prefers fresh accurate gps over stale or coarse network fixes`() {
        val staleGps = LocationFix(-6.9312, 107.7175, accuracyMeters = 5f, timestampMs = now - 60_000L, provider = "gps")
        val coarseNet = LocationFix(-6.9312, 107.7175, accuracyMeters = 75f, timestampMs = now - 2_000L, provider = "network")
        val freshGps = LocationFix(-6.9315, 107.7178, accuracyMeters = 11f, timestampMs = now - 1_500L, provider = "gps")

        val chosen = LocationQualityEvaluator.selectBest(listOf(staleGps, coarseNet, freshGps), now)
        assertNotNull(chosen)
        assertEquals("gps", chosen!!.provider)
        assertEquals(11f, chosen.accuracyMeters)
    }

    @Test
    fun `reliableSpeedKmh is shown only for fresh accurate fixes with trustworthy speed`() {
        val movingAccurate = LocationFix(
            lat = -6.9312,
            lng = 107.7175,
            accuracyMeters = 10f,
            timestampMs = now - 1_000L,
            speedMps = 10f, // 36 km/h
            speedAccuracyMps = 1.5f,
            provider = "gps",
        )
        val poorAccuracy = movingAccurate.copy(accuracyMeters = 60f)
        val poorSpeedAcc = movingAccurate.copy(speedAccuracyMps = 8f)
        val stationaryNoise = movingAccurate.copy(speedMps = 0.4f)

        assertEquals(36.0f, LocationQualityEvaluator.reliableSpeedKmh(movingAccurate, now)!!, 0.1f)
        assertNull(LocationQualityEvaluator.reliableSpeedKmh(poorAccuracy, now))
        assertNull(LocationQualityEvaluator.reliableSpeedKmh(poorSpeedAcc, now))
        assertEquals(0.0f, LocationQualityEvaluator.reliableSpeedKmh(stationaryNoise, now)!!, 0.01f)
    }
}
