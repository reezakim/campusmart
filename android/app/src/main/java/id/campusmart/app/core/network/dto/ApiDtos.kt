package id.campusmart.app.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class ErrorBodyDto(
    val message: String? = null,
    val errors: Map<String, List<String>> = emptyMap(),
)

@Serializable
data class DataResponse<T>(val data: T)

@Serializable
data class ProfileDto(
    val universityId: Long? = null,
    val university: String = "",
    val faculty: String? = null,
    val major: String? = null,
    val semester: Int? = null,
)

@Serializable
data class SettingsDto(
    val arriveEarlyMinutes: Int = 10,
    val trafficBufferMinutes: Int = 0,
    val wakeGraceMinutes: Int = 5,
    val wakeAlarmEnabled: Boolean = true,
    val departAlarmEnabled: Boolean = true,
    val departReminderEnabled: Boolean = true,
)

@Serializable
data class UserDto(
    val id: Long,
    val email: String,
    val name: String,
    val nickname: String? = null,
    val avatarUrl: String? = null,
    val timezone: String = "Asia/Jakarta",
    val onboardingStep: String = "profile",
    val profile: ProfileDto? = null,
    val settings: SettingsDto? = null,
)

@Serializable
data class GoogleLoginRequest(val idToken: String, val deviceName: String? = null)

@Serializable
data class GoogleLoginData(val token: String, val isNewUser: Boolean, val user: UserDto)

@Serializable
data class PlaceDto(
    val id: Long,
    val kind: String,
    val label: String,
    val address: String,
    val building: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val coordinateSource: String? = null,
    val universityId: Long? = null,
    val universityCampusId: Long? = null,
)

@Serializable
data class PlaceRequest(
    val label: String,
    val address: String,
    val building: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val coordinateSource: String? = null,
    val universityId: Long? = null,
    val universityCampusId: Long? = null,
)

@Serializable
data class ClassSessionDto(
    val id: Long,
    val courseName: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val room: String? = null,
    val lecturer: String? = null,
    val sks: Int? = null,
)

@Serializable
data class ClassSessionRequest(
    val courseName: String? = null,
    val dayOfWeek: Int? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val sks: Int? = null,
    val room: String? = null,
    val lecturer: String? = null,
)

@Serializable
data class WarningDto(val type: String, val withId: Long, val message: String)

@Serializable
data class ClassSessionResponse(
    val data: ClassSessionDto,
    val warnings: List<WarningDto> = emptyList(),
)

@Serializable
data class RoutineActivityDto(
    val key: String,
    val label: String,
    val icon: String,
    val mode: String,
    val manualMinutes: Int,
    val isEnabled: Boolean,
    val sortOrder: Int,
)

@Serializable
data class RoutineActivityCreateRequest(
    val label: String,
    val icon: String,
    val manualMinutes: Int,
)

@Serializable
data class RoutineActivityUpdateRequest(
    val label: String? = null,
    val icon: String? = null,
    val mode: String? = null,
    val manualMinutes: Int? = null,
    val isEnabled: Boolean? = null,
    val sortOrder: Int? = null,
)

@Serializable
data class CommuteOptionDto(
    val transport: String,
    val mode: String,
    val manualMinutes: Int,
    val isPrimary: Boolean,
)

@Serializable
data class CommuteOptionRequest(val mode: String, val manualMinutes: Int, val isPrimary: Boolean)

@Serializable
data class TrialDto(
    val clientUuid: String,
    val subjectType: String,
    val subjectKey: String,
    val startedAt: String,
    val endedAt: String,
    val durationSeconds: Long,
    val status: String,
)

@Serializable
data class TrialBatchItem(
    val clientUuid: String,
    val subjectType: String,
    val subjectKey: String,
    val startedAt: String,
    val endedAt: String,
    val status: String,
)

@Serializable
data class TrialBatchRequest(val trials: List<TrialBatchItem>)

@Serializable
data class RejectedTrialDto(val clientUuid: String, val message: String)

