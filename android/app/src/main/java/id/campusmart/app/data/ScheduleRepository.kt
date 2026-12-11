package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.ClassSessionEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.ClassSessionRequest
import id.campusmart.app.core.network.dto.WarningDto
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ClassInput(
    val id: Long? = null,
    val courseName: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String? = null,
    val sks: Int? = null,
    val room: String? = null,
    val lecturer: String? = null,
)

class ScheduleRepository(
    private val api: ApiService,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    fun observeClasses() = dao.observeClasses().map { list -> list.map { it.toDomain() } }

    suspend fun refresh(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.classSessions() }) {
            is ApiResult.Success -> {
                dao.replaceClasses(result.data.data.map { it.toEntity() })
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun save(input: ClassInput): ApiResult<List<WarningDto>> {
        val body = ClassSessionRequest(
            courseName = input.courseName,
            dayOfWeek = input.dayOfWeek,
            startTime = input.startTime,
            endTime = input.endTime,
            sks = input.sks,
            room = input.room,
            lecturer = input.lecturer,
        )
        val result = safeApiCall {
            if (input.id == null) api.createClassSession(body) else api.updateClassSession(input.id, body)
        }
        return when (result) {
            is ApiResult.Success -> {
                dao.upsertClass(result.data.data.toEntity())
                alarmScheduler.rescheduleAll()
                ApiResult.Success(result.data.warnings)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun delete(id: Long): ApiResult<Unit> {
        return when (val result = safeApiCall { api.deleteClassSession(id) }) {
            is ApiResult.Success -> {
                dao.deleteClass(id)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    fun entityFor(input: ClassInput): ClassSessionEntity = ClassSessionEntity(
        id = input.id ?: 0,
        courseName = input.courseName,
        dayOfWeek = input.dayOfWeek,
        startTime = input.startTime,
        endTime = input.endTime ?: input.startTime,
        room = input.room,
        lecturer = input.lecturer,
        sks = input.sks,
    )
}
