package id.campusmart.app.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Mode { MANUAL, TRIAL }

enum class EstimateSource { MANUAL, NOT_TESTED, TRIAL_ROUGH, TRIAL_ACCURATE, ROUTE_BASELINE, ROUTE_HISTORICAL }

data class Estimate(
    val minutes: Int,
    val source: EstimateSource,
    val trialCount: Int,
)

data class Trial(
    val durationSeconds: Long,
    val endedAt: Instant,
    val kept: Boolean,
    val subjectType: String = "",
    val subjectKey: String = "",
    val clientUuid: String = "",
)

data class RoutineActivity(
    val key: String,
    val label: String,
    val mode: Mode,
    val manualMinutes: Int,
    val enabled: Boolean,
    val sortOrder: Int,
)

data class ClassSession(
    val id: Long,
    val courseName: String,
    val day: DayOfWeek,
    val start: LocalTime,
    val end: LocalTime,
    val room: String?,
    val sks: Int? = null,
)

data class CommuteOption(
    val transport: String,
    val mode: Mode,
    val manualMinutes: Int,
    val isPrimary: Boolean,
)

data class Settings(
    val arriveEarly: Int,
    val trafficBuffer: Int,
    val wakeGrace: Int,
    val wakeAlarmEnabled: Boolean = true,
    val departAlarmEnabled: Boolean = true,
    val departReminderEnabled: Boolean = true,
    val routeHistoryOptIn: Boolean = false,
)

data class DayPlan(
    val date: LocalDate,
    val firstClass: ClassSession,
    val wakeAt: LocalDateTime,
    val prepStartAt: LocalDateTime,
    val departAt: LocalDateTime,
    val arriveAt: LocalDateTime,
    val classAt: LocalDateTime,
    val prepMinutes: Int,
    val commuteMinutes: Int,
    val tooEarly: Boolean,
)
