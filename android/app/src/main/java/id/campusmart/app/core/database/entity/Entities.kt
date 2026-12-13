package id.campusmart.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user")
data class UserEntity(
    @PrimaryKey val id: Long = 1,
    val serverId: Long,
    val email: String,
    val name: String,
    val nickname: String?,
    val avatarUrl: String?,
    val timezone: String,
    val onboardingStep: String,
    val university: String?,
    val faculty: String?,
    val major: String?,
    val semester: Int?,
    val universityId: Long? = null,
)

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey val kind: String,
    val label: String,
    val address: String,
    val building: String?,
    val lat: Double? = null,
    val lng: Double? = null,
    val coordinateSource: String? = null,
    val universityId: Long? = null,
    val universityCampusId: Long? = null,
)

@Entity(tableName = "class_sessions")
data class ClassSessionEntity(
    @PrimaryKey val id: Long,
    val courseName: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val room: String?,
    val lecturer: String?,
    val sks: Int?,
)

@Entity(tableName = "routine_activities")
data class RoutineActivityEntity(
    @PrimaryKey val key: String,
    val label: String,
    val icon: String,
    val mode: String,
    val manualMinutes: Int,
    val isEnabled: Boolean,
    val sortOrder: Int,
)

@Entity(tableName = "commute_options")
data class CommuteOptionEntity(
    @PrimaryKey val transport: String,
    val mode: String,
    val manualMinutes: Int,
    val isPrimary: Boolean,
)

@Entity(tableName = "trials")
data class TrialEntity(
    @PrimaryKey val clientUuid: String,
    val subjectType: String,
    val subjectKey: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationSeconds: Long,
    val status: String,
    val syncState: String,
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val arriveEarlyMinutes: Int,
    val trafficBufferMinutes: Int,
    val wakeGraceMinutes: Int,
    val wakeAlarmEnabled: Boolean,
    val departAlarmEnabled: Boolean,
    val departReminderEnabled: Boolean,
    val routeHistoryOptIn: Boolean = false,
)

@Entity(tableName = "skip_dates")
data class SkipDateEntity(
    @PrimaryKey val date: String,
)

@Entity(tableName = "active_timer")
data class ActiveTimerEntity(
    @PrimaryKey val id: Int = 1,
    val subjectType: String,
    val subjectKey: String,
    val label: String,
    val startedAt: Long,
)

@Entity(tableName = "morning_habits")
data class MorningHabitEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val sortOrder: Int,
    val isActive: Boolean,
    val completedToday: Boolean,
    val snapshotDate: String,
)

@Entity(tableName = "wakeup_feedbacks")
data class WakeupFeedbackEntity(
    @PrimaryKey val feedbackDate: String,
    val plannedWakeAt: String,
    val actualWakeAt: String,
    val delayMinutes: Int,
    val note: String?,
)

@Entity(tableName = "route_estimates")
data class RouteEstimateEntity(
    @PrimaryKey val transportMode: String,
    val costingProfile: String,
    val routeFingerprint: String,
    val originLat: Double,
    val originLng: Double,
    val destLat: Double,
    val destLng: Double,
    val distanceMeters: Int,
    val durationSeconds: Int,
    val baselineDurationSeconds: Int,
    val historicalMedianSeconds: Int?,
    val historicalP80Seconds: Int?,
    val estimateSource: String,
    val sampleCount: Int,
    val computedAtMs: Long,
    val expiresAtMs: Long,
)
