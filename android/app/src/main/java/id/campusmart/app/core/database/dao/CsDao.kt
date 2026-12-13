package id.campusmart.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import id.campusmart.app.core.database.entity.ActiveTimerEntity
import id.campusmart.app.core.database.entity.ClassSessionEntity
import id.campusmart.app.core.database.entity.CommuteOptionEntity
import id.campusmart.app.core.database.entity.MorningHabitEntity
import id.campusmart.app.core.database.entity.PlaceEntity
import id.campusmart.app.core.database.entity.RouteEstimateEntity
import id.campusmart.app.core.database.entity.RoutineActivityEntity
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.database.entity.SkipDateEntity
import id.campusmart.app.core.database.entity.TrialEntity
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.database.entity.WakeupFeedbackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CsDao {
    @Query("SELECT * FROM user WHERE id = 1")
    fun observeUser(): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("SELECT * FROM places ORDER BY kind")
    fun observePlaces(): Flow<List<PlaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlace(place: PlaceEntity)

    @Query("SELECT * FROM class_sessions ORDER BY dayOfWeek, startTime")
    fun observeClasses(): Flow<List<ClassSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClass(session: ClassSessionEntity)

    @Query("DELETE FROM class_sessions WHERE id = :id")
    suspend fun deleteClass(id: Long)

    @Transaction
    suspend fun replaceClasses(classes: List<ClassSessionEntity>) {
        clearClasses()
        classes.forEach { upsertClass(it) }
    }

    @Query("SELECT * FROM routine_activities ORDER BY sortOrder")
    fun observeActivities(): Flow<List<RoutineActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(activity: RoutineActivityEntity)

    @Query("DELETE FROM routine_activities WHERE `key` = :key")
    suspend fun deleteActivity(key: String)

    @Transaction
    suspend fun replaceActivities(activities: List<RoutineActivityEntity>) {
        clearActivities()
        activities.forEach { upsertActivity(it) }
    }

    @Query("SELECT * FROM commute_options ORDER BY isPrimary DESC")
    fun observeCommute(): Flow<List<CommuteOptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommute(option: CommuteOptionEntity)

    @Query("DELETE FROM commute_options WHERE transport = :transport")
    suspend fun deleteCommute(transport: String)

    @Transaction
    suspend fun replaceCommute(options: List<CommuteOptionEntity>) {
        clearCommute()
        options.forEach { upsertCommute(it) }
    }

    @Query("SELECT * FROM trials ORDER BY endedAt DESC")
    fun observeTrials(): Flow<List<TrialEntity>>

    @Query("SELECT * FROM trials WHERE syncState = 'PENDING' ORDER BY endedAt")
    suspend fun pendingTrials(): List<TrialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrial(trial: TrialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrials(trials: List<TrialEntity>)

    @Query("UPDATE trials SET syncState = 'SYNCED' WHERE clientUuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)

    @Query("DELETE FROM trials WHERE clientUuid = :uuid")
    suspend fun deleteTrial(uuid: String)

    @Query("UPDATE trials SET status = :status WHERE clientUuid = :uuid")
    suspend fun updateTrialStatus(uuid: String, status: String)

    @Query("SELECT * FROM settings WHERE id = 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SettingsEntity)

    @Query("SELECT * FROM skip_dates ORDER BY date")
    fun observeSkipDates(): Flow<List<SkipDateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkipDate(date: SkipDateEntity)

    @Query("DELETE FROM skip_dates WHERE date = :date")
    suspend fun deleteSkipDate(date: String)

    @Transaction
    suspend fun replaceSkipDates(dates: List<String>) {
        clearSkipDates()
        dates.forEach { upsertSkipDate(SkipDateEntity(it)) }
    }

    @Query("SELECT * FROM active_timer WHERE id = 1")
    fun observeActiveTimer(): Flow<ActiveTimerEntity?>

    @Query("SELECT * FROM active_timer WHERE id = 1")
    suspend fun activeTimer(): ActiveTimerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveTimer(timer: ActiveTimerEntity)

    @Query("DELETE FROM active_timer")
    suspend fun clearActiveTimer()

    @Transaction
    suspend fun replaceBootstrap(
        user: UserEntity,
        places: List<PlaceEntity>,
        classes: List<ClassSessionEntity>,
        activities: List<RoutineActivityEntity>,
        commutes: List<CommuteOptionEntity>,
        trials: List<TrialEntity>,
        skipDates: List<String>,
        settings: SettingsEntity,
    ) {
        upsertUser(user)
        clearPlaces()
        places.forEach { upsertPlace(it) }
        clearClasses()
        classes.forEach { upsertClass(it) }
        clearActivities()
        activities.forEach { upsertActivity(it) }
        clearCommute()
        commutes.forEach { upsertCommute(it) }
        clearSyncedTrials()
        trials.forEach { upsertTrial(it) }
        clearSkipDates()
        skipDates.forEach { upsertSkipDate(SkipDateEntity(it)) }
        upsertSettings(settings)
    }

    @Query("DELETE FROM places")
    suspend fun clearPlaces()

    @Query("DELETE FROM class_sessions")
    suspend fun clearClasses()

    @Query("DELETE FROM routine_activities")
    suspend fun clearActivities()

    @Query("DELETE FROM commute_options")
    suspend fun clearCommute()

    @Query("DELETE FROM trials WHERE syncState = 'SYNCED'")
    suspend fun clearSyncedTrials()

    @Query("DELETE FROM skip_dates")
    suspend fun clearSkipDates()

    @Query("DELETE FROM trials")
    suspend fun clearTrials()

    @Query("DELETE FROM settings")
    suspend fun clearSettings()

    @Query("DELETE FROM user")
    suspend fun clearUser()

    @Query("SELECT * FROM morning_habits ORDER BY sortOrder, id")
    fun observeMorningHabits(): Flow<List<MorningHabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMorningHabit(habit: MorningHabitEntity)

    @Query("DELETE FROM morning_habits")
    suspend fun clearMorningHabits()

    @Transaction
    suspend fun replaceMorningHabits(habits: List<MorningHabitEntity>) {
        clearMorningHabits()
        habits.forEach { upsertMorningHabit(it) }
    }

    @Query("SELECT * FROM wakeup_feedbacks ORDER BY feedbackDate DESC")
    fun observeWakeupFeedbacks(): Flow<List<WakeupFeedbackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWakeupFeedback(feedback: WakeupFeedbackEntity)

    @Query("DELETE FROM wakeup_feedbacks")
    suspend fun clearWakeupFeedbacks()

    @Transaction
    suspend fun replaceWakeupFeedbacks(items: List<WakeupFeedbackEntity>) {
        clearWakeupFeedbacks()
        items.forEach { upsertWakeupFeedback(it) }
    }

    @Query("SELECT * FROM route_estimates")
    fun observeRouteEstimates(): Flow<List<RouteEstimateEntity>>

    @Query("SELECT * FROM route_estimates WHERE transportMode = :mode LIMIT 1")
    suspend fun routeEstimateForMode(mode: String): RouteEstimateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRouteEstimate(estimate: RouteEstimateEntity)

    @Query("DELETE FROM route_estimates")
    suspend fun clearRouteEstimates()

    @Transaction
    suspend fun clearAll() {
        clearPlaces()
        clearClasses()
        clearActivities()
        clearCommute()
        clearTrials()
        clearSkipDates()
        clearSettings()
        clearUser()
        clearActiveTimer()
        clearMorningHabits()
        clearWakeupFeedbacks()
        clearRouteEstimates()
    }
}
