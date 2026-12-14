package id.campusmart.app.feature.trial

import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.PlanCalculator
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class PerformanceHardeningTest {

    @Test
    fun `trial elapsed ticker computes duration from timestamps and clamps negative clock skew`() {
        val start = 1_700_000_000_000L
        assertEquals(0L, TrialElapsedTicker.elapsedSeconds(start, start - 5_000L))
        assertEquals(0L, TrialElapsedTicker.elapsedSeconds(start, start))
        assertEquals(42L, TrialElapsedTicker.elapsedSeconds(start, start + 42_900L))
        assertEquals(3600L, TrialElapsedTicker.elapsedSeconds(start, start + 3_600_000L))
    }

    @Test
    fun `golden fixture parity matches documented planner rules for normal skip no-class and trial median`() {
        // Case 1: normal_monday_manual
        val monday = LocalDate.of(2026, 12, 14)
        val classes = listOf(
            ClassSession(1, "Struktur Data", DayOfWeek.MONDAY, LocalTime.of(7, 0), LocalTime.of(9, 30), null),
            ClassSession(2, "Basis Data", DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0), null),
        )
        val acts = listOf(
            RoutineActivity("shower", "Mandi", Mode.MANUAL, 20, true, 1),
            RoutineActivity("breakfast", "Sarapan", Mode.MANUAL, 15, true, 2),
            RoutineActivity("dress", "Bersiap", Mode.MANUAL, 10, true, 3),
            RoutineActivity("disabled_act", "Olahraga", Mode.MANUAL, 30, false, 4),
        ).map { it to Estimator.estimate(it.mode, it.manualMinutes, emptyList()) }
        val commute = Estimator.estimate(Mode.MANUAL, 25, emptyList())
        val settings = Settings(arriveEarly = 10, trafficBuffer = 5, wakeGrace = 5)

        val plan1 = PlanCalculator(classes, acts, commute, settings, emptySet()).planFor(monday)!!
        assertEquals("Struktur Data", plan1.firstClass.courseName)
        assertEquals(45, plan1.prepMinutes)
        assertEquals(25, plan1.commuteMinutes)
        assertEquals("2026-12-14T06:50", plan1.arriveAt.toString())
        assertEquals("2026-12-14T06:20", plan1.departAt.toString())
        assertEquals("2026-12-14T05:35", plan1.prepStartAt.toString())
        assertEquals("2026-12-14T05:30", plan1.wakeAt.toString())
        assertFalse(plan1.tooEarly)

        // Case 2: skipped_date_returns_no_plan
        assertNull(PlanCalculator(classes, acts, commute, settings, setOf(monday)).planFor(monday))

        // Case 3: no_class_sunday
        assertNull(PlanCalculator(classes, acts, commute, settings, emptySet()).planFor(LocalDate.of(2026, 12, 20)))

        // Case 4: trial_median_last_five_rounded_up_and_too_early
        val tuesday = LocalDate.of(2026, 12, 15)
        val tuesdayClasses = listOf(
            ClassSession(1, "Praktikum Pagi", DayOfWeek.TUESDAY, LocalTime.of(5, 30), LocalTime.of(7, 30), null),
        )
        val trials = listOf(
            Trial(1200, Instant.parse("2026-12-01T00:00:00Z"), true, "activity", "shower", "a1"),
            Trial(1500, Instant.parse("2026-12-02T00:00:00Z"), true, "activity", "shower", "a2"),
            Trial(1800, Instant.parse("2026-12-03T00:00:00Z"), true, "activity", "shower", "a3"),
            Trial(1530, Instant.parse("2026-12-04T00:00:00Z"), true, "activity", "shower", "a4"),
            Trial(1620, Instant.parse("2026-12-05T00:00:00Z"), true, "activity", "shower", "a5"),
            Trial(3600, Instant.parse("2026-12-06T00:00:00Z"), false, "activity", "shower", "a6"),
        )
        val showerAct = RoutineActivity("shower", "Mandi", Mode.TRIAL, 15, true, 1)
        val plan4 = PlanCalculator(
            tuesdayClasses,
            listOf(showerAct to Estimator.estimate(showerAct.mode, showerAct.manualMinutes, trials)),
            PlanCalculator.commuteEstimate(CommuteOption("motorcycle", Mode.MANUAL, 60, true), emptyList()),
            Settings(arriveEarly = 15, trafficBuffer = 10, wakeGrace = 10),
            emptySet(),
        ).planFor(tuesday)!!
        assertEquals(26, plan4.prepMinutes) // median of [1200,1500,1530,1620,1800] = 1530s = 25.5m -> ceil = 26
        assertEquals("2026-12-15T05:15", plan4.arriveAt.toString())
        assertEquals("2026-12-15T04:05", plan4.departAt.toString())
        assertEquals("2026-12-15T03:39", plan4.prepStartAt.toString())
        assertEquals("2026-12-15T03:29", plan4.wakeAt.toString())
        assertTrue(plan4.tooEarly)
    }
}
