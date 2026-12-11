package id.campusmart.app.feature.trial

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.campusmart.app.CampuSmartApp
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.core.designsystem.components.CsPrimaryButton
import id.campusmart.app.core.designsystem.components.CsSecondaryButton
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource

@Composable
fun MorningTrialRoute(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val c = app.container
    val vm: TrialViewModel = viewModel {
        TrialViewModel(c.trialRepository, c.routineRepository, c.commuteRepository, c.dao, "activity")
    }
    val state by vm.state.collectAsStateWithLifecycle()

    TrialScreen(
        state = state,
        title = "Uji pagi",
        startLabel = "Mulai uji",
        finishLabel = { "Selesai ${it}" },
        onStart = vm::startCurrent,
        onFinish = vm::finishCurrent,
        onSkip = vm::skipCurrent,
        onCancel = vm::cancelAll,
        onConfirmKeep = vm::keepSuspicious,
        onConfirmDiscard = vm::discardSuspicious,
        onMessageShown = vm::messageShown,
        onBack = onBack,
    )
}

@Composable
fun CommuteTrialRoute(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as CampuSmartApp
    val c = app.container
    val vm: TrialViewModel = viewModel {
        TrialViewModel(c.trialRepository, c.routineRepository, c.commuteRepository, c.dao, "commute")
    }
    val state by vm.state.collectAsStateWithLifecycle()

    TrialScreen(
        state = state,
        title = "Uji perjalanan",
        startLabel = "Mulai perjalanan",
        finishLabel = { "Sudah sampai" },
        onStart = vm::startCurrent,
        onFinish = vm::finishCurrent,
        onSkip = vm::skipCurrent,
        onCancel = vm::cancelAll,
        onConfirmKeep = vm::keepSuspicious,
        onConfirmDiscard = vm::discardSuspicious,
        onMessageShown = vm::messageShown,
        onBack = onBack,
    )
}

@Composable
fun TrialScreen(
    state: TrialUiState,
    title: String,
    startLabel: String,
    finishLabel: (String) -> String,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onSkip: () -> Unit,
    onCancel: () -> Unit,
    onConfirmKeep: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onMessageShown: () -> Unit,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(CsColors.Malam)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = CsSpacing.xl, vertical = CsSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = CsType.caption, color = Color.White.copy(alpha = 0.65f))
            Spacer(Modifier.height(CsSpacing.s))
            Text(
                state.current?.label ?: "Tidak ada yang diuji",
                style = CsType.title,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(CsSpacing.l))

            Text(
                formatStopwatch(state.elapsedSeconds),
                style = CsType.timeHero.copy(fontSize = 76.sp),
                color = Color.White,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )

            if (state.estimate.minutes > 0) {
                Text(
                    "Perkiraanmu ${state.estimate.minutes} menit",
                    style = CsType.body,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.height(CsSpacing.l))

            if (state.total > 1) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Antrean ${state.index + 1} dari ${state.total}", style = CsType.caption, color = Color.White.copy(alpha = 0.6f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(state.total) { index ->
                            Box(
                                Modifier
                                    .size(if (index == state.index) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (index <= state.index) CsColors.Pagi else Color.White.copy(alpha = 0.25f)),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (state.finished) {
                Text(
                    state.message ?: "Semua uji selesai. Estimasi diperbarui.",
                    style = CsType.body,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(CsSpacing.l))
                CsPrimaryButton("Kembali ke Beranda", onBack, dark = true)
            } else {
                if (state.startedAt == null) {
                    CsPrimaryButton(startLabel, onStart, dark = true)
                } else {
                    CsPrimaryButton(finishLabel(state.current?.label.orEmpty()), onFinish, dark = true)
                }
                Spacer(Modifier.height(CsSpacing.m))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!state.finished && state.current != null) {
                        CsSecondaryButton("Lewati", onSkip, modifier = Modifier.weight(1f), dark = true)
                    }
                    CsSecondaryButton("Batalkan", onCancel, modifier = Modifier.weight(1f), dark = true)
                }
            }
            Spacer(Modifier.height(CsSpacing.m))
        }
    }

    if (state.askConfirm) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Hasil jauh lebih lama", style = CsType.title) },
            text = {
                Text(
                    "Hasil ini lebih dari dua kali perkiraanmu. Simpan tetap atau buang?",
                    style = CsType.body,
                )
            },
            confirmButton = { TextButton(onClick = onConfirmKeep) { Text("Simpan") } },
            dismissButton = { TextButton(onClick = onConfirmDiscard) { Text("Buang", color = CsColors.Telat) } },
        )
    }
}

private fun formatStopwatch(seconds: Long): String {
    val minutes = seconds / 60
    val rest = seconds % 60
    return "%02d:%02d".format(minutes, rest)
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun TrialPreview() {
    CsTheme {
        TrialScreen(
            state = TrialUiState(
                loading = false,
                subjects = listOf(TrialSubject("shower", "Mandi"), TrialSubject("breakfast", "Sarapan")),
                index = 0,
                startedAt = 1L,
                elapsedSeconds = 83,
                estimate = Estimate(20, EstimateSource.TRIAL_ROUGH, 1),
            ),
            title = "Uji pagi",
            startLabel = "Mulai uji",
            finishLabel = { "Selesai $it" },
            onStart = {},
            onFinish = {},
            onSkip = {},
            onCancel = {},
            onConfirmKeep = {},
            onConfirmDiscard = {},
            onMessageShown = {},
            onBack = {},
        )
    }
}
