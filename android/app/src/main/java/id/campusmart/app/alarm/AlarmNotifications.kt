package id.campusmart.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

object AlarmNotifications {
    const val CHANNEL_ALARM = "alarm"
    const val CHANNEL_REMINDER = "reminder"
    const val CHANNEL_TRIAL = "trial"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Alarm bangun & berangkat",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alarm yang tetap bunyi walau aplikasi ditutup."
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 600)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDER,
            "Pengingat berangkat",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Pengingat 10 menit sebelum berangkat."
        }

        val trialChannel = NotificationChannel(
            CHANNEL_TRIAL,
            "Uji berjalan",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Stopwatch mode Uji yang sedang berjalan."
            setSound(null, null)
        }

        manager.createNotificationChannels(listOf(alarmChannel, reminderChannel, trialChannel))
    }
}
