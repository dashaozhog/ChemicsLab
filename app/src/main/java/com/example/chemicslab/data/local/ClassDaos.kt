package com.example.chemicslab.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun findByUsername(username: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity)

    @Upsert
    suspend fun upsert(user: UserEntity)

    @Upsert
    suspend fun upsertAll(users: List<UserEntity>)
}

@Dao
interface ClassDao {
    @Query(
        """
        SELECT c.* FROM classes c
        INNER JOIN class_memberships m ON c.id = m.classId
        WHERE m.userId = :userId
        ORDER BY m.joinedAtMillis DESC
        """
    )
    fun observeClassesForUser(userId: String): Flow<List<ClassEntity>>

    @Query(
        """
        SELECT t.* FROM class_tasks t
        INNER JOIN class_memberships m ON t.classId = m.classId
        WHERE m.userId = :userId
        ORDER BY t.createdAtMillis DESC
        """
    )
    fun observeTasksForUserClasses(userId: String): Flow<List<ClassTaskEntity>>

    @Query("SELECT * FROM task_completions WHERE userId = :userId ORDER BY completedAtMillis DESC")
    fun observeCompletionsForUser(userId: String): Flow<List<TaskCompletionEntity>>

    @Query(
        """
        SELECT
            t.classId AS classId,
            tc.taskId AS taskId,
            t.experimentId AS experimentId,
            t.experimentTitle AS experimentTitle,
            t.title AS taskTitle,
            tc.userId AS userId,
            u.username AS username,
            tc.score AS score,
            tc.accuracyPercent AS accuracyPercent,
            tc.completedAtMillis AS completedAtMillis
        FROM task_completions tc
        INNER JOIN class_tasks t ON t.id = tc.taskId
        INNER JOIN users u ON u.id = tc.userId
        INNER JOIN class_memberships m ON m.classId = t.classId
        WHERE m.userId = :userId
        ORDER BY tc.completedAtMillis DESC
        """
    )
    fun observeSubmissionsForUserClasses(userId: String): Flow<List<ClassSubmissionRow>>

    @Query("SELECT * FROM classes WHERE UPPER(joinCode) = UPPER(:joinCode) LIMIT 1")
    suspend fun findClassByCode(joinCode: String): ClassEntity?

    @Query("SELECT * FROM classes WHERE id = :classId LIMIT 1")
    suspend fun getClassById(classId: String): ClassEntity?

    @Query("SELECT COUNT(*) FROM class_memberships WHERE classId = :classId AND userId = :userId")
    suspend fun membershipCount(classId: String, userId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertClass(entity: ClassEntity)

    @Upsert
    suspend fun upsertClasses(entities: List<ClassEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMembership(entity: ClassMembershipEntity)

    @Upsert
    suspend fun upsertMemberships(entities: List<ClassMembershipEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTask(entity: ClassTaskEntity)

    @Upsert
    suspend fun upsertTasks(entities: List<ClassTaskEntity>)

    @Upsert
    suspend fun upsertCompletions(entities: List<TaskCompletionEntity>)

    @Query("SELECT * FROM class_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): ClassTaskEntity?

    @Query(
        """
        SELECT t.* FROM class_tasks t
        INNER JOIN class_memberships m ON t.classId = m.classId
        LEFT JOIN task_completions tc ON tc.taskId = t.id AND tc.userId = :userId
        WHERE m.userId = :userId AND t.experimentId = :experimentId AND tc.taskId IS NULL
        """
    )
    suspend fun getPendingTasksForExperiment(userId: String, experimentId: Int): List<ClassTaskEntity>

    @Upsert
    suspend fun upsertCompletion(entity: TaskCompletionEntity)
}

@Dao
interface UserFavoriteDao {
    @Query("SELECT experimentId FROM user_favorites WHERE userId = :userId")
    fun observeFavoriteIds(userId: String): Flow<List<Int>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(entity: UserFavoriteEntity)

    @Query("DELETE FROM user_favorites WHERE userId = :userId AND experimentId = :experimentId")
    suspend fun removeFavorite(userId: String, experimentId: Int)
}

data class ClassSubmissionRow(
    val classId: String,
    val taskId: String,
    val experimentId: Int,
    val experimentTitle: String,
    val taskTitle: String,
    val userId: String,
    val username: String,
    val score: Int,
    val accuracyPercent: Double,
    val completedAtMillis: Long,
)
