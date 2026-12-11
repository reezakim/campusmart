package id.campusmart.app.domain

import id.campusmart.app.domain.model.DayPlan
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class AlarmType(val requestCode: Int) { WAKE(1001), DEPART(1002), DEPART_REMINDER(1003) }

data class AlarmSpec(val type: AlarmType, val triggerAt: ZonedDateTime, val planDate: LocalDate)

data class AlarmSettings(
    val wakeAlarmEnabled: Boolean = true,
    val departAlarmEnabled: Boolean = true,
    val departReminderEnabled: Boolean = true,
)

object AlarmPlanner {
    fun next(
        plans: List<DayPlan>,
        settings: AlarmSettings,
        now: ZonedDateTime,
        zone: ZoneId,
    ): List<AlarmSpec> {
        val specs = mutableListOf<AlarmSpec>()

        if (settings.wakeAlarmEnabled) {
            plans.map { it to it.wakeAt.atZone(zone) }
                .filter { (_, time) -> time.isAfter(now) }
                .minByOrNull { (_, time) -> time }
                ?.let { (plan, time) -> specs += AlarmSpec(AlarmType.WAKE, time, plan.date) }
        }

        if (settings.departAlarmEnabled) {
            plans.map { it to it.departAt.atZone(zone) }
                .filter { (_, time) -> time.isAfter(now) }
                .minByOrNull { (_, time) -> time }
                ?.let { (plan, time) -> specs += AlarmSpec(AlarmType.DEPART, time, plan.date) }
        }

        if (settings.departReminderEnabled) {
            plans.map { it to it.departAt.minusMinutes(10).atZone(zone) }
                .filter { (_, time) -> time.isAfter(now) }
                .minByOrNull { (_, time) -> time }
                ?.let { (plan, time) -> specs += AlarmSpec(AlarmType.DEPART_REMINDER, time, plan.date) }
        }

        return specs
    }
}
