package id.campusmart.app.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import id.campusmart.app.core.LocalUse24HourFormat
import id.campusmart.app.core.asUserClock
import id.campusmart.app.core.designsystem.CsColors
import id.campusmart.app.core.designsystem.CsShape
import id.campusmart.app.core.designsystem.CsSpacing
import id.campusmart.app.core.designsystem.CsTheme
import id.campusmart.app.core.designsystem.CsType
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun CsPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    dark: Boolean = false,
) {
    val container = if (dark) CsColors.Pagi else MaterialTheme.colorScheme.primary
    val content = if (dark) CsColors.Tinta else MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        enabled = enabled && !loading,
        shape = CsShape.button,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content, disabledContainerColor = container.copy(alpha = 0.4f)),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = content)
        } else {
            Text(text, style = CsType.bodyStrong)
        }
    }
}

@Composable
fun CsSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dark: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        enabled = enabled,
        shape = CsShape.button,
        border = BorderStroke(1.5.dp, if (dark) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (dark) Color.White else MaterialTheme.colorScheme.primary,
        ),
    ) {
        Text(text, style = CsType.bodyStrong)
    }
}

@Composable
fun CsMinuteStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange = 0..180,
    step: Int = 5,
    enabled: Boolean = true,
) {
    var showDialog by remember { mutableStateOf(false) }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CsSpacing.s),
    ) {
        IconButton(
            onClick = { onValueChange((value - step).coerceIn(range)) },
            enabled = enabled && value > range.first,
            modifier = Modifier.size(48.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Kurangi 5 menit")
        }
        Text(
            text = "$value m",
            style = CsType.bodyStrong,
            modifier = Modifier.width(58.dp).clickable(enabled = enabled) { showDialog = true },
            textAlign = TextAlign.Center,
        )
        IconButton(
            onClick = { onValueChange((value + step).coerceIn(range)) },
            enabled = enabled && value < range.last,
            modifier = Modifier.size(48.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Tambah 5 menit")
        }
    }
    if (showDialog) {
        var input by remember { mutableStateOf(value.toString()) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Isi menit", style = CsType.title) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit).take(3) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    input.toIntOrNull()?.let { onValueChange(it.coerceIn(range)) }
                    showDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } },
        )
    }
}

@Composable
fun CsModeToggle(
    trial: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CsShape.segmented)
            .background(CsColors.Kertas)
            .border(1.dp, MaterialTheme.colorScheme.outline, CsShape.segmented)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        listOf(false to "Manual", true to "Uji").forEach { (isTrial, label) ->
            val selected = trial == isTrial
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(CsShape.chip)
                    .background(if (selected) CsColors.Subuh else Color.Transparent)
                    .clickable { onSelect(isTrial) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = CsType.caption,
                    color = if (selected) Color.White else CsColors.Tinta2,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun CsStepProgress(total: Int = 6, current: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(if (index <= current) CsColors.Subuh else CsColors.Garis),
            )
        }
    }
}

@Composable
fun CsAccuracyChip(estimate: Estimate, modifier: Modifier = Modifier) {
    val (label, bg, fg) = when (estimate.source) {
        EstimateSource.MANUAL -> Triple("Manual", Color.White, CsColors.Tinta2)
        EstimateSource.NOT_TESTED -> Triple("Belum diuji", CsColors.UjiBg, CsColors.Uji)
        EstimateSource.TRIAL_ROUGH -> Triple("Uji ${estimate.trialCount}/3", CsColors.UjiBg, CsColors.Uji)
        EstimateSource.TRIAL_ACCURATE -> Triple("Akurat, ${estimate.trialCount} data", CsColors.TepatBg, CsColors.Tepat)
        EstimateSource.ROUTE_BASELINE -> Triple("Estimasi rute", CsColors.UjiBg, CsColors.Uji)
        EstimateSource.ROUTE_HISTORICAL -> Triple("Riwayat rute (${estimate.trialCount})", CsColors.TepatBg, CsColors.Tepat)
    }
    Surface(
        modifier = modifier,
        shape = CsShape.chip,
        color = bg,
        border = if (estimate.source == EstimateSource.MANUAL) BorderStroke(1.dp, CsColors.Garis) else null,
    ) {
        Text(
            text = label,
            style = CsType.caption,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun CsTrialDots(count: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (index < count) CsColors.Tepat else CsColors.Garis),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text("$count/3 uji", style = CsType.caption, color = CsColors.Tinta2)
    }
}

@Composable
fun CsInsightCard(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(Color.White)
            .border(1.dp, CsColors.Garis, CsShape.card),
    ) {
        Box(Modifier.width(4.dp).height(intrinsicHeightPlaceholder()).background(CsColors.Pagi))
        Text(text, style = CsType.body, color = CsColors.Tinta, modifier = Modifier.padding(14.dp))
    }
}

