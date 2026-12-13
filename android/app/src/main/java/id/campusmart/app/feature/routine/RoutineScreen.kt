package id.campusmart.app.feature.routine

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsAccuracyChip
import id.campusmart.app.core.designsystem.components.CsMinuteStepper
import id.campusmart.app.core.designsystem.components.CsModeToggle
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsTimePickerField
import id.campusmart.app.core.designsystem.components.CsTrialDots
import id.campusmart.app.core.network.dto.MorningHabitDto
import id.campusmart.app.domain.WakeupFeedbackFormatter
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val transportLabels = mapOf(
    "motorcycle" to "Motor",
    "car" to "Mobil",
    "public_transport" to "Transportasi umum",
    "bicycle" to "Sepeda",
    "walk" to "Jalan kaki",
)

fun transportLabel(transport: String): String = transportLabels[transport] ?: transport

@Composable
fun RoutineRoute(onOpenMorningTrial: () -> Unit) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val c = app.container
    val vm: RoutineViewModel = viewModel {
        RoutineViewModel(
            c.routineRepository,
            c.commuteRepository,
            c.settingsRepository,
            c.trialRepository,
            c.habitRepository,
            c.profileRepository,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    RoutineScreen(
        state = state,
        onSetMode = vm::setMode,
        onSetMinutes = vm::setMinutes,
        onToggleEnabled = vm::toggleEnabled,
        onAddActivity = vm::addActivity,
        onDeleteActivity = vm::deleteActivity,
        onAddCommute = vm::addCommute,
        onUpdateCommute = vm::updateCommute,
        onSetPrimary = vm::setPrimary,
        onDeleteCommute = vm::deleteCommute,
        onUpdateSettings = vm::updateSettings,
        onOpenHistory = vm::openHistory,
        onCloseHistory = vm::closeHistory,
        onDiscardTrial = vm::discardTrial,
        onDeleteTrial = vm::deleteTrial,
        onToggleHabit = vm::toggleHabit,
        onAddHabit = vm::addHabit,
        onDeleteHabit = vm::deleteHabit,
        onSaveWakeupFeedback = vm::saveWakeupFeedback,
        onMessageShown = vm::messageShown,
        onOpenMorningTrial = onOpenMorningTrial,
    )
}

@Composable
fun RoutineScreen(
    state: RoutineUiState,
    onSetMode: (RoutineActivity, Boolean) -> Unit,
    onSetMinutes: (RoutineActivity, Int) -> Unit,
    onToggleEnabled: (RoutineActivity, Boolean) -> Unit,
    onAddActivity: (String, String, Int) -> Unit,
    onDeleteActivity: (RoutineActivity) -> Unit,
    onAddCommute: (String, String, Int) -> Unit,
    onUpdateCommute: (CommuteOption, String?, Int?) -> Unit,
    onSetPrimary: (CommuteOption) -> Unit,
    onDeleteCommute: (CommuteOption) -> Unit,
    onUpdateSettings: (Int?, Int?, Int?) -> Unit,
    onOpenHistory: (String, String, String) -> Unit,
    onCloseHistory: () -> Unit,
    onDiscardTrial: (Trial) -> Unit,
    onDeleteTrial: (Trial) -> Unit,
    onToggleHabit: (MorningHabitDto, Boolean) -> Unit = { _, _ -> },
    onAddHabit: (String) -> Unit = {},
    onDeleteHabit: (MorningHabitDto) -> Unit = {},
    onSaveWakeupFeedback: (LocalTime, LocalTime, String) -> Unit = { _, _, _ -> },
    onMessageShown: () -> Unit,
    onOpenMorningTrial: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Persiapan alarm, 1 = Kebiasaan pagi
    var showAdd by remember { mutableStateOf(false) }
    var showAddHabit by remember { mutableStateOf(false) }
    var newHabitTitle by remember { mutableStateOf("") }
    var showCommute by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<RoutineActivity?>(null) }
    var plannedWake by remember { mutableStateOf(LocalTime.of(5, 30)) }
    var actualWake by remember { mutableStateOf(LocalTime.now()) }
    var wakeNote by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = CsColors.Kertas,
        floatingActionButton = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(CsColors.Subuh)
                    .clickable {
                        if (selectedTab == 0) showAdd = true else showAddHabit = true
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                    Text(
                        if (selectedTab == 0) "Tambah aktivitas" else "Tambah kebiasaan",
                        style = CsType.bodyStrong,
                        color = Color.White,
                    )
                }
            }
        },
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
            item { Text("Rutinitas & Kebiasaan", style = CsType.title, color = CsColors.Tinta) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Persiapan alarm", style = CsType.caption) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Kebiasaan pagi", style = CsType.caption) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (selectedTab == 0) {
                item {
                    Text(
                        "Durasi di tab ini dipakai menghitung jam bangun dan alarm otomatis.",
                        style = CsType.caption,
                        color = CsColors.Tinta2,
                    )
                }

                item {
                    CsPrimaryButton("Mulai uji pagi", onOpenMorningTrial)
                }

                item { SectionTitle("Aktivitas persiapan pagi") }
                items(state.activities, key = { it.activity.key }) { row ->
                    ActivityCard(
                        row = row,
                        onSetMode = { onSetMode(row.activity, it) },
                        onSetMinutes = { onSetMinutes(row.activity, it) },
                        onToggleEnabled = { onToggleEnabled(row.activity, it) },
                        onHistory = {
                            onOpenHistory(row.activity.label, "activity", row.activity.key)
                        },
                        onDelete = { deleteTarget = row.activity },
                    )
                }

                item { SectionTitle("Perjalanan") }
                items(state.commutes, key = { "commute-${it.option.transport}" }) { row ->
                    CommuteCardRow(
                        row = row,
                        onSetPrimary = { onSetPrimary(row.option) },
                        onSetMode = { trial -> onUpdateCommute(row.option, if (trial) "trial" else "manual", null) },
                        onSetMinutes = { onUpdateCommute(row.option, null, it) },
                        onHistory = { onOpenHistory(transportLabel(row.option.transport), "commute", row.option.transport) },
                        onDelete = { onDeleteCommute(row.option) },
                    )
                }
                item {
                    TextButton(onClick = { showCommute = true }) {
                        Text("Tambah moda perjalanan", style = CsType.bodyStrong, color = CsColors.Subuh)
                    }
                }

                item { SectionTitle("Buffer") }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CsShape.card)
                            .background(Color.White)
                            .border(1.dp, CsColors.Garis, CsShape.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        BufferRow("Datang lebih awal", state.settings.arriveEarly) {
                            onUpdateSettings(it, null, null)
                        }
                        BufferRow("Cadangan macet", state.settings.trafficBuffer) {
                            onUpdateSettings(null, it, null)
                        }
                        BufferRow("Jeda bangun", state.settings.wakeGrace) {
                            onUpdateSettings(null, null, it)
                        }
                    }
                }
            } else {
                item {
                    Text(
                        "Kebiasaan harian ini terpisah dari perhitungan jam bangun dan tidak mengubah jadwal alarm.",
                        style = CsType.caption,
                        color = CsColors.Tinta2,
                    )
                }

                // Weekly stats & streak card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CsShape.card)
                            .background(Color.White)
                            .border(1.dp, CsColors.Garis, CsShape.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Streak aktif", style = CsType.caption, color = CsColors.Tinta2)
                                Text("${state.habitStats.currentStreak} hari", style = CsType.heading, color = CsColors.Subuh)
                            }
                            Column {
                                Text("Streak terbaik", style = CsType.caption, color = CsColors.Tinta2)
                                Text("${state.habitStats.bestStreak} hari", style = CsType.heading, color = CsColors.Tinta)
                            }
                            Column {
                                Text("7 hari terakhir", style = CsType.caption, color = CsColors.Tinta2)
                                Text("${state.habitStats.weeklyCompletionRate}%", style = CsType.heading, color = CsColors.Tepat)
                            }
                        }

                        if (state.habitStats.weeklyDays.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                state.habitStats.weeklyDays.forEach { day ->
                                    val ratio = if (day.total > 0) day.completed.toFloat() / day.total.toFloat() else 0f
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .width(26.dp)
                                                .height(26.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    when {
                                                        ratio >= 1f -> CsColors.Tepat
                                                        ratio > 0f -> CsColors.Pagi
                                                        else -> CsColors.Garis
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "${day.completed}",
                                                style = CsType.caption,
                                                color = if (ratio >= 1f) Color.White else CsColors.Tinta,
                                            )
                                        }
                                        Text(day.date.takeLast(2), style = CsType.caption, color = CsColors.Tinta2)
                                    }
                                }
                            }
                        }
                    }
                }

                item { SectionTitle("Checklist pagi hari ini") }
                items(state.habits, key = { "habit-${it.id}" }) { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CsShape.card)
                            .background(Color.White)
                            .border(1.dp, CsColors.Garis, CsShape.card)
                            .clickable { onToggleHabit(habit, !habit.completedToday) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = habit.completedToday,
                            onCheckedChange = { checked -> onToggleHabit(habit, checked) },
                        )
                        Text(
                            habit.title,
                            style = CsType.body,
                            color = if (habit.completedToday) CsColors.Tinta2 else CsColors.Tinta,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onDeleteHabit(habit) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus kebiasaan", tint = CsColors.Tinta2)
                        }
                    }
                }

                item { SectionTitle("Wake-up Feedback") }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CsShape.card)
                            .background(Color.White)
                            .border(1.dp, CsColors.Garis, CsShape.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "Catat perbandingan jam alarm dengan waktu kamu benar-benar bangun.",
                            style = CsType.caption,
                            color = CsColors.Tinta2,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CsTimePickerField(
                                label = "Jam alarm",
                                time = plannedWake,
                                onTimeSelected = { plannedWake = it },
                                modifier = Modifier.weight(1f),
                            )
                            CsTimePickerField(
                                label = "Bangun aktual",
                                time = actualWake,
                                onTimeSelected = { actualWake = it },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = wakeNote,
                            onValueChange = { wakeNote = it.take(160) },
                            label = { Text("Catatan singkat (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CsPrimaryButton(
                            text = "Simpan catatan bangun",
                            onClick = {
                                onSaveWakeupFeedback(plannedWake, actualWake, wakeNote)
                                wakeNote = ""
                            },
                        )

                        if (state.recentWakeupFeedbacks.isNotEmpty()) {
                            HorizontalDivider(color = CsColors.Garis)
                            Text("Riwayat 7 hari terakhir", style = CsType.bodyStrong, color = CsColors.Tinta)
                            state.recentWakeupFeedbacks.forEach { fb ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(fb.feedbackDate, style = CsType.caption, color = CsColors.Tinta2)
                                    Text(
                                        WakeupFeedbackFormatter.formatDelta(fb.delayMinutes),
                                        style = CsType.caption,
                                        color = if (fb.delayMinutes <= 0) CsColors.Tepat else CsColors.Uji,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddHabit) {
        AlertDialog(
            onDismissRequest = { showAddHabit = false },
            title = { Text("Tambah kebiasaan pagi", style = CsType.title) },
            text = {
                OutlinedTextField(
                    value = newHabitTitle,
                    onValueChange = { newHabitTitle = it.take(80) },
                    label = { Text("Nama kebiasaan") },
                    placeholder = { Text("Contoh: Minum air putih") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newHabitTitle.trim().isNotBlank()) {
                            onAddHabit(newHabitTitle.trim())
                            newHabitTitle = ""
                            showAddHabit = false
                        }
                    },
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddHabit = false }) { Text("Batal") }
            },
        )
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

    if (showCommute) {
        AddCommuteSheet(
            existing = state.commutes.map { it.option.transport }.toSet(),
            onDismiss = { showCommute = false },
            onSave = { transport, minutes ->
                onAddCommute(transport, "manual", minutes)
                showCommute = false
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus aktivitas?", style = CsType.title) },
            text = { Text("${target.label} akan dihapus dari rutinitas pagimu.", style = CsType.body) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteActivity(target)
                    deleteTarget = null
                }) { Text("Hapus", color = CsColors.Telat) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } },
        )
    }

    state.history?.let { history ->
        RoutineHistorySheet(
            history = history,
            onDismiss = onCloseHistory,
            onDiscard = onDiscardTrial,
            onDelete = onDeleteTrial,
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = CsType.heading, color = CsColors.Tinta)
}

@Composable
fun ActivityCard(
    row: ActivityRow,
    onSetMode: (Boolean) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onHistory: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(Color.White)
            .border(1.dp, CsColors.Garis, CsShape.card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = onHistory)) {
                Text(row.activity.label, style = CsType.bodyStrong, color = CsColors.Tinta)
                Text("Ketuk untuk riwayat uji", style = CsType.caption, color = CsColors.Tinta2)
            }
            Switch(checked = row.activity.enabled, onCheckedChange = onToggleEnabled)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CsModeToggle(trial = row.activity.mode == Mode.TRIAL, onSelect = onSetMode, modifier = Modifier.width(150.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CsMinuteStepper(
                value = if (row.activity.mode == Mode.TRIAL) row.estimate.minutes else row.activity.manualMinutes,
                onValueChange = onSetMinutes,
                enabled = true,
                modifier = Modifier.weight(1f),
            )
            CsAccuracyChip(row.estimate)
        }
        if (row.activity.mode == Mode.TRIAL) {
            CsTrialDots(count = row.estimate.trialCount)
        }
        if (onDelete != null && row.activity.key.startsWith("custom")) {
            TextButton(onClick = onDelete) {
                Text("Hapus aktivitas", style = CsType.caption, color = CsColors.Telat)
            }
        }
    }
}

@Composable
fun CommuteCardRow(
    row: CommuteRow,
    onSetPrimary: () -> Unit,
    onSetMode: (Boolean) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onHistory: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(Color.White)
            .border(if (row.option.isPrimary) 2.dp else 1.dp, if (row.option.isPrimary) CsColors.Subuh else CsColors.Garis, CsShape.card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = onHistory)) {
                Text(transportLabel(row.option.transport), style = CsType.bodyStrong, color = CsColors.Tinta)
                if (row.option.isPrimary) {
                    Text("Moda utama", style = CsType.caption, color = CsColors.Subuh)
                }
            }
            if (!row.option.isPrimary) {
                TextButton(onClick = onSetPrimary) { Text("Jadikan utama", style = CsType.caption, color = CsColors.Subuh) }
            }
        }
        CsModeToggle(trial = row.option.mode == Mode.TRIAL, onSelect = onSetMode, modifier = Modifier.width(150.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CsMinuteStepper(
                value = if (row.option.mode == Mode.TRIAL) row.estimate.minutes else row.option.manualMinutes,
                onValueChange = onSetMinutes,
                modifier = Modifier.weight(1f),
            )
            CsAccuracyChip(row.estimate)
        }
        if (row.option.mode == Mode.TRIAL) {
            CsTrialDots(count = row.estimate.trialCount)
        }
        if (!row.option.isPrimary) {
            TextButton(onClick = onDelete) { Text("Hapus", style = CsType.caption, color = CsColors.Telat) }
        }
    }
}

