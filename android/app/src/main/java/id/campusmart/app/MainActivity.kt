package id.campusmart.app

import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.campusmart.app.core.ClockFormatter
import id.campusmart.app.core.LocalUse24HourFormat
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.navigation.CsNavHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext as CampuSmartApp
        val store = app.container.sessionStore

        setContent {
            val isReady by store.ready.collectAsStateWithLifecycle()
            var startDestination by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(store) {
                store.ensureLoaded()
                startDestination = store.resolveStartDestination()
                launch(Dispatchers.IO) {
                    runCatching { app.container.alarmScheduler.rescheduleAll() }
                }
            }

            val timeFormatMode by store.timeFormat.collectAsStateWithLifecycle(initialValue = store.timeFormatCache)
            val use24Hour = ClockFormatter.resolveUse24Hour(timeFormatMode, DateFormat.is24HourFormat(this))

            CompositionLocalProvider(LocalUse24HourFormat provides use24Hour) {
                CsTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                        val resolvedStart = startDestination
                        if (!isReady || resolvedStart == null) {
                            Box(
                                modifier = Modifier.fillMaxSize().background(CsColors.Malam),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = CsColors.Pagi)
                            }
                        } else {
                            CsNavHost(startDestination = resolvedStart)
                        }
                    }
                }
            }
        }
    }
}
