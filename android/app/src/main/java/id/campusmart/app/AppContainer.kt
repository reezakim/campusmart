package id.campusmart.app

import android.content.Context
import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.CsDatabase
import id.campusmart.app.core.datastore.SessionStore
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.NetworkModule
import id.campusmart.app.data.AuthRepository
import id.campusmart.app.data.BootstrapRepository
import id.campusmart.app.data.CommuteRepository
import id.campusmart.app.data.ProfileRepository
import id.campusmart.app.data.RoutineRepository
import id.campusmart.app.data.ScheduleRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.data.TrialRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val sessionStore = SessionStore(appContext)
    val db = CsDatabase.build(appContext)
    val dao = db.dao()
    val api: ApiService = NetworkModule.createApi(BuildConfig.API_BASE_URL, sessionStore)
    val alarmScheduler = AlarmScheduler(appContext, dao, sessionStore)

    val authRepository = AuthRepository(api, sessionStore, dao, alarmScheduler)
    val bootstrapRepository = BootstrapRepository(api, dao, sessionStore)
    val profileRepository = ProfileRepository(api, dao)
    val scheduleRepository = ScheduleRepository(api, dao, alarmScheduler)
    val routineRepository = RoutineRepository(api, dao, alarmScheduler)
    val commuteRepository = CommuteRepository(api, dao, alarmScheduler)
    val settingsRepository = SettingsRepository(api, dao, alarmScheduler)
    val trialRepository = TrialRepository(appContext, api, dao, alarmScheduler)
}
