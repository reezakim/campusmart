package id.campusmart.app.alarm

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.campusmart.app.R
import id.campusmart.app.TrialTimerActivity

object TrialNotification {
    const val NOTIFICATION_ID = 3001

    @SuppressLint("MissingPermission")
    fun show(context: Context, label: String, startedAt: Long) {
        if (!AlarmPermissions.hasNotifications(context)) return

        val finish = PendingIntent.getBroadcast(
            context,
            3001,
            Intent(context, TrialActionReceiver::class.java).setAction(TrialActionReceiver.ACTION_FINISH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(
            context,
            3002,
            Intent(context, TrialTimerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, AlarmNotifications.CHANNEL_TRIAL)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("Uji $label berjalan")
            .setContentText("Ketuk Selesai saat aktivitasmu selesai.")
            .setWhen(startedAt)
            .setUsesChronometer(true)
            .setChronometerCountDown(false)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, "Selesai", finish)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
