package id.campusmart.app

import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.navigation.CsNavHost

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
            CsTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    CsNavHost(startDestination = start)
                }
            }
        }
    }
}
