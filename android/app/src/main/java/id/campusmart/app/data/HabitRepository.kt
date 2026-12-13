package id.campusmart.app.data

import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.CreateMorningHabitRequest
import id.campusmart.app.core.network.dto.MorningHabitsDashboardDto
import id.campusmart.app.core.network.dto.WakeupFeedbackDto
import id.campusmart.app.core.network.dto.WakeupFeedbackRequest
import id.campusmart.app.core.network.safeApiCall
import java.time.Instant
import java.time.LocalDate

class HabitRepository(
    private val api: ApiService,
    private val dao: CsDao,
) {
    fun observeHabits() = dao.observeMorningHabits()
    fun observeWakeupFeedbacks() = dao.observeWakeupFeedbacks()

    suspend fun fetchDashboard(date: LocalDate? = null): ApiResult<MorningHabitsDashboardDto> {
        return when (val result = safeApiCall { api.morningHabits(date?.toString()) }) {
            is ApiResult.Success -> {
                val dashboard = result.data.data
                dao.replaceMorningHabits(dashboard.habits.map { it.toEntity(dashboard.date) })
                dao.replaceWakeupFeedbacks(dashboard.recentWakeupFeedbacks.map { it.toEntity() })
                ApiResult.Success(dashboard)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun createHabit(title: String): ApiResult<Unit> {
        return when (val result = safeApiCall { api.createMorningHabit(CreateMorningHabitRequest(title.trim())) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun deleteHabit(id: Long): ApiResult<Unit> {
        return when (val result = safeApiCall { api.deleteMorningHabit(id) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun setHabitCompleted(id: Long, date: LocalDate, completed: Boolean): ApiResult<Unit> {
        val dateStr = date.toString()
        return when (val result = safeApiCall {
            if (completed) api.checkMorningHabit(id, dateStr) else api.uncheckMorningHabit(id, dateStr)
        }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun saveWakeupFeedback(
        date: LocalDate,
        plannedWakeAt: Instant,
        actualWakeAt: Instant,
        note: String?,
    ): ApiResult<WakeupFeedbackDto> {
        val body = WakeupFeedbackRequest(
            plannedWakeAt = plannedWakeAt.toString(),
            actualWakeAt = actualWakeAt.toString(),
            note = note?.trim()?.ifBlank { null },
        )
        return when (val result = safeApiCall { api.putWakeupFeedback(date.toString(), body) }) {
            is ApiResult.Success -> {
                dao.upsertWakeupFeedback(result.data.data.toEntity())
                ApiResult.Success(result.data.data)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }
}
