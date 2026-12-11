package id.campusmart.app.alarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.campusmart.app.CampuSmartApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TrialActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FINISH) return
        val app = context.applicationContext as? CampuSmartApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                app.container.trialRepository.finish()
            }
            runCatching {
                context.getSystemService(NotificationManager::class.java)
                    ?.cancel(TrialNotification.NOTIFICATION_ID)
            }
            pending.finish()
        }
    }

    companion object {
        const val ACTION_FINISH = "id.campusmart.app.action.FINISH_TRIAL"
    }
}
