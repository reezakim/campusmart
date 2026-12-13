package id.campusmart.app.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

object WakeupFeedbackFormatter {
    fun formatDelta(delayMinutes: Int): String = when {
        delayMinutes == 0 -> "Tepat waktu"
        delayMinutes > 0 -> "Telat $delayMinutes menit dari alarm"
        else -> "Lebih cepat ${abs(delayMinutes)} menit dari alarm"
    }

    fun tomorrowInZone(zone: ZoneId, today: LocalDate = LocalDate.now(zone)): LocalDate =
        today.plusDays(1)
}
