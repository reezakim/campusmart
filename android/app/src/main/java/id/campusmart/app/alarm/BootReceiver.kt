package id.campusmart.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.campusmart.app.CampuSmartApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? CampuSmartApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { app.container.alarmScheduler.rescheduleAll() }
            pending.finish()
        }
    }
}
