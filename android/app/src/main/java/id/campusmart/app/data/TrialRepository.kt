package id.campusmart.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.alarm.TrialNotification
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.ActiveTimerEntity
import id.campusmart.app.core.database.entity.TrialEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.TrialBatchItem
import id.campusmart.app.core.network.dto.TrialBatchRequest
import id.campusmart.app.core.network.dto.TrialBatchResult
import id.campusmart.app.core.network.safeApiCall
import id.campusmart.app.sync.TrialSyncWorker
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID

class TrialRepository(
    private val context: Context,
    private val api: ApiService,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    fun observeTrials() = dao.observeTrials().map { list -> list.map { it.toDomain() } }
    fun observeActiveTimer() = dao.observeActiveTimer()

    suspend fun start(subjectType: String, subjectKey: String, label: String): Boolean {
        if (dao.activeTimer() != null) return false
        val startedAt = System.currentTimeMillis()
        dao.upsertActiveTimer(
            ActiveTimerEntity(subjectType = subjectType, subjectKey = subjectKey, label = label, startedAt = startedAt),
        )
        TrialNotification.show(context, label, startedAt)
        return true
    }

    suspend fun finish(): TrialEntity? {
        val timer = dao.activeTimer() ?: return null
        val endedAt = System.currentTimeMillis()
        val durationSeconds = (endedAt - timer.startedAt) / 1000
        val status = if (id.campusmart.app.domain.Estimator.autoDiscard(durationSeconds)) "discarded" else "kept"
        val trial = TrialEntity(
            clientUuid = UUID.randomUUID().toString(),
            subjectType = timer.subjectType,
            subjectKey = timer.subjectKey,
            startedAt = timer.startedAt,
            endedAt = endedAt,
            durationSeconds = durationSeconds,
            status = status,
            syncState = "PENDING",
        )
        dao.upsertTrial(trial)
        dao.clearActiveTimer()
        TrialNotification.cancel(context)
        enqueueSync()
        alarmScheduler.rescheduleAll()
        return trial
    }

    suspend fun cancel() {
        dao.clearActiveTimer()
        TrialNotification.cancel(context)
    }

    suspend fun updateStatus(clientUuid: String, status: String): ApiResult<Unit> {
        return when (val result = safeApiCall {
            api.updateTrial(clientUuid, id.campusmart.app.core.network.dto.TrialStatusRequest(status))
        }) {
            is ApiResult.Success -> {
                dao.updateTrialStatus(clientUuid, status)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun delete(clientUuid: String): ApiResult<Unit> {
        return when (val result = safeApiCall { api.deleteTrial(clientUuid) }) {
            is ApiResult.Success -> {
                dao.deleteTrial(clientUuid)
                alarmScheduler.rescheduleAll()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun refresh(subjectType: String? = null, subjectKey: String? = null): ApiResult<Unit> {
        return when (val result = safeApiCall { api.trials(subjectType, subjectKey, 30) }) {
            is ApiResult.Success -> {
                dao.upsertTrials(result.data.data.map { it.toEntity() })
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun syncPending(): ApiResult<TrialBatchResult> {
        val pending = dao.pendingTrials()
        if (pending.isEmpty()) return ApiResult.Success(TrialBatchResult())

        val body = TrialBatchRequest(pending.map { trial ->
            TrialBatchItem(
                clientUuid = trial.clientUuid,
                subjectType = trial.subjectType,
                subjectKey = trial.subjectKey,
                startedAt = Instant.ofEpochMilli(trial.startedAt).toString(),
                endedAt = Instant.ofEpochMilli(trial.endedAt).toString(),
                status = trial.status,
            )
        })

        return when (val result = safeApiCall { api.postTrialBatch(body) }) {
            is ApiResult.Success -> {
                val data = result.data.data
                val done = data.saved + data.duplicates
                if (done.isNotEmpty()) dao.markSynced(done)
                data.rejected.forEach { dao.deleteTrial(it.clientUuid) }
                ApiResult.Success(data)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    fun enqueueSync() {
        val request = OneTimeWorkRequestBuilder<TrialSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("trial-sync", ExistingWorkPolicy.KEEP, request)
    }
}