@Serializable
data class TrialBatchResult(
    val saved: List<String> = emptyList(),
    val duplicates: List<String> = emptyList(),
    val rejected: List<RejectedTrialDto> = emptyList(),
)

@Serializable
data class TrialStatusRequest(val status: String)

@Serializable
data class OnboardingRequest(val step: String)

@Serializable
data class UpdateProfileRequest(
    val nickname: String? = null,
    val timezone: String? = null,
    val profile: ProfileUpdateDto? = null,
)

@Serializable
data class ProfileUpdateDto(
    val university: String,
    val universityId: Long? = null,
    val faculty: String? = null,
    val major: String? = null,
    val semester: Int? = null,
)

@Serializable
data class SettingsUpdateRequest(
    val arriveEarlyMinutes: Int? = null,
    val trafficBufferMinutes: Int? = null,
    val wakeGraceMinutes: Int? = null,
    val wakeAlarmEnabled: Boolean? = null,
    val departAlarmEnabled: Boolean? = null,
    val departReminderEnabled: Boolean? = null,
)

@Serializable
data class DeleteAccountRequest(val confirm: String)

@Serializable
data class BootstrapDto(
    val user: UserDto,
    val places: List<PlaceDto> = emptyList(),
    val classSessions: List<ClassSessionDto> = emptyList(),
    val routineActivities: List<RoutineActivityDto> = emptyList(),
    val commuteOptions: List<CommuteOptionDto> = emptyList(),
    val trials: List<TrialDto> = emptyList(),
    val skipDates: List<String> = emptyList(),
)

@Serializable
data class PaginationMetaDto(
    val currentPage: Int = 1,
    val perPage: Int = 20,
    val total: Int = 0,
    val lastPage: Int = 1,
)

@Serializable
data class UniversityDto(
    val id: Long,
    val npsn: String? = null,
    val name: String,
    val institutionType: String? = null,
    val institutionGroup: String? = null,
    val province: String? = null,
    val regency: String? = null,
    val accreditationStatus: String? = null,
)

@Serializable
data class UniversityCampusDto(
    val id: Long,
    val name: String,
    val address: String? = null,
    val province: String? = null,
    val regency: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val coordinateSource: String? = null,
    val isPrimary: Boolean = false,
    val verifiedAt: String? = null,
)

@Serializable
data class UniversityDetailDto(
    val id: Long,
    val npsn: String? = null,
    val name: String,
    val institutionType: String? = null,
    val institutionGroup: String? = null,
    val province: String? = null,
    val regency: String? = null,
    val accreditationStatus: String? = null,
    val campuses: List<UniversityCampusDto> = emptyList(),
)

@Serializable
data class UniversitySearchResponse(
    val data: List<UniversityDto> = emptyList(),
    val meta: PaginationMetaDto = PaginationMetaDto(),
)

@Serializable
data class MorningHabitDto(
    val id: Long,
    val title: String,
    val sortOrder: Int = 1,
    val isActive: Boolean = true,
    val completedToday: Boolean = false,
)

@Serializable
data class HabitDayStatDto(
    val date: String,
    val completed: Int = 0,
    val total: Int = 0,
)

@Serializable
data class HabitStatsDto(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val weeklyCompletionRate: Int = 0,
    val weeklyDays: List<HabitDayStatDto> = emptyList(),
)

@Serializable
data class WakeupFeedbackDto(
    val id: Long? = null,
    val feedbackDate: String,
    val plannedWakeAt: String,
    val actualWakeAt: String,
    val delayMinutes: Int,
    val note: String? = null,
)

@Serializable
data class MorningHabitsDashboardDto(
    val date: String,
    val habits: List<MorningHabitDto> = emptyList(),
    val stats: HabitStatsDto = HabitStatsDto(),
    val todayWakeupFeedback: WakeupFeedbackDto? = null,
    val recentWakeupFeedbacks: List<WakeupFeedbackDto> = emptyList(),
)

@Serializable
data class CreateMorningHabitRequest(val title: String)

@Serializable
data class WakeupFeedbackRequest(
    val plannedWakeAt: String,
    val actualWakeAt: String,
    val note: String? = null,
)
