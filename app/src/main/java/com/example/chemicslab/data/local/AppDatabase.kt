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
    entities = [
        ExperimentEntity::class,
        AttemptEntity::class,
        UserEntity::class,
        ClassEntity::class,
        ClassMembershipEntity::class,
        ClassTaskEntity::class,
        TaskCompletionEntity::class,
        UserFavoriteEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(ExperimentConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun experimentDao(): ExperimentDao
    abstract fun attemptDao(): AttemptDao
    abstract fun userDao(): UserDao
    abstract fun classDao(): ClassDao
    abstract fun userFavoriteDao(): UserFavoriteDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users` (
                        `id` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_username` ON `users` (`username`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `classes` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `joinCode` TEXT NOT NULL,
                        `creatorId` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_classes_joinCode` ON `classes` (`joinCode`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `class_memberships` (
                        `classId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `joinedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`classId`, `userId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `class_tasks` (
                        `id` TEXT NOT NULL,
                        `classId` TEXT NOT NULL,
                        `experimentId` INTEGER NOT NULL,
                        `experimentTitle` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `instructions` TEXT NOT NULL,
                        `targetScore` INTEGER,
                        `createdByUserId` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_completions` (
                        `taskId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `accuracyPercent` REAL NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`taskId`, `userId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `attempts` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `experiments` ADD COLUMN `ownerUserId` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_favorites` (
                        `userId` TEXT NOT NULL,
                        `experimentId` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`, `experimentId`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
