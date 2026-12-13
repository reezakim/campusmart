package id.campusmart.app

import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.campusmart.app.core.ClockFormatter
import id.campusmart.app.core.LocalUse24HourFormat
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.navigation.CsNavHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext as CampuSmartApp
        val store = app.container.sessionStore
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { app.container.alarmScheduler.rescheduleAll() }
        }

        val start = when {
            store.tokenCache.isNullOrBlank() -> "login"
            store.onboardingStepCache != "done" -> "onboarding/${store.onboardingStepCache}"
            else -> "home"
        }

        setContent {
            val timeFormatMode by store.timeFormat.collectAsStateWithLifecycle(initialValue = store.timeFormatCache)
            val use24Hour = ClockFormatter.resolveUse24Hour(timeFormatMode, DateFormat.is24HourFormat(this))
            CompositionLocalProvider(LocalUse24HourFormat provides use24Hour) {
                CsTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                        CsNavHost(startDestination = start)
                    }
                }
            }
        }
    }
}
