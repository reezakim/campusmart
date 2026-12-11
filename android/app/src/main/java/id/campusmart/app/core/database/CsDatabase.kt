package id.campusmart.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.ActiveTimerEntity
import id.campusmart.app.core.database.entity.ClassSessionEntity
import id.campusmart.app.core.database.entity.CommuteOptionEntity
import id.campusmart.app.core.database.entity.PlaceEntity
import id.campusmart.app.core.database.entity.RoutineActivityEntity
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.database.entity.SkipDateEntity
import id.campusmart.app.core.database.entity.TrialEntity
import id.campusmart.app.core.database.entity.UserEntity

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
    ],
    version = 1,
    exportSchema = false,
)
abstract class CsDatabase : RoomDatabase() {
    abstract fun dao(): CsDao

    companion object {
        fun build(context: Context): CsDatabase =
            Room.databaseBuilder(context, CsDatabase::class.java, "campusmart.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
