package id.campusmart.app.data

import id.campusmart.app.core.database.entity.ClassSessionEntity
import id.campusmart.app.core.database.entity.CommuteOptionEntity
import id.campusmart.app.core.database.entity.MorningHabitEntity
import id.campusmart.app.core.database.entity.PlaceEntity
import id.campusmart.app.core.database.entity.RouteEstimateEntity
import id.campusmart.app.core.database.entity.RoutineActivityEntity
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.database.entity.TrialEntity
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.database.entity.WakeupFeedbackEntity
import id.campusmart.app.core.network.dto.ClassSessionDto
import id.campusmart.app.core.network.dto.CommuteOptionDto
import id.campusmart.app.core.network.dto.MorningHabitDto
import id.campusmart.app.core.network.dto.PlaceDto
import id.campusmart.app.core.network.dto.RoutineActivityDto
import id.campusmart.app.core.network.dto.SettingsDto
import id.campusmart.app.core.network.dto.TrialDto
import id.campusmart.app.core.network.dto.UserDto
import id.campusmart.app.core.network.dto.WakeupFeedbackDto
import id.campusmart.app.domain.CachedRouteEstimate
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

fun UserDto.toEntity(): UserEntity = UserEntity(
    id = 1,
    serverId = id,
    email = email,
    name = name,
    nickname = nickname,
    avatarUrl = avatarUrl,
    timezone = timezone,
    onboardingStep = onboardingStep,
    university = profile?.university,
    faculty = profile?.faculty,
    major = profile?.major,
    semester = profile?.semester,
    universityId = profile?.universityId,
)

fun SettingsDto.toEntity(): SettingsEntity = SettingsEntity(
    arriveEarlyMinutes = arriveEarlyMinutes,
    trafficBufferMinutes = trafficBufferMinutes,
    wakeGraceMinutes = wakeGraceMinutes,
    wakeAlarmEnabled = wakeAlarmEnabled,
    departAlarmEnabled = departAlarmEnabled,
    departReminderEnabled = departReminderEnabled,
    routeHistoryOptIn = routeHistoryOptIn,
)

fun SettingsEntity.toDomain(): Settings = Settings(
    arriveEarly = arriveEarlyMinutes,
    trafficBuffer = trafficBufferMinutes,
    wakeGrace = wakeGraceMinutes,
    wakeAlarmEnabled = wakeAlarmEnabled,
    departAlarmEnabled = departAlarmEnabled,
    departReminderEnabled = departReminderEnabled,
    routeHistoryOptIn = routeHistoryOptIn,
)

fun PlaceDto.toEntity(): PlaceEntity = PlaceEntity(
    kind = kind,
    label = label,
    address = address,
    building = building,
    lat = lat,
    lng = lng,
    coordinateSource = coordinateSource,
    universityId = universityId,
    universityCampusId = universityCampusId,
)

fun MorningHabitDto.toEntity(snapshotDate: String): MorningHabitEntity = MorningHabitEntity(
    id = id,
    title = title,
    sortOrder = sortOrder,
    isActive = isActive,
    completedToday = completedToday,
    snapshotDate = snapshotDate,
)

fun WakeupFeedbackDto.toEntity(): WakeupFeedbackEntity = WakeupFeedbackEntity(
    feedbackDate = feedbackDate,
    plannedWakeAt = plannedWakeAt,
    actualWakeAt = actualWakeAt,
    delayMinutes = delayMinutes,
    note = note,
)

fun RouteEstimateEntity.toDomain(): CachedRouteEstimate = CachedRouteEstimate(
    transportMode = transportMode,
    originLat = originLat,
    originLng = originLng,
    destLat = destLat,
    destLng = destLng,
    baselineDurationSeconds = baselineDurationSeconds,
    historicalP80Seconds = historicalP80Seconds,
    estimateSource = estimateSource,
    sampleCount = sampleCount,
    expiresAtMs = expiresAtMs,
)

fun ClassSessionDto.toEntity(): ClassSessionEntity = ClassSessionEntity(
    id = id,
    courseName = courseName,
    dayOfWeek = dayOfWeek,
    startTime = normalizeTime(startTime),
    endTime = normalizeTime(endTime),
    room = room,
    lecturer = lecturer,
    sks = sks,
)

fun ClassSessionEntity.toDomain(): ClassSession = ClassSession(
    id = id,
    courseName = courseName,
    day = DayOfWeek.of(dayOfWeek),
    start = LocalTime.parse(startTime.take(5)),
    end = LocalTime.parse(endTime.take(5)),
    room = room,
    sks = sks,
)

fun RoutineActivityDto.toEntity(): RoutineActivityEntity = RoutineActivityEntity(
    key = key,
    label = label,
    icon = icon,
    mode = mode,
    manualMinutes = manualMinutes,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
)

fun RoutineActivityEntity.toDomain(): RoutineActivity = RoutineActivity(
    key = key,
    label = label,
    mode = if (mode == "trial") Mode.TRIAL else Mode.MANUAL,
    manualMinutes = manualMinutes,
    enabled = isEnabled,
    sortOrder = sortOrder,
)

fun CommuteOptionDto.toEntity(): CommuteOptionEntity = CommuteOptionEntity(
    transport = transport,
    mode = mode,
    manualMinutes = manualMinutes,
    isPrimary = isPrimary,
)

fun CommuteOptionEntity.toDomain(): CommuteOption = CommuteOption(
    transport = transport,
    mode = if (mode == "trial") Mode.TRIAL else Mode.MANUAL,
    manualMinutes = manualMinutes,
    isPrimary = isPrimary,
)

fun TrialDto.toEntity(syncState: String = "SYNCED"): TrialEntity = TrialEntity(
    clientUuid = clientUuid,
    subjectType = subjectType,
    subjectKey = subjectKey,
    startedAt = Instant.parse(startedAt).toEpochMilli(),
    endedAt = Instant.parse(endedAt).toEpochMilli(),
    durationSeconds = durationSeconds,
    status = status,
    syncState = syncState,
)

fun TrialEntity.toDomain(): Trial = Trial(
    durationSeconds = durationSeconds,
    endedAt = Instant.ofEpochMilli(endedAt),
    kept = status == "kept",
    subjectType = subjectType,
    subjectKey = subjectKey,
    clientUuid = clientUuid,
)

fun normalizeTime(value: String): String = value.take(5)
