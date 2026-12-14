package id.campusmart.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import id.campusmart.app.MainActivity
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.datastore.SessionStore
import id.campusmart.app.data.toDomain
import id.campusmart.app.domain.AlarmPlanner
import id.campusmart.app.domain.AlarmSettings
import id.campusmart.app.domain.AlarmSpec
import id.campusmart.app.domain.AlarmType
import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.PlanCalculator
import id.campusmart.app.domain.RouteCommuteResolver
import id.campusmart.app.domain.model.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmScheduler(
    private val context: Context,
    private val dao: CsDao,
    private val sessionStore: SessionStore,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    suspend fun rescheduleAll() = withContext(Dispatchers.IO) {
        sessionStore.ensureLoaded()
        cancelAllInternal()
        if (sessionStore.tokenCache.isNullOrBlank()) return@withContext

        val user = dao.observeUser().first()
        val zone = runCatching { ZoneId.of(user?.timezone ?: "Asia/Jakarta") }
            .getOrDefault(ZoneId.of("Asia/Jakarta"))

        val classes = dao.observeClasses().first().map { it.toDomain() }
        val activities = dao.observeActivities().first()
        val trials = dao.observeTrials().first().map { it.toDomain() }
        val commutes = dao.observeCommute().first().map { it.toDomain() }
        val places = dao.observePlaces().first()
        val routeEstimates = dao.observeRouteEstimates().first().map { it.toDomain() }
        val settingsEntity = dao.observeSettings().first()
        val skipDates = dao.observeSkipDates().first().mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet()

        val settings = settingsEntity?.let {
            Settings(
                arriveEarly = it.arriveEarlyMinutes,
                trafficBuffer = it.trafficBufferMinutes,
                wakeGrace = it.wakeGraceMinutes,
                wakeAlarmEnabled = it.wakeAlarmEnabled,
                departAlarmEnabled = it.departAlarmEnabled,
                departReminderEnabled = it.departReminderEnabled,
                routeHistoryOptIn = it.routeHistoryOptIn,
            )
        } ?: Settings(10, 0, 5)

        val activityEstimates = activities.map { entity ->
            val activity = entity.toDomain()
            val related = trials.filter { it.subjectType == "activity" && it.subjectKey == activity.key }
            activity to Estimator.estimate(activity.mode, activity.manualMinutes, related)
        }
        val primary = commutes.firstOrNull { it.isPrimary }
        val commuteTrials = trials.filter { it.subjectType == "commute" && it.subjectKey == (primary?.transport ?: "") }
        val homePlace = places.firstOrNull { it.kind == "home" }
        val campusPlace = places.firstOrNull { it.kind == "campus" }
        val homeCoords = if (homePlace?.lat != null && homePlace.lng != null) homePlace.lat to homePlace.lng else null
        val campusCoords = if (campusPlace?.lat != null && campusPlace.lng != null) campusPlace.lat to campusPlace.lng else null
        val expectedRouteMode = primary?.transport?.let(RouteCommuteResolver::toRouteMode)
        val matchingRoute = expectedRouteMode?.let { mode ->
            routeEstimates.firstOrNull { it.transportMode == mode }
        }
        val commuteEstimate = RouteCommuteResolver.resolve(
            primaryOption = primary,
            trials = commuteTrials,
            cachedRoute = matchingRoute,
            homeCoords = homeCoords,
            campusCoords = campusCoords,
            nowMs = System.currentTimeMillis(),
        )

        val plans = PlanCalculator(classes, activityEstimates, commuteEstimate, settings, skipDates)
            .nextPlans(LocalDateTime.now(zone), 8)

        val specs = AlarmPlanner.next(
            plans = plans,
            settings = AlarmSettings(
                wakeAlarmEnabled = settings.wakeAlarmEnabled,
                departAlarmEnabled = settings.departAlarmEnabled,
                departReminderEnabled = settings.departReminderEnabled,
            ),
            now = ZonedDateTime.now(zone),
            zone = zone,
        )

        specs.forEach { schedule(it) }
    }

    fun scheduleDebugAlarmInOneMinute() {
        val trigger = System.currentTimeMillis() + 60_000
        val pi = PendingIntent.getBroadcast(
            context,
            AlarmType.WAKE.requestCode,
            Intent(context, AlarmReceiver::class.java)
                .putExtra("type", AlarmType.WAKE.name)
                .putExtra("planDate", LocalDate.now().toString()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val showPi = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager?.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, showPi), pi)
    }

    private fun schedule(spec: AlarmSpec) {
        val triggerAt = spec.triggerAt.toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(
            context,
            spec.type.requestCode,
            Intent(context, AlarmReceiver::class.java)
                .putExtra("type", spec.type.name)
                .putExtra("planDate", spec.planDate.toString()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val showPi = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        val canExact = if (Build.VERSION.SDK_INT >= 31) {
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }

        if (spec.type == AlarmType.DEPART_REMINDER || !canExact) {
            alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            alarmManager?.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showPi), pi)
        }
    }

    fun cancelAll() {
        cancelAllInternal()
    }

    private fun cancelAllInternal() {
        AlarmType.entries.forEach { type ->
            val pi = PendingIntent.getBroadcast(
                context,
                type.requestCode,
                Intent(context, AlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                alarmManager?.cancel(pi)
                pi.cancel()
            }
        }
    }
}
