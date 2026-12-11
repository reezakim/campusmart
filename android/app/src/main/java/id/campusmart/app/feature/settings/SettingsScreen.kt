package id.campusmart.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.campusmart.app.BuildConfig
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsBanner
import id.campusmart.app.core.designsystem.components.CsMinuteStepper
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.domain.model.Settings

private val timezones = listOf(
    "Asia/Jakarta" to "WIB",
    "Asia/Makassar" to "WITA",
    "Asia/Jayapura" to "WIT",
)

@Composable
fun SettingsRoute(onLoggedOut: () -> Unit, onAlarmHelp: () -> Unit) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val c = app.container
    val vm: SettingsViewModel = viewModel {
        SettingsViewModel(c.profileRepository, c.settingsRepository, c.authRepository)
    }
    val state by vm.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onUpdate = vm::update,
        onSaveProfile = vm::saveProfile,
        onSaveAddress = vm::saveAddress,
        onUpdateSettings = vm::updateSettings,
        onAlarmHelp = onAlarmHelp,
        onLogout = { vm.logout(onLoggedOut) },
        onDeleteAccount = { vm.deleteAccount(onLoggedOut) },
        onMessageShown = vm::messageShown,
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onUpdate: ((SettingsUiState) -> SettingsUiState) -> Unit,
    onSaveProfile: () -> Unit,
    onSaveAddress: () -> Unit,
    onUpdateSettings: (Int?, Int?, Int?, Boolean?, Boolean?, Boolean?) -> Unit,
    onAlarmHelp: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var showDelete by remember { mutableStateOf(false) }
    var confirmText by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    Scaffold(
        containerColor = CsColors.Kertas,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = CsSpacing.screen,
                end = CsSpacing.screen,
                top = CsSpacing.l,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(CsSpacing.m),
        ) {
            item { Text("Saya", style = CsType.title, color = CsColors.Tinta) }

            item {
                CsBanner(
                    "Alarm sering tidak bunyi di HP dengan penghemat baterai ketat. Cek panduan sesuai merek HP-mu.",
                    type = id.campusmart.app.core.designsystem.components.BannerType.INFO,
                    actionLabel = "Buka panduan",
                    onAction = onAlarmHelp,
                )
            }

            item { SectionTitle("Profil") }
            item {
                CardColumn {
                    OutlinedTextField(
                        value = state.name,
                        onValueChange = {},
                        enabled = false,
                        label = { Text("Nama dari Google") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.email,
                        onValueChange = {},
                        enabled = false,
                        label = { Text("Email") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.nickname,
                        onValueChange = { value -> onUpdate { it.copy(nickname = value.take(40)) } },
                        label = { Text("Nama panggilan") },
                        singleLine = true,
                        isError = state.fieldErrors["nickname"] != null,
                        supportingText = state.fieldErrors["nickname"]?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.university,
                        onValueChange = { value -> onUpdate { it.copy(university = value.take(120)) } },
                        label = { Text("Universitas") },
                        singleLine = true,
                        isError = state.fieldErrors["university"] != null,
                        supportingText = state.fieldErrors["university"]?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.faculty,
                            onValueChange = { value -> onUpdate { it.copy(faculty = value.take(120)) } },
                            label = { Text("Fakultas") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.major,
                            onValueChange = { value -> onUpdate { it.copy(major = value.take(120)) } },
                            label = { Text("Prodi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = state.semester,
                        onValueChange = { value -> onUpdate { it.copy(semester = value.filter(Char::isDigit).take(2)) } },
                        label = { Text("Semester") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = state.fieldErrors["semester"] != null,
                        supportingText = state.fieldErrors["semester"]?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Zona waktu", style = CsType.caption, color = CsColors.Tinta2)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        timezones.forEach { (zone, short) ->
                            FilterChip(
                                selected = state.timezone == zone,
                                onClick = { onUpdate { it.copy(timezone = zone) } },
                                label = { Text("$short · $zone", style = CsType.caption) },
                            )
                        }
                    }
                    CsPrimaryButton("Simpan profil", onSaveProfile)
                }
            }

            item { SectionTitle("Alamat") }
            item {
                CardColumn {
                    OutlinedTextField(
                        value = state.homeLabel,
                        onValueChange = { value -> onUpdate { it.copy(homeLabel = value.take(30)) } },
                        label = { Text("Label rumah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.homeAddress,
                        onValueChange = { value -> onUpdate { it.copy(homeAddress = value.take(255)) } },
                        label = { Text("Alamat rumah") },
                        minLines = 2,
                        isError = state.fieldErrors["home_address"] != null,
                        supportingText = state.fieldErrors["home_address"]?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.campusLabel,
                        onValueChange = { value -> onUpdate { it.copy(campusLabel = value.take(30)) } },
                        label = { Text("Label kampus") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.campusAddress,
                        onValueChange = { value -> onUpdate { it.copy(campusAddress = value.take(255)) } },
                        label = { Text("Alamat kampus") },
                        minLines = 2,
                        isError = state.fieldErrors["campus_address"] != null,
                        supportingText = state.fieldErrors["campus_address"]?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.campusBuilding,
                        onValueChange = { value -> onUpdate { it.copy(campusBuilding = value.take(60)) } },
                        label = { Text("Gedung utama (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CsPrimaryButton("Simpan alamat", onSaveAddress)
                }
            }

            item { SectionTitle("Buffer pagi") }
            item {
                CardColumn {
                    BufferRow("Datang lebih awal", state.settings.arriveEarly) { value ->
                        onUpdateSettings(value, null, null, null, null, null)
                    }
                    BufferRow("Cadangan macet", state.settings.trafficBuffer) { value ->
                        onUpdateSettings(null, value, null, null, null, null)
                    }
                    BufferRow("Jeda bangun", state.settings.wakeGrace) { value ->
                        onUpdateSettings(null, null, value, null, null, null)
                    }
                }
            }

            item { SectionTitle("Alarm") }
            item {
                CardColumn {
                    ToggleRow("Alarm bangun", state.settings.wakeAlarmEnabled) { value ->
                        onUpdateSettings(null, null, null, value, null, null)
                    }
                    HorizontalDivider(color = CsColors.Garis)
                    ToggleRow("Alarm berangkat", state.settings.departAlarmEnabled) { value ->
                        onUpdateSettings(null, null, null, null, value, null)
                    }
                    HorizontalDivider(color = CsColors.Garis)
                    ToggleRow("Pengingat 10 menit sebelum berangkat", state.settings.departReminderEnabled) { value ->
                        onUpdateSettings(null, null, null, null, null, value)
                    }
                }
            }

            if (BuildConfig.DEBUG) {
                item {
                    val context = LocalContext.current
                    TextButton(onClick = {
                        val app = context.applicationContext as CampuSmartApp
                        app.container.alarmScheduler.scheduleDebugAlarmInOneMinute()
                    }) {
                        Text("Uji alarm 1 menit (debug)", style = CsType.bodyStrong, color = CsColors.Uji)
                    }
                }
            }

            item {
                TextButton(onClick = onAlarmHelp) {
                    Text("Alarm tidak bunyi?", style = CsType.bodyStrong, color = CsColors.Subuh)
                }
            }

            item {
                CsSecondaryButton("Keluar", onLogout)
            }

            item {
                TextButton(onClick = { showDelete = true }) {
                    Text("Hapus akun", style = CsType.bodyStrong, color = CsColors.Telat)
                }
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Hapus akun?", style = CsType.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Ketik HAPUS untuk menghapus akun dan seluruh datamu. Tindakan ini tidak bisa dibatalkan.",
                        style = CsType.body,
                    )
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it.uppercase().take(5) },
                        label = { Text("Ketik HAPUS") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (confirmText == "HAPUS") {
                            showDelete = false
                            onDeleteAccount()
                        }
                    },
                    enabled = confirmText == "HAPUS",
                ) { Text("Hapus akun", color = CsColors.Telat) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Batal") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = CsType.heading, color = CsColors.Tinta)
}

@Composable
private fun CardColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(Color.White)
            .border(1.dp, CsColors.Garis, CsShape.card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

@Composable
private fun BufferRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = CsType.body, color = CsColors.Tinta, modifier = Modifier.weight(1f))
        CsMinuteStepper(value = value, onValueChange = onChange, range = 0..60)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = CsType.body, color = CsColors.Tinta, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun SettingsPreview() {
    CsTheme {
        SettingsScreen(
            state = SettingsUiState(
                isLoading = false,
                name = "Dina Pratiwi",
                email = "dina@gmail.com",
                nickname = "Dina",
                university = "UIN Bandung",
                semester = "3",
                settings = Settings(10, 0, 5),
            ),
            onUpdate = {},
            onSaveProfile = {},
            onSaveAddress = {},
            onUpdateSettings = { _, _, _, _, _, _ -> },
            onAlarmHelp = {},
            onLogout = {},
            onDeleteAccount = {},
            onMessageShown = {},
        )
    }
}