@Composable
private fun BufferRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = CsType.body, color = CsColors.Tinta, modifier = Modifier.weight(1f))
        CsMinuteStepper(value = value, onValueChange = onChange, range = 0..60)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddActivitySheet(onDismiss: () -> Unit, onSave: (String, Int) -> Unit) {
    var label by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(10) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CsSpacing.screen).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Tambah aktivitas", style = CsType.title, color = CsColors.Tinta)
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(30) },
                label = { Text("Nama aktivitas") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            CsMinuteStepper(value = minutes, onValueChange = { minutes = it }, range = 1..120)
            CsPrimaryButton("Simpan aktivitas", onClick = { if (label.isNotBlank()) onSave(label.trim(), minutes) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCommuteSheet(existing: Set<String>, onDismiss: () -> Unit, onSave: (String, Int) -> Unit) {
    var selected by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(25) }
    val options = transportLabels.keys.filter { it !in existing }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CsSpacing.screen).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Tambah moda perjalanan", style = CsType.title, color = CsColors.Tinta)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { option ->
                    FilterChip(
                        selected = selected == option,
                        onClick = { selected = option },
                        label = { Text(transportLabel(option), style = CsType.caption) },
                    )
                }
            }
            CsMinuteStepper(value = minutes, onValueChange = { minutes = it }, range = 1..180)
            CsPrimaryButton(
                "Simpan perjalanan",
                onClick = { if (selected.isNotBlank()) onSave(selected, minutes) },
                enabled = selected.isNotBlank(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineHistorySheet(
    history: HistoryState,
    onDismiss: () -> Unit,
    onDiscard: (Trial) -> Unit,
    onDelete: (Trial) -> Unit,
) {
    val formatter = DateTimeFormatter.ofPattern("d MMM HH:mm")
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CsSpacing.screen).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Riwayat ${history.title}", style = CsType.title, color = CsColors.Tinta)
            if (history.trials.isEmpty()) {
                Text("Belum ada data uji.", style = CsType.body, color = CsColors.Tinta2)
            } else {
                history.trials.take(20).forEach { trial ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                trial.endedAt.atZone(ZoneId.systemDefault()).format(formatter),
                                style = CsType.bodyStrong,
                                color = CsColors.Tinta,
                            )
                            Text(
                                if (trial.kept) "Dipakai" else "Dibuang",
                                style = CsType.caption,
                                color = if (trial.kept) CsColors.Tepat else CsColors.Tinta2,
                            )
                        }
                        Text(formatDuration(trial.durationSeconds), style = CsType.bodyStrong, color = CsColors.Tinta)
                        TextButton(onClick = { onDiscard(trial) }) { Text("Buang", style = CsType.caption, color = CsColors.Uji) }
                        TextButton(onClick = { onDelete(trial) }) { Text("Hapus", style = CsType.caption, color = CsColors.Telat) }
                    }
                    HorizontalDivider(color = CsColors.Garis)
                }
            }
        }
    }
}

