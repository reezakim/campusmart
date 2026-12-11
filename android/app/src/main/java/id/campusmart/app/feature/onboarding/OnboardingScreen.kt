package id.campusmart.app.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.asClock
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsAccuracyChip
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.core.designsystem.components.CsSkyPlan
import id.campusmart.app.core.designsystem.components.CsStepProgress
import id.campusmart.app.core.designsystem.components.CsTrialDots
import id.campusmart.app.core.designsystem.components.CsMinuteStepper
import id.campusmart.app.core.designsystem.components.CsModeToggle
import id.campusmart.app.core.designsystem.components.CsInsightCard
import id.campusmart.app.data.ClassInput
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.feature.routine.ActivityCard
import id.campusmart.app.feature.routine.AddActivitySheet
import id.campusmart.app.feature.routine.AddCommuteSheet
import id.campusmart.app.feature.routine.CommuteCardRow
import id.campusmart.app.feature.routine.RoutineUiState
import id.campusmart.app.feature.routine.transportLabel
import id.campusmart.app.feature.schedule.ClassEditSheet

private val timezones = listOf(
    "Asia/Jakarta" to "WIB",
    "Asia/Makassar" to "WITA",
    "Asia/Jayapura" to "WIT",
)

@Composable
fun OnboardingRoute(
    step: String,
    onFinished: () -> Unit,
    onStepChanged: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val c = app.container
    val vm: OnboardingViewModel = viewModel {
        OnboardingViewModel(
            profileRepository = c.profileRepository,
            scheduleRepository = c.scheduleRepository,
            routineRepository = c.routineRepository,
            commuteRepository = c.commuteRepository,
            settingsRepository = c.settingsRepository,
            sessionStore = c.sessionStore,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(step) { vm.bindStep(step) }
    LaunchedEffect(state.step) {
        if (state.step != step) onStepChanged(state.step)
    }

    OnboardingScreen(
        state = state,
        onUpdate = vm::updateField,
        onSaveProfile = { vm.saveProfile {} },
        onSaveAddress = { vm.saveAddress {} },
        onSaveClass = { input, close -> vm.saveClass(input, close) },
        onDeleteClass = vm::deleteClass,
        onSetActivityMode = vm::setActivityMode,
        onSetActivityMinutes = vm::setActivityMinutes,
        onAddActivity = { label, _, minutes -> vm.addActivity(label, minutes) },
        onAddCommute = vm::addCommute,
        onSetPrimary = vm::setPrimaryCommute,
        onUpdateCommute = vm::updateCommute,
        onNext = {
            when (state.step) {
                "profile" -> vm.saveProfile {}
                "address" -> vm.saveAddress {}
                "schedule" -> vm.advanceFromSchedule {}
                "routine" -> vm.advanceFromRoutine {}
                "commute" -> vm.advanceFromCommute {}
            }
        },
        onBack = {
            val index = onboardingOrder.indexOf(state.step)
            if (index > 0) vm.goBack(onboardingOrder[index - 1])
        },
        onFinish = { vm.finish { onFinished() } },
        onMessageShown = vm::messageShown,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onUpdate: ((OnboardingUiState) -> OnboardingUiState) -> Unit,
    onSaveProfile: () -> Unit,
    onSaveAddress: () -> Unit,
    onSaveClass: (ClassInput, () -> Unit) -> Unit,
    onDeleteClass: (Long) -> Unit,
    onSetActivityMode: (id.campusmart.app.domain.model.RoutineActivity, Boolean) -> Unit,
    onSetActivityMinutes: (id.campusmart.app.domain.model.RoutineActivity, Int) -> Unit,
    onAddActivity: (String, String, Int) -> Unit,
    onAddCommute: (String, Int) -> Unit,
    onSetPrimary: (id.campusmart.app.domain.model.CommuteOption) -> Unit,
    onUpdateCommute: (id.campusmart.app.domain.model.CommuteOption, String?, Int?) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    Scaffold(
        containerColor = CsColors.Kertas,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (state.step != "summary") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CsColors.Kertas)
                        .navigationBarsPadding()
                        .padding(horizontal = CsSpacing.screen, vertical = CsSpacing.m),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.stepIndex > 0) {
                        CsSecondaryButton("Kembali", onBack, modifier = Modifier.weight(1f))
                    }
                    CsPrimaryButton(
                        if (state.step == "profile") "Simpan dan lanjut" else "Lanjut",
                        onNext,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CsSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(CsSpacing.l),
        ) {
            Spacer(Modifier.height(CsSpacing.s))
            CsStepProgress(total = 6, current = state.stepIndex)
            Text(
                titleFor(state.step),
                style = CsType.title,
                color = CsColors.Tinta,
                modifier = Modifier.padding(top = CsSpacing.s),
            )
            Text(subtitleFor(state.step), style = CsType.body, color = CsColors.Tinta2)

            when (state.step) {
                "profile" -> ProfileStep(state, onUpdate)
                "address" -> AddressStep(state, onUpdate)
                "schedule" -> ScheduleStep(state, onSaveClass, onDeleteClass)
                "routine" -> RoutineStep(state, onSetActivityMode, onSetActivityMinutes, onAddActivity)
                "commute" -> CommuteStep(state, onAddCommute, onSetPrimary, onUpdateCommute)
                "summary" -> SummaryStep(state, onFinish)
            }
            Spacer(Modifier.height(CsSpacing.xxl))
        }
    }
}

private fun titleFor(step: String): String = when (step) {
    "profile" -> "Kenalan dulu"
    "address" -> "Kamu berangkat dari mana?"
    "schedule" -> "Jadwal kuliahmu"
    "routine" -> "Berapa lama persiapan pagimu?"
    "commute" -> "Bagaimana kamu ke kampus?"
    else -> "Rencana pagimu"
}

private fun subtitleFor(step: String): String = when (step) {
    "profile" -> "Data ini dipakai untuk menyapa dan menghitung zona waktumu."
    "address" -> "Isi alamat rumah dan kampus supaya perjalanan bisa dihitung."
    "schedule" -> "Tambahkan kelas. Alarm dihitung dari kelas pertama setiap hari."
    "routine" -> "Isi manual atau ukur lewat mode Uji. Bisa diubah kapan saja."
    "commute" -> "Pilih moda utama dan perkiraan lama perjalanan."
    else -> "Ini perkiraan kelas paling pagi. Aktifkan alarm supaya tidak telat."
}

@Composable
private fun ProfileStep(state: OnboardingUiState, onUpdate: ((OnboardingUiState) -> OnboardingUiState) -> Unit) {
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
    OutlinedTextField(
        value = state.faculty,
        onValueChange = { value -> onUpdate { it.copy(faculty = value.take(120)) } },
        label = { Text("Fakultas (opsional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.major,
        onValueChange = { value -> onUpdate { it.copy(major = value.take(120)) } },
        label = { Text("Program studi (opsional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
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
    Text("Zona waktu", style = CsType.bodyStrong, color = CsColors.Tinta)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        timezones.forEach { (zone, short) ->
            FilterChip(
                selected = state.timezone == zone,
                onClick = { onUpdate { it.copy(timezone = zone) } },
                label = { Text("$short · $zone", style = CsType.caption) },
            )
        }
    }
}

@Composable
private fun AddressStep(state: OnboardingUiState, onUpdate: ((OnboardingUiState) -> OnboardingUiState) -> Unit) {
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
}

@Composable
private fun ScheduleStep(
    state: OnboardingUiState,
    onSaveClass: (ClassInput, () -> Unit) -> Unit,
    onDeleteClass: (Long) -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ClassSession?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.classes.sortedWith(compareBy({ it.day.value }, { it.start })).forEach { session ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CsShape.card)
                    .background(Color.White)
                    .border(1.dp, CsColors.Garis, CsShape.card)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(session.courseName, style = CsType.bodyStrong, color = CsColors.Tinta)
                    Text(
                        "${id.campusmart.app.core.dayName(session.day)} ${session.start.asClock()}–${session.end.asClock()}",
                        style = CsType.caption,
                        color = CsColors.Tinta2,
                    )
                }
                TextButton(onClick = { deleteTarget = session }) {
                    Text("Hapus", style = CsType.caption, color = CsColors.Telat)
                }
            }
        }
        TextButton(onClick = { showSheet = true }) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = CsColors.Subuh)
            Spacer(Modifier.width(6.dp))
            Text("Tambah kelas", style = CsType.bodyStrong, color = CsColors.Subuh)
        }
    }

    if (showSheet) {
        ClassEditSheet(
            initial = null,
            defaultDay = java.time.LocalDate.now().dayOfWeek,
            fieldErrors = state.fieldErrors,
            onDismiss = { showSheet = false },
            onSave = { input -> onSaveClass(input) { showSheet = false } },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus kelas?", style = CsType.title) },
            text = { Text("${target.courseName} akan dihapus dari jadwal.", style = CsType.body) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteClass(target.id)
                    deleteTarget = null
                }) { Text("Hapus", color = CsColors.Telat) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun RoutineStep(
    state: OnboardingUiState,
    onSetActivityMode: (id.campusmart.app.domain.model.RoutineActivity, Boolean) -> Unit,
    onSetActivityMinutes: (id.campusmart.app.domain.model.RoutineActivity, Int) -> Unit,
    onAddActivity: (String, String, Int) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.activities.forEach { row ->
            ActivityCard(
                row = row,
                onSetMode = { onSetActivityMode(row.activity, it) },
                onSetMinutes = { onSetActivityMinutes(row.activity, it) },
                onToggleEnabled = {},
                onHistory = {},
            )
        }
        if (state.activities.size < 6) {
            TextButton(onClick = { showAdd = true }) {
                Text("Tambah aktivitas", style = CsType.bodyStrong, color = CsColors.Subuh)
            }
        }
    }
    if (showAdd) {
        AddActivitySheet(
            onDismiss = { showAdd = false },
            onSave = { label, minutes ->
                onAddActivity(label, "custom", minutes)
                showAdd = false
            },
        )
    }
}

@Composable
private fun CommuteStep(
    state: OnboardingUiState,
    onAddCommute: (String, Int) -> Unit,
    onSetPrimary: (id.campusmart.app.domain.model.CommuteOption) -> Unit,
    onUpdateCommute: (id.campusmart.app.domain.model.CommuteOption, String?, Int?) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.commutes.forEach { row ->
            CommuteCardRow(
                row = row,
                onSetPrimary = { onSetPrimary(row.option) },
                onSetMode = { trial -> onUpdateCommute(row.option, if (trial) "trial" else "manual", null) },
                onSetMinutes = { onUpdateCommute(row.option, null, it) },
                onHistory = {},
                onDelete = {},
            )
        }
        TextButton(onClick = { showAdd = true }) {
            Text("Tambah moda perjalanan", style = CsType.bodyStrong, color = CsColors.Subuh)
        }
    }
    if (showAdd) {
        AddCommuteSheet(
            existing = state.commutes.map { it.option.transport }.toSet(),
            onDismiss = { showAdd = false },
            onSave = { transport, minutes ->
                onAddCommute(transport, minutes)
                showAdd = false
            },
        )
    }
}

