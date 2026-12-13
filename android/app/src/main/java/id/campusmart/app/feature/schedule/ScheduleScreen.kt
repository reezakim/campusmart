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
import androidx.compose.material3.CircularProgressIndicator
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
import id.campusmart.app.core.ClockFormatter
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
import id.campusmart.app.core.designsystem.components.CsTimePickerField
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
        onDelete = { id, onDeleted -> vm.delete(id, onDeleted) },
        onClearDeleteError = vm::clearDeleteError,
        onMessageShown = vm::messageShown,
        onClearFieldErrors = vm::clearFieldErrors,
    )
}

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onSelectDay: (DayOfWeek) -> Unit,
    onSave: (ClassInput, () -> Unit) -> Unit,
    onDelete: (Long, () -> Unit) -> Unit,
    onClearDeleteError: () -> Unit,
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
                                TextButton(onClick = {
                                    onClearDeleteError()
                                    deleteTarget = session
                                }) {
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
            saving = state.saving,
            onDismiss = { if (!state.saving) showSheet = false },
            onSave = { input ->
                onSave(input) { showSheet = false }
            },
        )
    }

    deleteTarget?.let { target ->
        val isDeleting = state.deletingClassId == target.id
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    onClearDeleteError()
                    deleteTarget = null
                }
            },
            title = { Text("Hapus kelas?", style = CsType.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.courseName} akan dihapus dari jadwal dan alarm diperbarui.", style = CsType.body)
                    state.deleteError?.let { err ->
                        Text(err, style = CsType.caption, color = CsColors.Telat)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target.id) { deleteTarget = null }
                    },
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
                        onClearDeleteError()
                        deleteTarget = null
                    },
                    enabled = !isDeleting,
                ) { Text("Batal") }
            },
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
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ClassInput) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var course by remember { mutableStateOf(initial?.courseName.orEmpty()) }
    var day by remember { mutableStateOf(initial?.day ?: defaultDay) }
    var startTime by remember { mutableStateOf(initial?.start ?: LocalTime.of(7, 0)) }
    var useSks by remember { mutableStateOf(initial?.sks != null) }
    var endTime by remember { mutableStateOf(initial?.end ?: LocalTime.of(9, 30)) }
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
                onValueChange = { course = it; localError = null },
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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                CsTimePickerField(
                    label = "Jam mulai",
                    time = startTime,
                    onTimeSelected = { picked ->
                        startTime = picked
                        localError = null
                        if (!useSks && !endTime.isAfter(picked)) {
                            endTime = picked.plusMinutes(100)
                        }
                    },
                    error = fieldErrors["start_time"],
                    modifier = Modifier.weight(1f),
                )
                Column(Modifier.weight(1f)) {
                    Text("Akhir kelas", style = CsType.caption, color = CsColors.Tinta2)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !useSks,
                            onClick = { useSks = false },
                            label = { Text("Jam", style = CsType.caption) },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = useSks,
                            onClick = { useSks = true },
                            label = { Text("SKS", style = CsType.caption) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (useSks) {
                OutlinedTextField(
                    value = sks,
                    onValueChange = { sks = it.filter(Char::isDigit).take(1); localError = null },
                    label = { Text("SKS (1–6)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = fieldErrors["sks"] != null,
                )
            } else {
                CsTimePickerField(
                    label = "Jam selesai",
                    time = endTime,
                    onTimeSelected = {
                        endTime = it
                        localError = null
                    },
                    error = fieldErrors["end_time"],
                    modifier = Modifier.fillMaxWidth(),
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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CsSecondaryButton("Batal", onDismiss, enabled = !saving, modifier = Modifier.weight(1f))
                CsPrimaryButton(
                    text = "Simpan kelas",
                    loading = saving,
                    onClick = {
                        val sksVal = sks.toIntOrNull()
                        if (course.isBlank()) {
                            localError = "Nama mata kuliah wajib diisi."
                        } else if (useSks && (sksVal == null || sksVal !in 1..6)) {
                            localError = "SKS harus 1 sampai 6."
                        } else if (!useSks && !endTime.isAfter(startTime)) {
                            localError = "Jam selesai harus setelah jam mulai."
                        } else {
                            onSave(
                                ClassInput(
                                    id = initial?.id,
                                    courseName = course.trim(),
                                    dayOfWeek = day.value,
                                    startTime = ClockFormatter.formatApi24(startTime),
                                    endTime = if (useSks) null else ClockFormatter.formatApi24(endTime),
                                    sks = if (useSks) sksVal else null,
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

@Preview(showBackground = true)
@Composable
private fun ScheduleEmptyPreview() {
    CsTheme {
        ScheduleScreen(
            state = ScheduleUiState(isLoading = false, selectedDay = DayOfWeek.MONDAY),
            onSelectDay = {},
            onSave = { _, _ -> },
            onDelete = { _, _ -> },
            onClearDeleteError = {},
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
            onDelete = { _, _ -> },
            onClearDeleteError = {},
            onMessageShown = {},
            onClearFieldErrors = {},
        )
    }
}
