package id.campusmart.app.data

import id.campusmart.app.core.network.dto.ClassSessionDto
import id.campusmart.app.core.network.dto.PlaceDto
import id.campusmart.app.core.network.dto.ProfileDto
import id.campusmart.app.core.network.dto.RoutineActivityDto
import id.campusmart.app.core.network.dto.SettingsDto
import id.campusmart.app.core.network.dto.TrialDto
import id.campusmart.app.core.network.dto.UserDto
import id.campusmart.app.domain.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class MappersTest {
    @Test
    fun `user dto maps to entity`() {
        val entity = UserDto(id = 7, email = "a@b.c", name = "Dina", onboardingStep = "schedule").toEntity()
        assertEquals(7L, entity.serverId)
        assertEquals("schedule", entity.onboardingStep)
        assertEquals(1, entity.id)
    }

    @Test
    fun `class session maps times and iso day`() {
        val entity = ClassSessionDto(1, "Struktur Data", 1, "07:00", "09:30", "C-204", null, 3).toEntity()
        val domain = entity.toDomain()
        assertEquals(DayOfWeek.MONDAY, domain.day)
        assertEquals(LocalTime.parse("07:00"), domain.start)
        assertEquals(LocalTime.parse("09:30"), domain.end)
    }

    @Test
    fun `routine mode maps to enum`() {
        val dto = RoutineActivityDto("shower", "Mandi", "shower", "trial", 20, true, 1)
        val domain = dto.toEntity().toDomain()
        assertEquals(Mode.TRIAL, domain.mode)
        assertTrue(domain.enabled)
    }

    @Test
    fun `settings maps fields`() {
        val domain = SettingsDto(arriveEarlyMinutes = 12, trafficBufferMinutes = 3, wakeGraceMinutes = 4)
            .toEntity().toDomain()
        assertEquals(12, domain.arriveEarly)
        assertEquals(3, domain.trafficBuffer)
        assertEquals(4, domain.wakeGrace)
    }

    @Test
    fun `trial timestamps are epoch millis`() {
        val entity = TrialDto(
            "uuid", "activity", "shower",
            "2026-12-10T22:00:00Z", "2026-12-10T22:20:00Z", 1200, "kept",
        ).toEntity()
        assertEquals(1200L, entity.durationSeconds)
        assertTrue(entity.endedAt > entity.startedAt)
        assertTrue(entity.toDomain().kept)
    }

    @Test
    fun `user dto maps university id and place dto preserves coordinates and null fallback`() {
        val user = UserDto(
            id = 9,
            email = "b@c.d",
            name = "Budi",
            profile = ProfileDto(universityId = 4250L, university = "Universitas Teuku Umar", semester = 4),
        ).toEntity()
        assertEquals(4250L, user.universityId)
        assertEquals("Universitas Teuku Umar", user.university)

        val placeWithCoords = PlaceDto(
            id = 1,
            kind = "campus",
            label = "Kampus",
            address = "Jl. Kampus No. 1",
            building = "Gedung A",
            lat = -6.9312,
            lng = 107.7175,
            coordinateSource = "manual_pin",
            universityId = 4250L,
            universityCampusId = null,
        ).toEntity()
        assertEquals(-6.9312, placeWithCoords.lat!!, 0.00001)
        assertEquals(107.7175, placeWithCoords.lng!!, 0.00001)
        assertEquals("manual_pin", placeWithCoords.coordinateSource)
        assertEquals(4250L, placeWithCoords.universityId)
        assertNull(placeWithCoords.universityCampusId)

        val legacyPlace = PlaceDto(id = 2, kind = "home", label = "Kos", address = "Jl. Kos No. 2").toEntity()
        assertNull(legacyPlace.lat)
        assertNull(legacyPlace.lng)
        assertNull(legacyPlace.coordinateSource)
    }
}