@Composable
private fun SummaryStep(state: OnboardingUiState, onFinish: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CsSpacing.l)) {
        val plan = state.plan
        if (plan == null) {
            Text(
                "Belum ada kelas dalam sepekan ke depan. Tambah kelas supaya alarm bisa dihitung.",
                style = CsType.body,
                color = CsColors.Tinta2,
            )
        } else {
            CsSkyPlan(plan = plan)
        }

        state.insights.take(3).forEach { insight ->
            CsInsightCard(insight.text)
        }

        CsPrimaryButton("Aktifkan alarm", onFinish)
        Text(
            "Izin notifikasi dan alarm akan diminta setelah ini.",
            style = CsType.caption,
            color = CsColors.Tinta2,
        )
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun OnboardingProfilePreview() {
    CsTheme {
        OnboardingScreen(
            state = OnboardingUiState(step = "profile", nickname = "Dina", university = "UIN Bandung"),
            onUpdate = {},
            onSaveProfile = {},
            onSaveAddress = {},
            onSaveClass = { _, _ -> },
            onDeleteClass = {},
            onSetActivityMode = { _, _ -> },
            onSetActivityMinutes = { _, _ -> },
            onAddActivity = { _, _, _ -> },
            onAddCommute = { _, _ -> },
            onSetPrimary = {},
            onUpdateCommute = { _, _, _ -> },
            onNext = {},
            onBack = {},
            onFinish = {},
            onMessageShown = {},
        )
    }
}
