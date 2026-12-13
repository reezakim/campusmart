package id.campusmart.app.domain

import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.DayPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmPlannerTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val monday = LocalDate.of(2026, 12, 14)
    private val classSession = ClassSession(1, "A", DayOfWeek.MONDAY, LocalTime.parse("07:00"), LocalTime.parse("09:30"), null)

    private fun plan(date: LocalDate, wake: String, depart: String) = DayPlan(
        date = date,
        firstClass = classSession.copy(day = date.dayOfWeek),
        wakeAt = date.atTime(LocalTime.parse(wake)),
        prepStartAt = date.atTime(5, 40),
        departAt = date.atTime(LocalTime.parse(depart)),
        arriveAt = date.atTime(6, 50),
        classAt = date.atTime(7, 0),
        prepMinutes = 45,
        commuteMinutes = 25,
        tooEarly = false,
    )

    private fun now(day: LocalDate = monday, time: String = "05:00") = ZonedDateTime.of(LocalDateTime.of(day, LocalTime.parse(time)), zone)

    @Test
    fun `disabled wake alarm produces no wake spec`() {
        val specs = AlarmPlanner.next(listOf(plan(monday, "05:35", "06:25")), AlarmSettings(wakeAlarmEnabled = false), now(), zone)
        assertTrue(specs.none { it.type == AlarmType.WAKE })
        assertTrue(specs.any { it.type == AlarmType.DEPART })
    }

    @Test
    fun `after wake time wake comes from next class day but depart stays today`() {
        val tuesday = plan(monday.plusDays(1), "05:35", "06:25")
        val specs = AlarmPlanner.next(listOf(plan(monday, "05:35", "06:25"), tuesday), AlarmSettings(), now(time = "05:45"), zone)
        val wake = specs.first { it.type == AlarmType.WAKE }
        val depart = specs.first { it.type == AlarmType.DEPART }
        assertEquals(tuesday.date, wake.planDate)
        assertEquals(monday, depart.planDate)
    }

    @Test
    fun `no class in seven days produces empty list`() {
        val specs = AlarmPlanner.next(emptyList(), AlarmSettings(), now(), zone)
        assertTrue(specs.isEmpty())
    }

    @Test
    fun `reminder is ten minutes before departure`() {
        val specs = AlarmPlanner.next(listOf(plan(monday, "05:35", "06:25")), AlarmSettings(), now(), zone)
        val reminder = specs.first { it.type == AlarmType.DEPART_REMINDER }
        assertEquals(6, reminder.triggerAt.hour)
        assertEquals(15, reminder.triggerAt.minute)
    }

    @Test
    fun `skipping tomorrow in user timezone shifts alarm to following class day`() {
        val sunday = monday.minusDays(1)
        val tomorrowMonday = WakeupFeedbackFormatter.tomorrowInZone(zone, today = sunday)
        assertEquals(monday, tomorrowMonday)

        val tuesdayClass = classSession.copy(id = 2, day = DayOfWeek.TUESDAY)
        val calc = PlanCalculator(
            classes = listOf(classSession, tuesdayClass),
            activities = emptyList(),
            commute = id.campusmart.app.domain.model.Estimate(25, id.campusmart.app.domain.model.EstimateSource.MANUAL, 0),
            settings = id.campusmart.app.domain.model.Settings(10, 0, 5),
            skipDates = setOf(tomorrowMonday),
        )
        val upcoming = calc.nextPlans(LocalDateTime.of(sunday, LocalTime.of(20, 0)), 7)
        val specs = AlarmPlanner.next(upcoming, AlarmSettings(), ZonedDateTime.of(sunday, LocalTime.of(20, 0), zone), zone)
        val wake = specs.first { it.type == AlarmType.WAKE }
        assertEquals(monday.plusDays(1), wake.planDate)
    }
}
