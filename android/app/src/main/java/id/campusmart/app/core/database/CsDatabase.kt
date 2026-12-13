package id.campusmart.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.ActiveTimerEntity
import id.campusmart.app.core.database.entity.ClassSessionEntity
import id.campusmart.app.core.database.entity.CommuteOptionEntity
import id.campusmart.app.core.database.entity.MorningHabitEntity
import id.campusmart.app.core.database.entity.PlaceEntity
import id.campusmart.app.core.database.entity.RouteEstimateEntity
import id.campusmart.app.core.database.entity.RoutineActivityEntity
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.database.entity.SkipDateEntity
import id.campusmart.app.core.database.entity.TrialEntity
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.database.entity.WakeupFeedbackEntity

@Database(
    entities = [
        UserEntity::class,
        PlaceEntity::class,
        ClassSessionEntity::class,
        RoutineActivityEntity::class,
        CommuteOptionEntity::class,
        TrialEntity::class,
        SettingsEntity::class,
        SkipDateEntity::class,
        ActiveTimerEntity::class,
        MorningHabitEntity::class,
        WakeupFeedbackEntity::class,
        RouteEstimateEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class CsDatabase : RoomDatabase() {
    abstract fun dao(): CsDao

    companion object {
        val MIGRATION_1_2_STATEMENTS: List<String> = listOf(
            "ALTER TABLE `user` ADD COLUMN `universityId` INTEGER DEFAULT NULL",
            "ALTER TABLE `places` ADD COLUMN `lat` REAL DEFAULT NULL",
            "ALTER TABLE `places` ADD COLUMN `lng` REAL DEFAULT NULL",
            "ALTER TABLE `places` ADD COLUMN `coordinateSource` TEXT DEFAULT NULL",
            "ALTER TABLE `places` ADD COLUMN `universityId` INTEGER DEFAULT NULL",
            "ALTER TABLE `places` ADD COLUMN `universityCampusId` INTEGER DEFAULT NULL",
            """
            CREATE TABLE IF NOT EXISTS `morning_habits` (
                `id` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `isActive` INTEGER NOT NULL,
                `completedToday` INTEGER NOT NULL,
                `snapshotDate` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS `wakeup_feedbacks` (
                `feedbackDate` TEXT NOT NULL,
                `plannedWakeAt` TEXT NOT NULL,
                `actualWakeAt` TEXT NOT NULL,
                `delayMinutes` INTEGER NOT NULL,
                `note` TEXT,
                PRIMARY KEY(`feedbackDate`)
            )
            """.trimIndent(),
        )

        val MIGRATION_2_3_STATEMENTS: List<String> = listOf(
            "ALTER TABLE `settings` ADD COLUMN `routeHistoryOptIn` INTEGER NOT NULL DEFAULT 0",
            """
            CREATE TABLE IF NOT EXISTS `route_estimates` (
                `transportMode` TEXT NOT NULL,
                `costingProfile` TEXT NOT NULL,
                `routeFingerprint` TEXT NOT NULL,
                `originLat` REAL NOT NULL,
                `originLng` REAL NOT NULL,
                `destLat` REAL NOT NULL,
                `destLng` REAL NOT NULL,
                `distanceMeters` INTEGER NOT NULL,
                `durationSeconds` INTEGER NOT NULL,
                `baselineDurationSeconds` INTEGER NOT NULL,
                `historicalMedianSeconds` INTEGER,
                `historicalP80Seconds` INTEGER,
                `estimateSource` TEXT NOT NULL,
                `sampleCount` INTEGER NOT NULL,
                `computedAtMs` INTEGER NOT NULL,
                `expiresAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`transportMode`)
            )
            """.trimIndent(),
        )

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2_STATEMENTS.forEach { sql -> db.execSQL(sql) }
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_STATEMENTS.forEach { sql -> db.execSQL(sql) }
            }
        }

        fun build(context: Context): CsDatabase =
            Room.databaseBuilder(context, CsDatabase::class.java, "campusmart.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
