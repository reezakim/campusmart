package id.campusmart.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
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
        onEmailLogin = vm::signInWithEmail,
        onEmailRegister = vm::registerWithEmail,
        onGoogleClick = { vm.signIn(context) },
        onErrorShown = vm::clearError,
    )
}

@Composable
fun LoginScreen(
    state: LoginState,
    onEmailLogin: (String, String) -> Unit = { _, _ -> },
    onEmailRegister: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onGoogleClick: () -> Unit,
    onErrorShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var registerMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val loading = state is LoginState.Loading

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CsColors.Malam, CsColors.Subuh, CsColors.Pagi, CsColors.Terang),
                ),
            )
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "Bangun tanpa panik.",
                style = CsType.title.copy(fontSize = 34.sp, lineHeight = 40.sp),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "CampuSmart menghitung jam bangun dan berangkatmu dari jadwal, rutinitas, dan perjalanan.",
                style = CsType.body,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))

            Surface(
                color = Color.White,
                shape = CsShape.card,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Segmented tab: Masuk | Daftar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CsShape.segmented)
                            .background(CsColors.Kertas)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(false to "Masuk", true to "Daftar").forEach { (isReg, label) ->
                            val selected = registerMode == isReg
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CsShape.chip)
                                    .background(if (selected) CsColors.Subuh else Color.Transparent)
                                    .clickable(enabled = !loading) {
                                        registerMode = isReg
                                        onErrorShown()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label,
                                    style = CsType.bodyStrong,
                                    color = if (selected) Color.White else CsColors.Tinta2,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }

                    if (state is LoginState.Error) {
                        Surface(color = CsColors.TelatBg, shape = CsShape.chip, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                state.message,
                                style = CsType.caption,
                                color = CsColors.Telat,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }

                    if (registerMode) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(80); onErrorShown() },
                            label = { Text("Nama lengkap") },
                            singleLine = true,
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.take(191); onErrorShown() },
                        label = { Text("Email") },
                        singleLine = true,
                        enabled = !loading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(72); onErrorShown() },
                        label = { Text(if (registerMode) "Kata sandi (min. 8 karakter)" else "Kata sandi") },
                        singleLine = true,
                        enabled = !loading,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (registerMode) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it.take(72); onErrorShown() },
                            label = { Text("Ulangi kata sandi") },
                            singleLine = true,
                            enabled = !loading,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Button(
                        onClick = {
                            if (registerMode) {
                                onEmailRegister(name, email, password, confirmPassword)
                            } else {
                                onEmailLogin(email, password)
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CsColors.Subuh, contentColor = Color.White),
                    ) {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text(if (registerMode) "Daftar & mulai" else "Masuk", style = CsType.bodyStrong)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HorizontalDivider(Modifier.weight(1f), color = CsColors.Garis)
                        Text("atau", style = CsType.caption, color = CsColors.Tinta2)
                        HorizontalDivider(Modifier.weight(1f), color = CsColors.Garis)
                    }

                    OutlinedButton(
                        onClick = onGoogleClick,
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Masuk dengan Google", style = CsType.bodyStrong, color = CsColors.Tinta)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "Dengan masuk, kamu setuju data dipakai untuk menghitung rencana pagi. Baca kebijakan privasi di halaman web CampuSmart.",
                style = CsType.caption,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginPreview() {
    CsTheme { LoginScreen(state = LoginState.Idle, onGoogleClick = {}, onErrorShown = {}) }
}
