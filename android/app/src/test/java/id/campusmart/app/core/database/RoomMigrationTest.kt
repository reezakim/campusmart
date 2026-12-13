package id.campusmart.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class RoomMigrationTest {

    @Test
    fun `migration 1 to 2 preserves existing user places and classes while adding v2 columns and tables`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                // Exact v1 Room schema tables
                st.execute(
                    """
                    CREATE TABLE `user` (
                        `id` INTEGER NOT NULL,
                        `serverId` INTEGER NOT NULL,
                        `email` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `nickname` TEXT,
                        `avatarUrl` TEXT,
                        `timezone` TEXT NOT NULL,
                        `onboardingStep` TEXT NOT NULL,
                        `university` TEXT,
                        `faculty` TEXT,
                        `major` TEXT,
                        `semester` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE `places` (
                        `kind` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `building` TEXT,
                        PRIMARY KEY(`kind`)
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE `class_sessions` (
                        `id` INTEGER NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `room` TEXT,
                        `lecturer` TEXT,
                        `sks` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )

                // Seed v1 user data that MUST survive migration without destructive wipe
                st.execute(
                    "INSERT INTO `user` VALUES (1, 7, 'dina@example.com', 'Dina', 'Dina', NULL, 'Asia/Jakarta', 'done', 'UIN Bandung', NULL, 'Informatika', 4)",
                )
                st.execute(
                    "INSERT INTO `places` VALUES ('home', 'Kos', 'Jl. A.H. Nasution No. 1', NULL)",
                )
                st.execute(
                    "INSERT INTO `class_sessions` VALUES (10, 'Struktur Data', 1, '07:00', '09:30', 'C-204', NULL, 3)",
                )

                // Run exact Room MIGRATION_1_2 SQL statements
                CsDatabase.MIGRATION_1_2_STATEMENTS.forEach { sql -> st.execute(sql) }

                // Verify existing v1 rows survived and new nullable columns default to NULL
                st.executeQuery("SELECT email, university, universityId FROM `user` WHERE id = 1").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("dina@example.com", rs.getString("email"))
                    assertEquals("UIN Bandung", rs.getString("university"))
                    assertNull(rs.getObject("universityId"))
                }

                st.executeQuery("SELECT label, address, lat, lng, coordinateSource, universityId, universityCampusId FROM `places` WHERE kind = 'home'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Kos", rs.getString("label"))
                    assertNull(rs.getObject("lat"))
                    assertNull(rs.getObject("lng"))
                    assertNull(rs.getObject("coordinateSource"))
                    assertNull(rs.getObject("universityId"))
                    assertNull(rs.getObject("universityCampusId"))
                }

                st.executeQuery("SELECT courseName FROM `class_sessions` WHERE id = 10").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Struktur Data", rs.getString("courseName"))
                }

                // Verify new v2 writes work on migrated columns and tables
                st.execute(
                    "UPDATE `places` SET `lat` = -6.9312, `lng` = 107.7175, `coordinateSource` = 'manual_pin' WHERE `kind` = 'home'",
                )
                st.execute(
                    "INSERT INTO `morning_habits` VALUES (1, 'Minum air putih', 1, 1, 1, '2026-12-13')",
                )
                st.execute(
                    "INSERT INTO `wakeup_feedbacks` VALUES ('2026-12-13', '2026-12-12T22:00:00Z', '2026-12-12T22:05:00Z', 5, 'Aman')",
                )

                st.executeQuery("SELECT lat, lng, coordinateSource FROM `places` WHERE kind = 'home'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(-6.9312, rs.getDouble("lat"), 0.0001)
                    assertEquals(107.7175, rs.getDouble("lng"), 0.0001)
                    assertEquals("manual_pin", rs.getString("coordinateSource"))
                }
                st.executeQuery("SELECT COUNT(*) FROM `morning_habits`").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(1, rs.getInt(1))
                }
                st.executeQuery("SELECT delayMinutes FROM `wakeup_feedbacks` WHERE feedbackDate = '2026-12-13'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(5, rs.getInt(1))
                }
            }
        }
    }
}