fun formatDuration(seconds: Long): String {
    val duration = Duration.ofSeconds(seconds)
    val minutes = duration.toMinutes()
    val rest = duration.seconds % 60
    return if (minutes >= 60) {
        "%d j %02d m".format(minutes / 60, minutes % 60)
    } else {
        "%d m %02d d".format(minutes, rest)
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun RoutinePreview() {
    CsTheme {
        RoutineScreen(
            state = RoutineUiState(
                isLoading = false,
                activities = listOf(
                    ActivityRow(
                        RoutineActivity("shower", "Mandi", Mode.TRIAL, 20, true, 1),
                        Estimate(23, EstimateSource.TRIAL_ACCURATE, 3),
                        emptyList(),
                    ),
                    ActivityRow(
                        RoutineActivity("breakfast", "Sarapan", Mode.MANUAL, 15, true, 2),
                        Estimate(15, EstimateSource.MANUAL, 0),
                        emptyList(),
                    ),
                ),
                commutes = listOf(
                    CommuteRow(
                        CommuteOption("motorcycle", Mode.MANUAL, 25, true),
                        Estimate(25, EstimateSource.NOT_TESTED, 0),
                        emptyList(),
                    ),
                ),
                settings = Settings(10, 0, 5),
            ),
            onSetMode = { _, _ -> },
            onSetMinutes = { _, _ -> },
            onToggleEnabled = { _, _ -> },
            onAddActivity = { _, _, _ -> },
            onDeleteActivity = {},
            onAddCommute = { _, _, _ -> },
            onUpdateCommute = { _, _, _ -> },
            onSetPrimary = {},
            onDeleteCommute = {},
            onUpdateSettings = { _, _, _ -> },
            onOpenHistory = { _, _, _ -> },
            onCloseHistory = {},
            onDiscardTrial = {},
            onDeleteTrial = {},
            onMessageShown = {},
            onOpenMorningTrial = {},
        )
    }
}
