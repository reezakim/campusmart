package id.campusmart.app.feature.home

import android.app.Activity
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import id.campusmart.app.core.designsystem.components.CsBanner
import id.campusmart.app.core.designsystem.components.CsEmptyState
import id.campusmart.app.core.designsystem.components.CsInsightCard
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.core.designsystem.components.CsSkyPlan
import id.campusmart.app.core.designsystem.components.CsTimePickerDialog
import id.campusmart.app.domain.WakeupFeedbackFormatter
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.feature.home.ActivityEstimateRow
import id.campusmart.app.alarm.AlarmPermissions
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun HomeRoute(
    onOpenMorningTrial: () -> Unit,
    onOpenCommuteTrial: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenRoute: () -> Unit = {},
    onOpenAlarmHelp: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val container = app.container
    val vm: HomeViewModel = viewModel {
        HomeViewModel(
            bootstrapRepository = container.bootstrapRepository,
            scheduleRepository = container.scheduleRepository,
            routineRepository = container.routineRepository,
            commuteRepository = container.commuteRepository,
            settingsRepository = container.settingsRepository,
            habitRepository = container.habitRepository,
            userFlow = container.dao.observeUser(),
            dao = container.dao,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionsOk by remember { mutableStateOf(AlarmPermissions.hasAll(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsOk = AlarmPermissions.hasAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    HomeScreen(
        state = state,
        permissionsOk = permissionsOk,
        onRequestPermissions = { (context as? Activity)?.let(AlarmPermissions::request) },
        onStartMorningTrial = onOpenMorningTrial,
        onStartCommuteTrial = onOpenCommuteTrial,
        onAddClass = onOpenSchedule,
        onOpenRoute = onOpenRoute,
        onAlarmHelp = onOpenAlarmHelp,
        onToggleSkipTomorrow = vm::toggleSkipTomorrow,
        onRecordWakeupFeedback = { time -> vm.recordWakeupFeedback(time) },
        onRefresh = vm::refresh,
        onMessageShown = vm::messageShown,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    permissionsOk: Boolean,
    onRequestPermissions: () -> Unit,
    onStartMorningTrial: () -> Unit,
    onStartCommuteTrial: () -> Unit,
    onAddClass: () -> Unit,
    onOpenRoute: () -> Unit = {},
    onAlarmHelp: () -> Unit,
    onToggleSkipTomorrow: () -> Unit,
    onRecordWakeupFeedback: (LocalTime) -> Unit = {},
    onRefresh: () -> Unit,
    onMessageShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    var showWakeupPicker by remember { mutableStateOf(false) }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = CsSpacing.screen,
                vertical = CsSpacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(CsSpacing.l),
        ) {
            item {
                Text("Selamat pagi, ${state.userName}", style = CsType.title, color = CsColors.Tinta)
            }

            if (state.offline) {
                item { CsBanner("Tidak ada koneksi. Rencana dihitung dari data terakhir.", actionLabel = "Coba lagi", onAction = onRefresh) }
            }
            if (!permissionsOk) {
                item {
                    CsBanner(
                        "Alarm bisa telat karena izin belum diberikan.",
                        actionLabel = "Izinkan",
                        onAction = onRequestPermissions,
                    )
                }
            }

            val plan = state.todayPlan ?: state.nextPlan
            if (plan != null) {
                val todayPlan = state.todayPlan
                item {
                    Text(
                        if (todayPlan != null) {
                            "Kelas pertama ${todayPlan.firstClass.courseName} pukul ${todayPlan.classAt.toLocalTime().asUserClock()}. " +
                                "Berangkat ${todayPlan.departAt.toLocalTime().asUserClock()}."
                        } else {
                            "Hari ini bebas kelas. Rencana berikutnya ${plan.firstClass.courseName} pukul ${plan.classAt.toLocalTime().asUserClock()}."
                        },
                        style = CsType.body,
                        color = CsColors.Tinta2,
                    )
                }

                item {
                    if (todayPlan != null) {
                        CsSkyPlan(plan = plan, now = LocalTime.now())
                    } else {
                        Column {
                            Text("Rencana kelas berikutnya", style = CsType.heading, color = CsColors.Tinta)
                            Spacer(Modifier.height(8.dp))
                            CsSkyPlan(plan = plan)
                        }
                    }
                }

                if (state.activityEstimates.isNotEmpty() || state.commuteEstimate != null) {
                    item(key = "accuracy_chips", contentType = "chips") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.commuteEstimate?.let { est ->
                                item(key = "commute_estimate", contentType = "chip") { CsAccuracyChip(est) }
                            }
                            items(
                                items = state.activityEstimates,
                                key = { row -> row.activity.key },
                                contentType = { "chip" },
                            ) { row ->
                                CsAccuracyChip(row.estimate)
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CsPrimaryButton("Mulai uji pagi", onStartMorningTrial)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CsSecondaryButton("Saya berangkat", onStartCommuteTrial, modifier = Modifier.weight(1f))
                            CsSecondaryButton("Cek rute", onOpenRoute, modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Lewati alarm besok", style = CsType.bodyStrong, color = CsColors.Tinta)
                            Text("Kalau besok libur atau tidak masuk.", style = CsType.caption, color = CsColors.Tinta2)
                        }
                        Switch(
                            checked = state.skipTomorrow,
                            enabled = !state.skipTomorrowBusy,
                            onCheckedChange = { onToggleSkipTomorrow() },
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White, CsShape.card)
                            .border(1.dp, CsColors.Garis, CsShape.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Kebiasaan pagi & bangun", style = CsType.bodyStrong, color = CsColors.Tinta)
                                Text(
                                    if (state.habitTotalToday > 0) {
                                        "${state.habitCompletedToday}/${state.habitTotalToday} kebiasaan selesai · Streak ${state.habitStreak} hari"
                                    } else {
                                        "Catat jam bangun aktualmu hari ini."
                                    },
                                    style = CsType.caption,
                                    color = CsColors.Tinta2,
                                )
                            }
                            androidx.compose.material3.TextButton(onClick = { showWakeupPicker = true }) {
                                Text(
                                    if (state.todayWakeupFeedback == null) "Catat bangun" else "Ubah",
                                    style = CsType.caption,
                                    color = CsColors.Subuh,
                                )
                            }
                        }
                        state.todayWakeupFeedback?.let { fb ->
                            Text(
                                "Feedback bangun hari ini: ${WakeupFeedbackFormatter.formatDelta(fb.delayMinutes)}",
                                style = CsType.caption,
                                color = if (fb.delayMinutes <= 0) CsColors.Tepat else CsColors.Uji,
                            )
                        }
                    }
                }

                items(
                    items = state.insights,
                    key = { insight -> "${insight.priority}:${insight.text.hashCode()}" },
                    contentType = { "insight" },
                ) { insight ->
                    CsInsightCard(insight.text)
                }

                item {
                    Text(
                        "Alarm tidak bunyi?",
                        style = CsType.bodyStrong,
                        color = CsColors.Subuh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onAlarmHelp)
                            .padding(top = 4.dp)
                            .background(CsColors.Kertas, RoundedCornerShape(8.dp))
                            .padding(12.dp),
                    )
                }
            } else {
                item {
                    CsEmptyState(
                        message = "Belum ada jadwal kuliah. Tambah kelas pertamamu supaya alarm bisa dihitung.",
                        actionLabel = "Tambah kelas",
                        onAction = onAddClass,
                    )
                }
            }
        }
    }

    if (showWakeupPicker) {
        CsTimePickerDialog(
            title = "Jam berapa kamu benar-benar bangun?",
            initialTime = state.todayPlan?.wakeAt?.toLocalTime() ?: LocalTime.now(),
            onDismiss = { showWakeupPicker = false },
            onConfirm = { picked ->
                onRecordWakeupFeedback(picked)
                showWakeupPicker = false
            },
        )
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun HomePreview() {
    val sample = DayPlan(
        date = LocalDate.of(2026, 12, 14),
        firstClass = ClassSession(1, "Struktur Data", DayOfWeek.MONDAY, LocalTime.parse("07:00"), LocalTime.parse("09:30"), "C-204"),
        wakeAt = LocalDateTime.of(2026, 12, 14, 5, 35),
        prepStartAt = LocalDateTime.of(2026, 12, 14, 5, 40),
        departAt = LocalDateTime.of(2026, 12, 14, 6, 25),
        arriveAt = LocalDateTime.of(2026, 12, 14, 6, 50),
        classAt = LocalDateTime.of(2026, 12, 14, 7, 0),
        prepMinutes = 45,
        commuteMinutes = 25,
        tooEarly = false,
    )
    CsTheme {
        HomeScreen(
            state = HomeUiState(
                isLoading = false,
                userName = "Dina",
                todayPlan = sample,
                insights = listOf(
                    id.campusmart.app.domain.Insight(6, "Hari terberat: Senin, bangun 05:35 untuk kelas Struktur Data 07:00."),
                ),
                activityEstimates = listOf(
                    ActivityEstimateRow(
                        id.campusmart.app.domain.model.RoutineActivity("shower", "Mandi", id.campusmart.app.domain.model.Mode.TRIAL, 20, true, 1),
                        Estimate(23, EstimateSource.TRIAL_ACCURATE, 3),
                    ),
                ),
            ),
            permissionsOk = true,
            onRequestPermissions = {},
            onStartMorningTrial = {},
            onStartCommuteTrial = {},
            onAddClass = {},
            onAlarmHelp = {},
            onToggleSkipTomorrow = {},
            onRefresh = {},
            onMessageShown = {},
        )
    }
}
