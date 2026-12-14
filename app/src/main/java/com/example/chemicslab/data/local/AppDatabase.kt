package com.example.chemicslab.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ExperimentConverters {
    @TypeConverter
    fun fromStringList(value: List<String>): String = Json.encodeToString(value)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else Json.decodeFromString(value)
}

@Database(
    entities = [ExperimentEntity::class, AttemptEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(ExperimentConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun experimentDao(): ExperimentDao
    abstract fun attemptDao(): AttemptDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attempts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `experimentId` INTEGER NOT NULL,
                        `experimentTitle` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `accuracyPercent` REAL NOT NULL,
                        `summary` TEXT NOT NULL,
                        `measurementsJson` TEXT NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
