package id.campusmart.app.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class TimeFormatMode(val storageValue: String, val label: String) {
    SYSTEM("system", "Ikuti sistem"),
    H24("24h", "24 jam"),
    H12("12h", "12 jam (AM/PM)"),
    ;

    companion object {
        fun fromStorage(value: String?): TimeFormatMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

val LocalUse24HourFormat = compositionLocalOf { true }

object ClockFormatter {
    private val localeId = Locale.forLanguageTag("id-ID")
    private val formatter24 = DateTimeFormatter.ofPattern("HH:mm", localeId)
    private val formatter12 = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun format(time: LocalTime, use24Hour: Boolean = true): String =
        time.format(if (use24Hour) formatter24 else formatter12)

    fun formatApi24(time: LocalTime): String = time.format(formatter24)

    fun resolveUse24Hour(mode: TimeFormatMode, systemIs24Hour: Boolean): Boolean = when (mode) {
        TimeFormatMode.SYSTEM -> systemIs24Hour
        TimeFormatMode.H24 -> true
        TimeFormatMode.H12 -> false
    }
}

fun LocalTime.asClock(use24Hour: Boolean = true): String = ClockFormatter.format(this, use24Hour)

@Composable
fun LocalTime.asUserClock(): String = ClockFormatter.format(this, LocalUse24HourFormat.current)

fun LocalDate.asShortDate(): String = format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("id-ID")))

fun dayName(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Senin"
    DayOfWeek.TUESDAY -> "Selasa"
    DayOfWeek.WEDNESDAY -> "Rabu"
    DayOfWeek.THURSDAY -> "Kamis"
    DayOfWeek.FRIDAY -> "Jumat"
    DayOfWeek.SATURDAY -> "Sabtu"
    DayOfWeek.SUNDAY -> "Minggu"
}

val isoDays = DayOfWeek.entries
