package id.campusmart.app.alarm

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.MainActivity
import id.campusmart.app.R
import id.campusmart.app.domain.AlarmType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = runCatching { AlarmType.valueOf(intent.getStringExtra("type").orEmpty()) }
            .getOrDefault(AlarmType.WAKE)
        val planDate = intent.getStringExtra("planDate")?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: LocalDate.now()

        if (type == AlarmType.DEPART_REMINDER) {
            showReminder(context, planDate)
        } else {
            showAlarm(context, type, planDate)
        }

        val pending = goAsync()
        val app = context.applicationContext as? CampuSmartApp
        if (app != null) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { app.container.alarmScheduler.rescheduleAll() }
                pending.finish()
            }
        } else {
            pending.finish()
        }
    }

    @SuppressLint("MissingPermission")
    private fun showAlarm(context: Context, type: AlarmType, planDate: LocalDate) {
        val fullIntent = Intent(context, AlarmActivity::class.java)
            .putExtra("type", type.name)
            .putExtra("planDate", planDate.toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val full = PendingIntent.getActivity(
            context,
            type.requestCode,
            fullIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (type == AlarmType.WAKE) "Waktunya bangun" else "Waktunya berangkat"
        val notification = NotificationCompat.Builder(context, AlarmNotifications.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(dateText(planDate))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()

        if (AlarmPermissions.hasNotifications(context)) {
            NotificationManagerCompat.from(context).notify(type.requestCode, notification)
        }
        runCatching { context.startActivity(fullIntent) }
    }

    @SuppressLint("MissingPermission")
    private fun showReminder(context: Context, planDate: LocalDate) {
        val open = PendingIntent.getActivity(
            context,
            AlarmType.DEPART_REMINDER.requestCode,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, AlarmNotifications.CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("Sepuluh menit lagi berangkat")
            .setContentText(dateText(planDate))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (AlarmPermissions.hasNotifications(context)) {
            NotificationManagerCompat.from(context).notify(AlarmType.DEPART_REMINDER.requestCode, notification)
        }
    }

    private fun dateText(planDate: LocalDate): String =
        planDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("id-ID")))
}
