package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.RoutineActivityEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.RoutineActivityCreateRequest
import id.campusmart.app.core.network.dto.RoutineActivityUpdateRequest
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoutineRepository(
    private val api: ApiService,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    fun observeActivities() = dao.observeActivities().map { list -> list.map { it.toDomain() } }
    fun observeTrials() = dao.observeTrials().map { list -> list.map { it.toDomain() } }

    suspend fun refresh(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.routineActivities() }) {
            is ApiResult.Success -> {
                dao.replaceActivities(result.data.data.map { it.toEntity() })
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun update(
        key: String,
        label: String? = null,
        icon: String? = null,
        mode: String? = null,
        manualMinutes: Int? = null,
        isEnabled: Boolean? = null,
        sortOrder: Int? = null,
    ): ApiResult<Unit> {
        return when (val result = safeApiCall {
            api.updateRoutineActivity(
                key,
                RoutineActivityUpdateRequest(label, icon, mode, manualMinutes, isEnabled, sortOrder),
            )
        }) {
            is ApiResult.Success -> {
                dao.upsertActivity(result.data.data.toEntity())
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun add(label: String, icon: String, manualMinutes: Int): ApiResult<Unit> {
        return when (val result = safeApiCall {
            api.createRoutineActivity(RoutineActivityCreateRequest(label, icon, manualMinutes))
        }) {
            is ApiResult.Success -> {
                dao.upsertActivity(result.data.data.toEntity())
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun delete(key: String): ApiResult<Unit> {
        return when (val result = safeApiCall { api.deleteRoutineActivity(key) }) {
            is ApiResult.Success -> {
                dao.deleteActivity(key)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    fun activity(key: String, activities: List<RoutineActivityEntity>): RoutineActivityEntity? =
        activities.firstOrNull { it.key == key }
}
