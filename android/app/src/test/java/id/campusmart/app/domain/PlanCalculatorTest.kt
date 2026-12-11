package id.campusmart.app.domain

import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class PlanCalculatorTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val shower = RoutineActivity("shower", "Mandi", Mode.MANUAL, 20, true, 1)
    private val breakfast = RoutineActivity("breakfast", "Sarapan", Mode.MANUAL, 15, true, 2)
    private val dress = RoutineActivity("dress", "Bersiap", Mode.MANUAL, 10, true, 3)

    private fun calc(
        classes: List<ClassSession>,
        settings: Settings = Settings(10, 0, 5),
        skipDates: Set<LocalDate> = emptySet(),
        activities: List<Pair<RoutineActivity, Estimate>> = listOf(
            shower to Estimate(20, EstimateSource.MANUAL, 0),
            breakfast to Estimate(15, EstimateSource.MANUAL, 0),
            dress to Estimate(10, EstimateSource.MANUAL, 0),
        ),
    ) = PlanCalculator(classes, activities, Estimate(25, EstimateSource.MANUAL, 0), settings, skipDates)

    private fun classAt(day: DayOfWeek, start: String, id: Long = 1) = ClassSession(
        id, "Struktur Data", day, LocalTime.parse(start), LocalTime.parse(start).plusHours(2), "C-204",
    )

    @Test
    fun `normal monday plan`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00"), classAt(DayOfWeek.MONDAY, "13:00", 2)))
        val plan = calc.planFor(monday)!!
        assertEquals(LocalTime.parse("07:00"), plan.firstClass.start)
        assertEquals(LocalTime.parse("06:50"), plan.arriveAt.toLocalTime())
        assertEquals(LocalTime.parse("06:25"), plan.departAt.toLocalTime())
        assertEquals(LocalTime.parse("05:40"), plan.prepStartAt.toLocalTime())
        assertEquals(LocalTime.parse("05:35"), plan.wakeAt.toLocalTime())
        assertEquals(45, plan.prepMinutes)
    }

    @Test
    fun `day without class is null`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00")))
        assertNull(calc.planFor(monday.plusDays(1)))
    }

    @Test
    fun `skipped date is null`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00")), skipDates = setOf(monday))
        assertNull(calc.planFor(monday))
    }

    @Test
    fun `very early class wakes previous day`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "01:00")))
        val plan = calc.planFor(monday)!!
        assertEquals(monday.minusDays(1), plan.wakeAt.toLocalDate())
        assertEquals(LocalTime.parse("23:35"), plan.wakeAt.toLocalTime())
        assertTrue(plan.tooEarly)
    }

    @Test
    fun `traffic buffer shifts departure and wake`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00")), settings = Settings(10, 10, 5))
        val plan = calc.planFor(monday)!!
        assertEquals(LocalTime.parse("06:15"), plan.departAt.toLocalTime())
        assertEquals(LocalTime.parse("05:25"), plan.wakeAt.toLocalTime())
    }

    @Test
    fun `disabled activity is excluded`() {
        val activities = listOf(
            shower to Estimate(20, EstimateSource.MANUAL, 0),
            breakfast.copy(enabled = false) to Estimate(15, EstimateSource.MANUAL, 0),
            dress to Estimate(10, EstimateSource.MANUAL, 0),
        )
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00")), activities = activities)
        val plan = calc.planFor(monday)!!
        assertEquals(30, plan.prepMinutes)
        assertEquals(LocalTime.parse("05:50"), plan.wakeAt.toLocalTime())
    }

    @Test
    fun `next plans skips todays plan after departure`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00"), classAt(DayOfWeek.TUESDAY, "07:00", 2)))
        val plans = calc.nextPlans(LocalDateTime.of(monday, LocalTime.parse("06:30")))
        assertEquals(1, plans.size)
        assertEquals(monday.plusDays(1), plans.first().date)
    }

    @Test
    fun `next plans includes todays plan before departure`() {
        val calc = calc(listOf(classAt(DayOfWeek.MONDAY, "07:00")))
        val plans = calc.nextPlans(LocalDateTime.of(monday, LocalTime.parse("06:00")))
        assertEquals(1, plans.size)
        assertEquals(monday, plans.first().date)
    }

    @Test
    fun `sunday class is counted`() {
        val sunday = LocalDate.of(2026, 12, 20)
        val calc = calc(listOf(classAt(DayOfWeek.SUNDAY, "08:00")))
        assertEquals(sunday, calc.planFor(sunday)!!.date)
    }
}
