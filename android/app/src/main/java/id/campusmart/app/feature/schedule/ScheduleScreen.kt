package id.campusmart.app.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import id.campusmart.app.core.asClock
import id.campusmart.app.core.dayName
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsClassCard
import id.campusmart.app.core.designsystem.components.CsEmptyState
import id.campusmart.app.core.designsystem.components.CsModeToggle
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.data.ClassInput
import id.campusmart.app.domain.model.ClassSession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun ScheduleRoute() {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val vm: ScheduleViewModel = viewModel { ScheduleViewModel(app.container.scheduleRepository) }
    val state by vm.state.collectAsStateWithLifecycle()

    ScheduleScreen(
        state = state,
        onSelectDay = vm::selectDay,
        onSave = { input, close -> vm.save(input, close) },
        onDelete = vm::delete,
        onMessageShown = vm::messageShown,
        onClearFieldErrors = vm::clearFieldErrors,
    )
}

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onSelectDay: (DayOfWeek) -> Unit,
    onSave: (ClassInput, () -> Unit) -> Unit,
    onDelete: (Long) -> Unit,
    onMessageShown: () -> Unit,
    onClearFieldErrors: () -> Unit,
) {
    var editing by remember { mutableStateOf<ClassSession?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ClassSession?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editing = null
                    onClearFieldErrors()
                    showSheet = true
                },
                containerColor = CsColors.Subuh,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Rounded.Add, contentDescription = "Tambah kelas") },
                text = { Text("Tambah kelas", style = CsType.bodyStrong) },
            )
        },
        containerColor = CsColors.Kertas,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "Jadwal",
                style = CsType.title,
                color = CsColors.Tinta,
                modifier = Modifier.padding(horizontal = CsSpacing.screen, vertical = CsSpacing.l),
            )

            DayStrip(
                selected = state.selectedDay,
                classes = state.classes,
                onSelect = onSelectDay,
            )

            val list = state.dayClasses
            if (list.isEmpty()) {
                Box(Modifier.padding(horizontal = CsSpacing.screen)) {
                    CsEmptyState(
                        message = "Belum ada kelas hari ${dayName(state.selectedDay)}. Tambah kelas pertamamu.",
                        actionLabel = "Tambah kelas",
                        onAction = {
                            editing = null
                            showSheet = true
                        },
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = CsSpacing.screen,
                        end = CsSpacing.screen,
                        top = CsSpacing.m,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(list, key = { it.id }) { session ->
                        Column {
                            CsClassCard(
                                session = session,
                                isFirst = session.id == state.firstClassId,
                                onClick = {
                                    editing = session
                                    onClearFieldErrors()
                                    showSheet = true
                                },
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { deleteTarget = session }) {
                                    Text("Hapus", style = CsType.caption, color = CsColors.Telat)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        ClassEditSheet(
            initial = editing,
            defaultDay = state.selectedDay,
            fieldErrors = state.fieldErrors,
            onDismiss = { showSheet = false },
            onSave = { input ->
                onSave(input) { showSheet = false }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus kelas?", style = CsType.title) },
            text = { Text("${target.courseName} akan dihapus dari jadwal.", style = CsType.body) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(target.id)
                    deleteTarget = null
                }) { Text("Hapus", color = CsColors.Telat) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun DayStrip(
    selected: DayOfWeek,
    classes: List<ClassSession>,
    onSelect: (DayOfWeek) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = CsSpacing.screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DayOfWeek.entries.forEach { day ->
            val hasClass = classes.any { it.day == day }
            val isSelected = day == selected
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) CsColors.Subuh else Color.White)
                    .border(1.dp, if (isSelected) CsColors.Subuh else CsColors.Garis, RoundedCornerShape(12.dp))
                    .clickable { onSelect(day) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    dayName(day).take(3),
                    style = CsType.caption,
                    color = if (isSelected) Color.White else if (hasClass) CsColors.Tinta else CsColors.Tinta2.copy(alpha = 0.45f),
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isSelected -> CsColors.Pagi
                                hasClass -> CsColors.Subuh
                                else -> Color.Transparent
                            },
                        ),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassEditSheet(
    initial: ClassSession?,
    defaultDay: DayOfWeek,
    fieldErrors: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (ClassInput) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var course by remember { mutableStateOf(initial?.courseName.orEmpty()) }
    var day by remember { mutableStateOf(initial?.day ?: defaultDay) }
    var start by remember { mutableStateOf(initial?.start?.asClock() ?: "07:00") }
    var useSks by remember { mutableStateOf(initial?.sks != null) }
    var end by remember { mutableStateOf(initial?.end?.asClock() ?: "09:30") }
    var sks by remember { mutableStateOf(initial?.sks?.toString() ?: "3") }
    var room by remember { mutableStateOf(initial?.room.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CsSpacing.screen)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (initial == null) "Tambah kelas" else "Ubah kelas", style = CsType.title, color = CsColors.Tinta)

            OutlinedTextField(
                value = course,
                onValueChange = { course = it },
                label = { Text("Nama mata kuliah") },
                isError = fieldErrors["course_name"] != null,
                supportingText = fieldErrors["course_name"]?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Hari", style = CsType.bodyStrong)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { item ->
                    FilterChip(
                        selected = day == item,
                        onClick = { day = item },
                        label = { Text(dayName(item).take(3), style = CsType.caption) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it.take(5) },
                    label = { Text("Jam mulai") },
                    placeholder = { Text("07:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    isError = fieldErrors["start_time"] != null,
                    supportingText = fieldErrors["start_time"]?.let { { Text(it) } },
                )
                Column(Modifier.weight(1f)) {
                    Text("Akhir kelas", style = CsType.caption, color = CsColors.Tinta2)
                    CsModeToggle(trial = useSks, onSelect = { useSks = it })
                }
            }

            if (useSks) {
                OutlinedTextField(
                    value = sks,
                    onValueChange = { sks = it.filter(Char::isDigit).take(1) },
                    label = { Text("SKS (1–6)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = fieldErrors["sks"] != null,
                )
            } else {
                OutlinedTextField(
                    value = end,
                    onValueChange = { end = it.take(5) },
                    label = { Text("Jam selesai") },
                    placeholder = { Text("09:30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = fieldErrors["end_time"] != null,
                    supportingText = fieldErrors["end_time"]?.let { { Text(it) } },
                )
            }

            OutlinedTextField(
                value = room,
                onValueChange = { room = it },
                label = { Text("Ruang (opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            localError?.let { Text(it, style = CsType.caption, color = CsColors.Telat) }
            fieldErrors["end_time"]?.let { Text(it, style = CsType.caption, color = CsColors.Telat) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CsSecondaryButton("Batal", onDismiss, modifier = Modifier.weight(1f))
                CsPrimaryButton(
                    text = "Simpan kelas",
                    onClick = {
                        val normalizedStart = normalizeClock(start)
                        val normalizedEnd = normalizeClock(if (useSks) start else end)
                        if (course.isBlank()) {
                            localError = "Nama mata kuliah wajib diisi."
                        } else if (normalizedStart == null) {
                            localError = "Format jam mulai harus HH:MM."
                        } else if (!useSks && normalizedEnd == null) {
                            localError = "Format jam selesai harus HH:MM."
                        } else {
                            onSave(
                                ClassInput(
                                    id = initial?.id,
                                    courseName = course.trim(),
                                    dayOfWeek = day.value,
                                    startTime = normalizedStart,
                                    endTime = if (useSks) null else normalizedEnd,
                                    sks = if (useSks) sks.toIntOrNull() else null,
                                    room = room.ifBlank { null },
                                ),
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun normalizeClock(value: String): String? {
    val parts = value.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return "%02d:%02d".format(h, m)
}

@Preview(showBackground = true)
@Composable
private fun ScheduleEmptyPreview() {
    CsTheme {
        ScheduleScreen(
            state = ScheduleUiState(isLoading = false, selectedDay = DayOfWeek.MONDAY),
            onSelectDay = {},
            onSave = { _, _ -> },
            onDelete = {},
            onMessageShown = {},
            onClearFieldErrors = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScheduleFilledPreview() {
    val session = ClassSession(
        1, "Struktur Data", DayOfWeek.MONDAY,
        LocalTime.parse("07:00"), LocalTime.parse("09:30"), "C-204",
    )
    CsTheme {
        ScheduleScreen(
            state = ScheduleUiState(
                isLoading = false,
                selectedDay = DayOfWeek.MONDAY,
                classes = listOf(session),
                dayClasses = listOf(session),
                firstClassId = 1,
            ),
            onSelectDay = {},
            onSave = { _, _ -> },
            onDelete = {},
            onMessageShown = {},
            onClearFieldErrors = {},
        )
    }
}
