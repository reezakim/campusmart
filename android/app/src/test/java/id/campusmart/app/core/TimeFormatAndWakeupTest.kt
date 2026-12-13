package id.campusmart.app.core

import id.campusmart.app.domain.WakeupFeedbackFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class TimeFormatAndWakeupTest {

    @Test
    fun `clock formatter handles 24h, 12h, system preference, and always keeps api 24h`() {
        val afternoon = LocalTime.of(14, 5)
        val morning = LocalTime.of(6, 30)

        assertEquals("14:05", ClockFormatter.format(afternoon, use24Hour = true))
        assertEquals("2:05 PM", ClockFormatter.format(afternoon, use24Hour = false))
        assertEquals("06:30", ClockFormatter.format(morning, use24Hour = true))
        assertEquals("6:30 AM", ClockFormatter.format(morning, use24Hour = false))
        assertEquals("14:05", ClockFormatter.formatApi24(afternoon))

        assertTrue(ClockFormatter.resolveUse24Hour(TimeFormatMode.H24, systemIs24Hour = false))
        assertFalse(ClockFormatter.resolveUse24Hour(TimeFormatMode.H12, systemIs24Hour = true))
        assertTrue(ClockFormatter.resolveUse24Hour(TimeFormatMode.SYSTEM, systemIs24Hour = true))
        assertFalse(ClockFormatter.resolveUse24Hour(TimeFormatMode.SYSTEM, systemIs24Hour = false))
    }

    @Test
    fun `wakeup feedback formatter and tomorrow calculation work across Indonesian timezones`() {
        assertEquals("Tepat waktu", WakeupFeedbackFormatter.formatDelta(0))
        assertEquals("Telat 12 menit dari alarm", WakeupFeedbackFormatter.formatDelta(12))
        assertEquals("Lebih cepat 5 menit dari alarm", WakeupFeedbackFormatter.formatDelta(-5))

        val endOfYear = LocalDate.of(2026, 12, 31)
        assertEquals(
            LocalDate.of(2027, 1, 1),
            WakeupFeedbackFormatter.tomorrowInZone(ZoneId.of("Asia/Jayapura"), today = endOfYear),
        )
        assertEquals(
            LocalDate.of(2026, 12, 14),
            WakeupFeedbackFormatter.tomorrowInZone(ZoneId.of("Asia/Makassar"), today = LocalDate.of(2026, 12, 13)),
        )
    }
}
