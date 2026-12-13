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
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import id.campusmart.app.core.asUserClock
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
import id.campusmart.app.core.location.GeocodingProvider
import id.campusmart.app.core.network.dto.UniversityCampusDto
import id.campusmart.app.core.network.dto.UniversityDto
import id.campusmart.app.data.ClassInput
import id.campusmart.app.data.UniversityRepository
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.feature.location.MapLocationPickerDialog
import id.campusmart.app.feature.location.PickedLocation
import id.campusmart.app.feature.routine.ActivityCard
import id.campusmart.app.feature.routine.AddActivitySheet
import id.campusmart.app.feature.routine.AddCommuteSheet
import id.campusmart.app.feature.routine.CommuteCardRow
import id.campusmart.app.feature.routine.RoutineUiState
import id.campusmart.app.feature.routine.transportLabel
import id.campusmart.app.feature.schedule.ClassEditSheet
import id.campusmart.app.feature.university.UniversityPickerField
import java.util.Locale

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
            initialStep = step,
            profileRepository = c.profileRepository,
            universityRepository = c.universityRepository,
            scheduleRepository = c.scheduleRepository,
            routineRepository = c.routineRepository,
            commuteRepository = c.commuteRepository,
            settingsRepository = c.settingsRepository,
            sessionStore = c.sessionStore,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    OnboardingScreen(
        state = state,
        universityRepository = c.universityRepository,
        geocodingProvider = c.geocodingProvider,
        onUpdate = vm::updateField,
        onSelectUniversity = vm::selectUniversity,
        onSelectVerifiedCampus = vm::selectVerifiedCampus,
        onSaveProfile = { vm.saveProfile(onStepChanged) },
        onSaveAddress = { vm.saveAddress(onStepChanged) },
        onSaveClass = { input, close -> vm.saveClass(input, close) },
        onDeleteClass = { id, onDeleted -> vm.deleteClass(id, onDeleted) },
        onClearDeleteClassError = vm::clearDeleteClassError,
        onSetActivityMode = vm::setActivityMode,
        onSetActivityMinutes = vm::setActivityMinutes,
        onAddActivity = { label, _, minutes -> vm.addActivity(label, minutes) },
        onAddCommute = vm::addCommute,
        onSetPrimary = vm::setPrimaryCommute,
        onUpdateCommute = vm::updateCommute,
        onNext = {
            when (state.step) {
                "profile" -> vm.saveProfile(onStepChanged)
                "address" -> vm.saveAddress(onStepChanged)
                "schedule" -> vm.advanceFromSchedule(onStepChanged)
                "routine" -> vm.advanceFromRoutine(onStepChanged)
                "commute" -> vm.advanceFromCommute(onStepChanged)
            }
        },
        onBack = {
            val index = onboardingOrder.indexOf(state.step)
            if (index > 0) onStepChanged(onboardingOrder[index - 1])
        },
        onFinish = { vm.finish { onFinished() } },
        onMessageShown = vm::messageShown,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    universityRepository: UniversityRepository? = null,
    geocodingProvider: GeocodingProvider? = null,
    onUpdate: ((OnboardingUiState) -> OnboardingUiState) -> Unit,
    onSelectUniversity: (UniversityDto) -> Unit = {},
    onSelectVerifiedCampus: (UniversityCampusDto) -> Unit = {},
    onSaveProfile: () -> Unit,
    onSaveAddress: () -> Unit,
    onSaveClass: (ClassInput, () -> Unit) -> Unit,
    onDeleteClass: (Long, () -> Unit) -> Unit,
    onClearDeleteClassError: () -> Unit = {},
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
                        CsSecondaryButton("Kembali", onBack, modifier = Modifier.weight(1f), enabled = !state.saving)
                    }
                    CsPrimaryButton(
                        if (state.step == "profile") "Simpan dan lanjut" else "Lanjut",
                        onNext,
                        modifier = Modifier.weight(1f),
                        loading = state.saving,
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
                "profile" -> ProfileStep(state, universityRepository, onUpdate, onSelectUniversity)
                "address" -> AddressStep(state, geocodingProvider, onUpdate, onSelectVerifiedCampus)
                "schedule" -> ScheduleStep(state, onSaveClass, onDeleteClass, onClearDeleteClassError)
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
private fun ProfileStep(
    state: OnboardingUiState,
    universityRepository: UniversityRepository?,
    onUpdate: ((OnboardingUiState) -> OnboardingUiState) -> Unit,
    onSelectUniversity: (UniversityDto) -> Unit,
) {
    OutlinedTextField(
        value = state.nickname,
        onValueChange = { value -> onUpdate { it.copy(nickname = value.take(40)) } },
        label = { Text("Nama panggilan") },
        singleLine = true,
        isError = state.fieldErrors["nickname"] != null,
        supportingText = state.fieldErrors["nickname"]?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
    )
    if (universityRepository != null) {
        UniversityPickerField(
            universityName = state.university,
            universityId = state.universityId,
            manualMode = state.manualUniversityMode,
            error = state.fieldErrors["university"] ?: state.fieldErrors["profile.university"],
            repository = universityRepository,
            onSelectFromCatalog = onSelectUniversity,
            onManualModeChange = { manual ->
                onUpdate {
                    it.copy(
                        manualUniversityMode = manual,
                        universityId = if (manual) null else it.universityId,
                    )
                }
            },
            onManualNameChange = { value -> onUpdate { it.copy(university = value, universityId = null) } },
        )
    } else {
        OutlinedTextField(
            value = state.university,
            onValueChange = { value -> onUpdate { it.copy(university = value.take(180)) } },
            label = { Text("Universitas") },
            singleLine = true,
            isError = state.fieldErrors["university"] != null,
            supportingText = state.fieldErrors["university"]?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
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
private fun AddressStep(
    state: OnboardingUiState,
    geocodingProvider: GeocodingProvider?,
    onUpdate: ((OnboardingUiState) -> OnboardingUiState) -> Unit,
    onSelectVerifiedCampus: (UniversityCampusDto) -> Unit,
) {
    var pickingKind by remember { mutableStateOf<String?>(null) }

    OutlinedTextField(
        value = state.homeLabel,
        onValueChange = { value -> onUpdate { it.copy(homeLabel = value.take(30)) } },
        label = { Text("Label rumah / kos") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.homeAddress,
        onValueChange = { value -> onUpdate { it.copy(homeAddress = value.take(255)) } },
        label = { Text("Alamat rumah / kos") },
        minLines = 2,
        isError = state.fieldErrors["home_address"] != null,
        supportingText = state.fieldErrors["home_address"]?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
    )
    LocationPinControl(
        lat = state.homeLat,
        lng = state.homeLng,
        source = state.homeCoordinateSource,
        pickLabel = "Pilih titik rumah di peta",
        onPick = { pickingKind = "home" },
        onClear = { onUpdate { it.copy(homeLat = null, homeLng = null, homeCoordinateSource = null) } },
    )

    if (state.verifiedCampuses.isNotEmpty()) {
        Text("Kampus terverifikasi", style = CsType.bodyStrong, color = CsColors.Tinta)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.verifiedCampuses.forEach { campus ->
                val selected = state.selectedCampusId == campus.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CsShape.card)
                        .background(if (selected) CsColors.TepatBg else Color.White)
                        .border(1.dp, if (selected) CsColors.Tepat else CsColors.Garis, CsShape.card)
                        .clickable { onSelectVerifiedCampus(campus) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(campus.name, style = CsType.bodyStrong, color = CsColors.Tinta)
                        campus.address?.let { Text(it, style = CsType.caption, color = CsColors.Tinta2) }
                    }
                    Text(if (selected) "Dipilih" else "Pilih", style = CsType.caption, color = CsColors.Subuh)
                }
            }
        }
    } else if (state.universityId != null) {
        Text(
            "Lokasi kampus resmi untuk ${state.university} belum tersedia di katalog. Kamu bisa menandai titik kampusmu sendiri di peta.",
            style = CsType.caption,
            color = CsColors.Tinta2,
        )
    }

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
    LocationPinControl(
        lat = state.campusLat,
        lng = state.campusLng,
        source = state.campusCoordinateSource,
        pickLabel = "Pilih titik kampus di peta",
        onPick = { pickingKind = "campus" },
        onClear = {
            onUpdate {
                it.copy(
                    campusLat = null,
                    campusLng = null,
                    campusCoordinateSource = null,
                    selectedCampusId = null,
                )
            }
        },
    )
    OutlinedTextField(
        value = state.campusBuilding,
        onValueChange = { value -> onUpdate { it.copy(campusBuilding = value.take(60)) } },
        label = { Text("Gedung utama (opsional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    if (pickingKind != null && geocodingProvider != null) {
        val isHome = pickingKind == "home"
        MapLocationPickerDialog(
            title = if (isHome) "Pilih titik rumah / kos" else "Pilih titik kampus",
            initialLat = if (isHome) state.homeLat else state.campusLat,
            initialLng = if (isHome) state.homeLng else state.campusLng,
            initialSource = if (isHome) state.homeCoordinateSource else state.campusCoordinateSource,
            geocodingProvider = geocodingProvider,
            onDismiss = { pickingKind = null },
            onConfirm = { picked: PickedLocation ->
                if (isHome) {
                    onUpdate {
                        it.copy(
                            homeLat = picked.lat,
                            homeLng = picked.lng,
                            homeCoordinateSource = picked.coordinateSource,
                            homeAddress = if (picked.suggestedAddress != null && it.homeAddress.isBlank()) {
                                picked.suggestedAddress.take(255)
                            } else {
                                it.homeAddress
                            },
                        )
                    }
                } else {
                    onUpdate {
                        it.copy(
                            campusLat = picked.lat,
                            campusLng = picked.lng,
                            campusCoordinateSource = picked.coordinateSource,
                            selectedCampusId = null,
                            campusAddress = if (picked.suggestedAddress != null && it.campusAddress.isBlank()) {
                                picked.suggestedAddress.take(255)
                            } else {
                                it.campusAddress
                            },
                        )
                    }
                }
                pickingKind = null
            },
        )
    }
}

@Composable
fun LocationPinControl(
    lat: Double?,
    lng: Double?,
    source: String?,
    pickLabel: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onPick) {
                Icon(Icons.Rounded.Map, contentDescription = null, tint = CsColors.Subuh, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (lat != null && lng != null) "Ubah titik di peta" else pickLabel,
                    style = CsType.bodyStrong,
                    color = CsColors.Subuh,
                )
            }
            if (lat != null && lng != null) {
                TextButton(onClick = onClear) {
                    Text("Hapus titik", style = CsType.caption, color = CsColors.Telat)
                }
            }
        }
        if (lat != null && lng != null) {
            val formatted = String.format(Locale.US, "%.5f, %.5f", lat, lng)
            val sourceLabel = when (source) {
                "photon" -> "pencarian alamat"
                "gps" -> "lokasi perangkat"
                "catalog_campus" -> "katalog kampus"
                else -> "pin manual"
            }
            Text(
                "Koordinat tersimpan: $formatted ($sourceLabel)",
                style = CsType.caption,
                color = CsColors.Tepat,
            )
        }
    }
}

@Composable
private fun ScheduleStep(
    state: OnboardingUiState,
    onSaveClass: (ClassInput, () -> Unit) -> Unit,
    onDeleteClass: (Long, () -> Unit) -> Unit,
    onClearDeleteClassError: () -> Unit,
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
                        "${id.campusmart.app.core.dayName(session.day)} ${session.start.asUserClock()}–${session.end.asUserClock()}",
                        style = CsType.caption,
                        color = CsColors.Tinta2,
                    )
                }
                TextButton(onClick = {
                    onClearDeleteClassError()
                    deleteTarget = session
                }) {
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
        val isDeleting = state.deletingClassId == target.id
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    onClearDeleteClassError()
                    deleteTarget = null
                }
            },
            title = { Text("Hapus kelas?", style = CsType.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.courseName} akan dihapus dari jadwal.", style = CsType.body)
                    state.deleteClassError?.let { Text(it, style = CsType.caption, color = CsColors.Telat) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onDeleteClass(target.id) { deleteTarget = null } },
                    enabled = !isDeleting,
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CsColors.Telat)
                    } else {
                        Text("Hapus", color = CsColors.Telat)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onClearDeleteClassError()
                        deleteTarget = null
                    },
                    enabled = !isDeleting,
                ) { Text("Batal") }
            },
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

        CsPrimaryButton("Aktifkan alarm", onFinish, loading = state.saving)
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
            onDeleteClass = { _, _ -> },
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
