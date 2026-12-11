package id.campusmart.app.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("id-ID"))

fun LocalTime.asClock(): String = format(timeFormatter)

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
