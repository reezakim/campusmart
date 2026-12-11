package id.campusmart.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.network.ApiResult

class TrialSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as CampuSmartApp
        return when (app.container.trialRepository.syncPending()) {
            is ApiResult.Success -> Result.success()
            is ApiResult.HttpError -> Result.failure()
            is ApiResult.NetworkError -> Result.retry()
        }
    }
}
