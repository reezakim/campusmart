package id.campusmart.app.domain

import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import java.time.LocalDate
import java.time.LocalDateTime

class PlanCalculator(
    private val classes: List<ClassSession>,
    private val activities: List<Pair<RoutineActivity, Estimate>>,
    private val commute: Estimate,
    private val settings: Settings,
    private val skipDates: Set<LocalDate>,
) {
    fun planFor(date: LocalDate): DayPlan? {
        if (date in skipDates) return null

        val first = classes.filter { it.day == date.dayOfWeek }.minByOrNull { it.start } ?: return null
        val classAt = date.atTime(first.start)
        val arriveAt = classAt.minusMinutes(settings.arriveEarly.toLong())
        val departAt = arriveAt
            .minusMinutes(commute.minutes.toLong())
            .minusMinutes(settings.trafficBuffer.toLong())

        val prepMinutes = activities.filter { it.first.enabled }.sumOf { it.second.minutes }
        val prepStartAt = departAt.minusMinutes(prepMinutes.toLong())
        val wakeAt = prepStartAt.minusMinutes(settings.wakeGrace.toLong())
        val tooEarly = wakeAt.toLocalTime().isBefore(java.time.LocalTime.of(4, 0)) || wakeAt.toLocalDate().isBefore(date)

        return DayPlan(
            date = date,
            firstClass = first,
            wakeAt = wakeAt,
            prepStartAt = prepStartAt,
            departAt = departAt,
            arriveAt = arriveAt,
            classAt = classAt,
            prepMinutes = prepMinutes,
            commuteMinutes = commute.minutes,
            tooEarly = tooEarly,
        )
    }

    fun nextPlans(now: LocalDateTime, days: Int = 7): List<DayPlan> {
        val start = now.toLocalDate()
        return (0 until days).mapNotNull { offset -> planFor(start.plusDays(offset.toLong())) }
            .filter { it.departAt.isAfter(now) }
            .sortedBy { it.departAt }
    }

    companion object {
        fun commuteEstimate(option: CommuteOption?, trials: List<id.campusmart.app.domain.model.Trial>): Estimate {
            if (option == null) return Estimate(0, id.campusmart.app.domain.model.EstimateSource.NOT_TESTED, 0)
            return Estimator.estimate(option.mode, option.manualMinutes, trials)
        }
    }
}
