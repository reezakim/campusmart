package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.CommuteOptionRequest
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class CommuteRepository(
    private val api: ApiService,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    fun observeCommute() = dao.observeCommute().map { list -> list.map { it.toDomain() } }

    suspend fun refresh(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.commuteOptions() }) {
            is ApiResult.Success -> {
                dao.replaceCommute(result.data.data.map { it.toEntity() })
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun save(transport: String, mode: String, manualMinutes: Int, isPrimary: Boolean): ApiResult<Unit> {
        return when (val result = safeApiCall {
            api.putCommuteOption(transport, CommuteOptionRequest(mode, manualMinutes, isPrimary))
        }) {
            is ApiResult.Success -> {
                val option = result.data.data
                if (isPrimary) {
                    val all = dao.observeCommute().first()
                    all.filter { it.transport != transport }.forEach {
                        dao.upsertCommute(it.copy(isPrimary = false))
                    }
                }
                dao.upsertCommute(option.toEntity())
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun delete(transport: String): ApiResult<Unit> {
        return when (val result = safeApiCall { api.deleteCommuteOption(transport) }) {
            is ApiResult.Success -> {
                dao.deleteCommute(transport)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }
}
