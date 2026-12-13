package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.SettingsUpdateRequest
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class SettingsRepository(
    private val api: ApiService,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun observeSettings() = dao.observeSettings().map { (it ?: defaultEntity()).toDomain() }
    fun observeSkipDates() = dao.observeSkipDates().map { list -> list.map { LocalDate.parse(it.date) }.toSet() }

    suspend fun update(
        arriveEarly: Int? = null,
        trafficBuffer: Int? = null,
        wakeGrace: Int? = null,
        wakeAlarmEnabled: Boolean? = null,
        departAlarmEnabled: Boolean? = null,
        departReminderEnabled: Boolean? = null,
        routeHistoryOptIn: Boolean? = null,
    ): ApiResult<Unit> {
        return when (val result = safeApiCall {
            api.updateSettings(
                SettingsUpdateRequest(
                    arriveEarlyMinutes = arriveEarly,
                    trafficBufferMinutes = trafficBuffer,
                    wakeGraceMinutes = wakeGrace,
                    wakeAlarmEnabled = wakeAlarmEnabled,
                    departAlarmEnabled = departAlarmEnabled,
                    departReminderEnabled = departReminderEnabled,
                    routeHistoryOptIn = routeHistoryOptIn,
                ),
            )
        }) {
            is ApiResult.Success -> {
                dao.upsertSettings(result.data.data.toEntity())
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun refreshSkipDates(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.skipDates(LocalDate.now().toString()) }) {
            is ApiResult.Success -> {
                dao.replaceSkipDates(result.data.data)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun setSkipDate(date: LocalDate, skip: Boolean): ApiResult<Unit> {
        val result = safeApiCall {
            if (skip) api.putSkipDate(date.format(dateFormatter)) else api.deleteSkipDate(date.format(dateFormatter))
        }
        return when (result) {
            is ApiResult.Success -> {
                if (skip) dao.upsertSkipDate(id.campusmart.app.core.database.entity.SkipDateEntity(date.toString()))
                else dao.deleteSkipDate(date.toString())
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    private fun defaultEntity() = SettingsEntity(
        arriveEarlyMinutes = 10,
        trafficBufferMinutes = 0,
        wakeGraceMinutes = 5,
        wakeAlarmEnabled = true,
        departAlarmEnabled = true,
        departReminderEnabled = true,
    )
}
