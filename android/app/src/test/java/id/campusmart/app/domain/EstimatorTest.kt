package id.campusmart.app.domain

import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.Trial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EstimatorTest {
    private fun trials(vararg minutes: Int, discarded: Set<Int> = emptySet()): List<Trial> {
        val base = Instant.parse("2026-12-10T22:00:00Z")
        return minutes.mapIndexed { index, m ->
            Trial(
                durationSeconds = m * 60L,
                endedAt = base.minusSeconds(index * 3600L),
                kept = index !in discarded,
            )
        }
    }

    @Test
    fun `manual mode uses manual minutes`() {
        val result = Estimator.estimate(Mode.MANUAL, 20, trials(30, 30, 30))
        assertEquals(20, result.minutes)
        assertEquals(EstimateSource.MANUAL, result.source)
    }

    @Test
    fun `trial mode without trials is not tested`() {
        val result = Estimator.estimate(Mode.TRIAL, 20, emptyList())
        assertEquals(20, result.minutes)
        assertEquals(EstimateSource.NOT_TESTED, result.source)
        assertEquals(0, result.trialCount)
    }

    @Test
    fun `one trial is rough`() {
        val result = Estimator.estimate(Mode.TRIAL, 20, trials(23))
        assertEquals(23, result.minutes)
        assertEquals(EstimateSource.TRIAL_ROUGH, result.source)
        assertEquals(1, result.trialCount)
    }

    @Test
    fun `two trials use rounded up median`() {
        val result = Estimator.estimate(Mode.TRIAL, 20, trials(22, 25))
        assertEquals(24, result.minutes)
        assertEquals(EstimateSource.TRIAL_ROUGH, result.source)
        assertEquals(2, result.trialCount)
    }

    @Test
    fun `three trials are accurate`() {
        val result = Estimator.estimate(Mode.TRIAL, 20, trials(22, 25, 21))
        assertEquals(22, result.minutes)
        assertEquals(EstimateSource.TRIAL_ACCURATE, result.source)
        assertEquals(3, result.trialCount)
    }

    @Test
    fun `only five newest trials are used for median`() {
        val result = Estimator.estimate(Mode.TRIAL, 20, trials(20, 21, 22, 23, 24, 90))
        assertEquals(22, result.minutes)
        assertEquals(EstimateSource.TRIAL_ACCURATE, result.source)
        assertEquals(6, result.trialCount)
    }

    @Test
    fun `discarded trials are ignored`() {
        val result = Estimator.estimate(Mode.TRIAL, 20, trials(22, 25, 21, discarded = setOf(1)))
        assertEquals(22, result.minutes)
        assertEquals(EstimateSource.TRIAL_ROUGH, result.source)
        assertEquals(2, result.trialCount)
    }

    @Test
    fun `seconds are rounded up to minutes`() {
        val base = Instant.parse("2026-12-10T22:00:00Z")
        val list = listOf(870L, 910L, 940L).mapIndexed { i, s ->
            Trial(s, base.plusSeconds(i * 1000L), true)
        }
        val result = Estimator.estimate(Mode.TRIAL, 15, list)
        assertEquals(16, result.minutes)
        assertEquals(EstimateSource.TRIAL_ACCURATE, result.source)
    }

    @Test
    fun `suspicious and auto discard thresholds`() {
        val estimate = id.campusmart.app.domain.model.Estimate(20, EstimateSource.TRIAL_ACCURATE, 3)
        assertTrue(Estimator.isSuspicious(2700, estimate))
        assertFalse(Estimator.isSuspicious(2400, estimate))
        assertTrue(Estimator.autoDiscard(59))
        assertFalse(Estimator.autoDiscard(60))
        assertTrue(Estimator.autoDiscard(10801))
    }
}
