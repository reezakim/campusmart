package id.campusmart.app.domain

import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class InsightEngineTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val classSession = ClassSession(1, "Struktur Data", DayOfWeek.MONDAY, LocalTime.parse("07:00"), LocalTime.parse("09:30"), "C-204")
    private val shower = RoutineActivity("shower", "Mandi", Mode.TRIAL, 20, true, 1)

    private fun plan(date: LocalDate = monday, wake: String = "05:35", course: String = "Struktur Data"): DayPlan {
        val cls = classSession.copy(courseName = course, day = date.dayOfWeek)
        return DayPlan(
            date = date,
            firstClass = cls,
            wakeAt = date.atTime(LocalTime.parse(wake)),
            prepStartAt = date.atTime(5, 40),
            departAt = date.atTime(6, 25),
            arriveAt = date.atTime(6, 50),
            classAt = date.atTime(7, 0),
            prepMinutes = 45,
            commuteMinutes = 25,
            tooEarly = LocalTime.parse(wake).isBefore(LocalTime.parse("04:00")),
        )
    }

    private fun input(
        plans: List<DayPlan> = listOf(plan()),
        activities: List<Pair<RoutineActivity, Estimate>> = emptyList(),
        commute: Pair<CommuteOption, Estimate>? = null,
        commuteTrialCount: Int = 0,
        exactAlarmGranted: Boolean = true,
        totalPrep: Int = 45,
        classes: List<ClassSession> = listOf(classSession),
    ) = InsightInput(classes, plans, activities, commute, commuteTrialCount, exactAlarmGranted, totalPrep, monday)

    @Test
    fun `alarm permission is highest priority`() {
        val list = InsightEngine.generate(input(exactAlarmGranted = false))
        assertEquals(1, list.first().priority)
        assertTrue(list.first().text.startsWith("Alarm bisa telat"))
    }

    @Test
    fun `too early wake up warning`() {
        val list = InsightEngine.generate(input(plans = listOf(plan(wake = "03:30"))))
        assertTrue(list.any { it.text.contains("Senin kamu harus bangun 03:30") })
    }

    @Test
    fun `accurate trial differs from manual estimate`() {
        val list = InsightEngine.generate(input(activities = listOf(
            shower to Estimate(26, EstimateSource.TRIAL_ACCURATE, 3),
        )))
        assertTrue(list.any { it.text == "Mandi kamu rata-rata 26 menit, 6 menit lebih lama dari perkiraan awal. Sudah kami pakai." })
    }

    @Test
    fun `manual commute without trials suggests testing`() {
        val commute = CommuteOption("motorcycle", Mode.MANUAL, 30, true) to Estimate(30, EstimateSource.MANUAL, 0)
        val list = InsightEngine.generate(input(commute = commute, commuteTrialCount = 0))
        assertTrue(list.any { it.text.startsWith("Perjalanan belum pernah diuji") })
    }

    @Test
    fun `rough trial shows remaining count`() {
        val list = InsightEngine.generate(input(activities = listOf(
            shower to Estimate(22, EstimateSource.TRIAL_ROUGH, 1),
        )))
        assertTrue(list.any { it.text == "Mandi: 1 dari 3 uji. 2 lagi sampai akurat." })
    }

    @Test
    fun `hardest day is always shown when classes exist`() {
        val list = InsightEngine.generate(input())
        assertTrue(list.any { it.text == "Hari terberat: Senin, bangun 05:35 untuk kelas Struktur Data 07:00." })
    }

    @Test
    fun `free weekdays are listed`() {
        val list = InsightEngine.generate(input(totalPrep = 45))
        assertTrue(list.any { it.text.contains("tanpa kelas. Alarm tidak dipasang.") })
    }

    @Test
    fun `long preparation warns`() {
        val list = InsightEngine.generate(input(totalPrep = 100))
        assertTrue(list.any { it.text.startsWith("Persiapan pagimu 100 menit") })
    }

    @Test
    fun `output is limited to three and sorted by priority`() {
        val list = InsightEngine.generate(input(
            exactAlarmGranted = false,
            plans = listOf(plan(wake = "03:30")),
            activities = listOf(shower to Estimate(26, EstimateSource.TRIAL_ACCURATE, 3)),
            totalPrep = 100,
        ))
        assertEquals(3, list.size)
        assertEquals(listOf(1, 2, 3), list.map { it.priority })
        assertFalse(list.any { it.priority == 8 })
    }
}
