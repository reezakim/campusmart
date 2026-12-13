package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.datastore.SessionStore
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.safeApiCall

class BootstrapRepository(
    private val api: ApiService,
    private val dao: CsDao,
    private val sessionStore: SessionStore,
    private val alarmScheduler: AlarmScheduler,
) {
    suspend fun refresh(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.bootstrap() }) {
            is ApiResult.Success -> {
                val data = result.data.data
                dao.replaceBootstrap(
                    user = data.user.toEntity(),
                    places = data.places.map { it.toEntity() },
                    classes = data.classSessions.map { it.toEntity() },
                    activities = data.routineActivities.map { it.toEntity() },
                    commutes = data.commuteOptions.map { it.toEntity() },
                    trials = data.trials.map { it.toEntity() },
                    skipDates = data.skipDates,
                    settings = (data.user.settings ?: id.campusmart.app.core.network.dto.SettingsDto()).toEntity(),
                )
                sessionStore.updateOnboardingStep(data.user.onboardingStep)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }
}
