package id.campusmart.app.feature.auth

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType

@Composable
fun LoginRoute(onLoggedIn: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val vm: LoginViewModel = viewModel { LoginViewModel(app.container.authRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state) {
        (state as? LoginState.Success)?.let { onLoggedIn(it.onboardingStep) }
    }

    LoginScreen(
        state = state,
        onGoogleClick = { vm.signIn(context) },
        onErrorShown = vm::clearError,
    )
}

@Composable
fun LoginScreen(
    state: LoginState,
    onGoogleClick: () -> Unit,
    onErrorShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CsColors.Malam, CsColors.Subuh, CsColors.Pagi, CsColors.Terang),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Bangun tanpa panik.",
                style = CsType.title.copy(fontSize = 38.sp, lineHeight = 44.sp),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "CampuSmart menghitung jam bangun dan berangkatmu dari jadwal, rutinitas, dan perjalanan.",
                style = CsType.body,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))

            if (state is LoginState.Error) {
                Text(
                    state.message,
                    style = CsType.body,
                    color = CsColors.TelatBg,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            Button(
                onClick = onGoogleClick,
                enabled = state !is LoginState.Loading,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = CsColors.Tinta),
            ) {
                if (state is LoginState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.height(22.dp), strokeWidth = 2.dp, color = CsColors.Subuh)
                } else {
                    Text("Masuk dengan Google", style = CsType.bodyStrong)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Dengan masuk, kamu setuju data dipakai untuk menghitung rencana pagi. Baca kebijakan privasi di halaman web CampuSmart.",
                style = CsType.caption,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginPreview() {
    CsTheme { LoginScreen(LoginState.Idle, {}, {}) }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginErrorPreview() {
    CsTheme { LoginScreen(LoginState.Error("Belum ada akun Google di HP ini."), {}, {}) }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginLoadingPreview() {
    CsTheme { LoginScreen(LoginState.Loading, {}, {}) }
}
