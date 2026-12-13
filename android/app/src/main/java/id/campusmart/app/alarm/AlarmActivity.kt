package id.campusmart.app.alarm

import android.app.AlertDialog
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.ClockFormatter
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.domain.AlarmType
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class AlarmActivity : ComponentActivity() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var type: AlarmType = AlarmType.WAKE
    private var planDate: LocalDate = LocalDate.now()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        type = runCatching { AlarmType.valueOf(intent.getStringExtra("type").orEmpty()) }
            .getOrDefault(AlarmType.WAKE)
        planDate = intent.getStringExtra("planDate")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now()

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        startSoundAndVibration()

        setContent {
            CsTheme {
                AlarmScreen(
                    type = type,
                    planDate = planDate,
                    onStop = { stopEverything() },
                    onSnooze = { snooze() },
                )
            }
        }
    }

    override fun onDestroy() {
        releaseSound()
        super.onDestroy()
    }

    private fun startSoundAndVibration() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                prepare()
                start()
            }
        }

        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            this.vibrator = vibrator
            val pattern = longArrayOf(0, 800, 600)
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    private fun releaseSound() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopEverything() {
        releaseSound()
        getSystemService(NotificationManager::class.java)?.cancel(type.requestCode)
        finish()
    }

    private fun snooze() {
        releaseSound()
        val trigger = System.currentTimeMillis() + 5 * 60_000
        val alarmManager = getSystemService(android.app.AlarmManager::class.java)
        val pi = android.app.PendingIntent.getBroadcast(
            this,
            2000 + type.requestCode,
            android.content.Intent(this, AlarmReceiver::class.java)
                .putExtra("type", type.name)
                .putExtra("planDate", planDate.toString()),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            alarmManager?.setAlarmClock(
                android.app.AlarmManager.AlarmClockInfo(trigger, null),
                pi,
            )
        }
        getSystemService(NotificationManager::class.java)?.cancel(type.requestCode)
        finish()
    }

    @Composable
    private fun AlarmScreen(type: AlarmType, planDate: LocalDate, onStop: () -> Unit, onSnooze: () -> Unit) {
        LaunchedEffect(Unit) {
            delay(5 * 60_000)
            runCatching { player?.stop() }
            runCatching { vibrator?.cancel() }
        }

        val store = (applicationContext as? CampuSmartApp)?.container?.sessionStore
        val use24Hour = ClockFormatter.resolveUse24Hour(
            store?.timeFormatCache ?: id.campusmart.app.core.TimeFormatMode.SYSTEM,
            DateFormat.is24HourFormat(this),
        )
        val time = ClockFormatter.format(LocalTime.now(), use24Hour)
        val date = planDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("id-ID")))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(CsColors.Malam, CsColors.Malam2, CsColors.Subuh))),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(date, style = CsType.caption, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.height(12.dp))
                Text(
                    time,
                    style = CsType.timeHero.copy(fontSize = 96.sp),
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (type == AlarmType.WAKE) "Waktunya bangun" else "Waktunya berangkat",
                    style = CsType.title,
                    color = CsColors.Terang,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                CsPrimaryButton("Matikan", onStop, dark = true)
                Spacer(Modifier.height(12.dp))
                CsSecondaryButton("Tunda 5 menit", onSnooze, dark = true)
            }
        }
    }
}