@Composable
private fun intrinsicHeightPlaceholder() = 64.dp

enum class BannerType { WARNING, INFO }

@Composable
fun CsBanner(
    message: String,
    modifier: Modifier = Modifier,
    type: BannerType = BannerType.WARNING,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val bg = if (type == BannerType.WARNING) CsColors.TelatBg else CsColors.UjiBg
    val fg = if (type == BannerType.WARNING) CsColors.Telat else CsColors.Uji
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, style = CsType.body, color = fg, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = CsType.bodyStrong, color = fg)
            }
        }
    }
}

@Composable
fun CsClassCard(
    session: ClassSession,
    isFirst: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CsShape.card)
            .background(Color.White)
            .border(if (isFirst) 2.dp else 1.dp, if (isFirst) CsColors.Subuh else CsColors.Garis, CsShape.card)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(76.dp)) {
            Text(session.start.asUserClock(), style = CsType.heading, color = CsColors.Tinta)
            Text(session.end.asUserClock(), style = CsType.caption, color = CsColors.Tinta2)
        }
        Column(Modifier.weight(1f)) {
            Text(session.courseName, style = CsType.bodyStrong, color = CsColors.Tinta)
            Text(session.room ?: "Ruang belum diisi", style = CsType.caption, color = CsColors.Tinta2)
            if (isFirst) {
                Text(
                    "Kelas pertama, dasar alarm hari ini",
                    style = CsType.caption,
                    color = CsColors.Subuh,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
fun CsEmptyState(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = CsSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, style = CsType.body, color = CsColors.Tinta2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(CsSpacing.m))
        OutlinedButton(onClick = onAction, shape = CsShape.button) {
            Text(actionLabel, style = CsType.bodyStrong, color = CsColors.Subuh)
        }
    }
}

@Composable
fun CsSkyPlan(
    plan: DayPlan,
    now: LocalTime? = null,
    modifier: Modifier = Modifier,
) {
    val bands = listOf(
        SkyBand("Bangun", plan.wakeAt.toLocalTime(), CsColors.Malam, Color.White, "", true),
        SkyBand("Mulai siap", plan.prepStartAt.toLocalTime(), CsColors.Malam2, Color.White, "${plan.prepMinutes} mnt persiapan", false),
        SkyBand("Berangkat", plan.departAt.toLocalTime(), CsColors.Subuh, Color.White, "${plan.commuteMinutes} mnt perjalanan", false),
        SkyBand("Tiba", plan.arriveAt.toLocalTime(), CsColors.Pagi, CsColors.Tinta, "", false),
        SkyBand("Kelas", plan.classAt.toLocalTime(), CsColors.Terang, CsColors.Tinta, plan.firstClass.courseName, false),
    )
    Column(modifier = modifier.fillMaxWidth().clip(CsShape.band)) {
        bands.forEach { band ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(band.background)
                    .padding(horizontal = 16.dp, vertical = if (band.lead) 14.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    band.time.asUserClock(),
                    style = if (band.lead) CsType.timeBandLead else CsType.timeBand,
                    color = band.textColor,
                    modifier = Modifier.width(126.dp),
                )
                Text(
                    band.label,
                    style = if (band.lead) CsType.bodyStrong else CsType.body,
                    color = band.textColor,
                    modifier = Modifier.weight(1f),
                )
                if (band.note.isNotEmpty()) {
                    Text(band.note, style = CsType.caption, color = band.textColor.copy(alpha = 0.8f))
                }
            }
        }
    }

    if (now != null && !now.isBefore(plan.wakeAt.toLocalTime()) && !now.isAfter(plan.classAt.toLocalTime())) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(16.dp).height(2.dp).background(CsColors.Pagi))
            Surface(color = CsColors.Pagi, shape = CsShape.chip) {
                Text(
                    "sekarang ${now.asUserClock()}",
                    style = CsType.caption,
                    color = CsColors.Tinta,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsTimePickerField(
    label: String,
    time: LocalTime,
    onTimeSelected: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(label, style = CsType.caption, color = CsColors.Tinta2)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(CsShape.button)
                .background(Color.White)
                .border(
                    1.dp,
                    if (error != null) CsColors.Telat else MaterialTheme.colorScheme.outline,
                    CsShape.button,
                )
                .clickable { showDialog = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(time.asUserClock(), style = CsType.bodyStrong, color = CsColors.Tinta)
            Icon(Icons.Rounded.AccessTime, contentDescription = label, tint = CsColors.Subuh)
        }
        if (error != null) {
            Text(error, style = CsType.caption, color = CsColors.Telat, modifier = Modifier.padding(top = 4.dp))
        }
    }

    if (showDialog) {
        CsTimePickerDialog(
            title = label,
            initialTime = time,
            onDismiss = { showDialog = false },
            onConfirm = { picked ->
                onTimeSelected(picked)
                showDialog = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsTimePickerDialog(
    title: String,
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val is24Hour = LocalUse24HourFormat.current
    val pickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = is24Hour,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = CsType.title) },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) }) {
                Text("Pilih")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

private data class SkyBand(
    val label: String,
    val time: LocalTime,
    val background: Color,
    val textColor: Color,
    val note: String,
    val lead: Boolean,
)

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun ComponentsPreview() {
    CsTheme {
        Surface(color = CsColors.Kertas) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CsPrimaryButton("Mulai uji pagi", {})
                CsSecondaryButton("Kembali", {})
                CsMinuteStepper(20, {})
                CsModeToggle(trial = true, onSelect = {})
                CsStepProgress(current = 2)
                CsAccuracyChip(Estimate(23, EstimateSource.TRIAL_ACCURATE, 3))
                CsTrialDots(2)
                CsInsightCard("Mandi kamu rata-rata 23 menit. Sudah kami pakai.")
                CsBanner("Alarm bisa telat karena izin belum diberikan.", actionLabel = "Izinkan", onAction = {})
                CsClassCard(
                    ClassSession(1, "Struktur Data", DayOfWeek.MONDAY, LocalTime.parse("07:00"), LocalTime.parse("09:30"), "C-204"),
                    isFirst = true,
                )
                CsEmptyState("Belum ada kelas hari Senin.", "Tambah kelas", {})
                CsSkyPlan(
                    DayPlan(
                        date = LocalDate.now(),
                        firstClass = ClassSession(1, "Struktur Data", DayOfWeek.MONDAY, LocalTime.parse("07:00"), LocalTime.parse("09:30"), "C-204"),
                        wakeAt = LocalDateTime.now().withHour(5).withMinute(35),
                        prepStartAt = LocalDateTime.now().withHour(5).withMinute(40),
                        departAt = LocalDateTime.now().withHour(6).withMinute(25),
                        arriveAt = LocalDateTime.now().withHour(6).withMinute(50),
                        classAt = LocalDateTime.now().withHour(7).withMinute(0),
                        prepMinutes = 45,
                        commuteMinutes = 25,
                        tooEarly = false,
                    ),
                    now = LocalTime.parse("06:00"),
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 900)
@Composable
private fun ComponentsLargeFontPreview() {
    ComponentsPreview()
}
