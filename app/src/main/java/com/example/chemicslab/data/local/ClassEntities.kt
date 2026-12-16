package com.example.chemicslab.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.chemicslab.domain.model.ClassTask
import com.example.chemicslab.domain.model.LabClass
import com.example.chemicslab.domain.model.TaskCompletion
import com.example.chemicslab.domain.model.UserAccount

@Entity(
    tableName = "users",
    indices = [Index(value = ["username"], unique = true)],
)
data class UserEntity(
    @PrimaryKey val id: String,
    val username: String,
    val passwordHash: String,
    val createdAtMillis: Long,
) {
    fun toDomain() = UserAccount(id = id, username = username, createdAtMillis = createdAtMillis)
}

@Entity(
    tableName = "classes",
    indices = [Index(value = ["joinCode"], unique = true)],
)
data class ClassEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val joinCode: String,
    val creatorId: String,
    val createdAtMillis: Long,
) {
    fun toDomain() = LabClass(
        id = id,
        name = name,
        description = description,
        joinCode = joinCode,
        creatorId = creatorId,
        createdAtMillis = createdAtMillis,
    )

    companion object {
        fun fromDomain(c: LabClass) = ClassEntity(
            id = c.id,
            name = c.name,
            description = c.description,
            joinCode = c.joinCode,
            creatorId = c.creatorId,
            createdAtMillis = c.createdAtMillis,
        )
    }
}

@Entity(
    tableName = "class_memberships",
    primaryKeys = ["classId", "userId"],
)
data class ClassMembershipEntity(
    val classId: String,
    val userId: String,
    val joinedAtMillis: Long,
)

@Entity(tableName = "class_tasks")
data class ClassTaskEntity(
    @PrimaryKey val id: String,
    val classId: String,
    val experimentId: Int,
    val experimentTitle: String,
    val title: String,
    val instructions: String,
    val targetScore: Int?,
    val createdByUserId: String,
    val createdAtMillis: Long,
) {
    fun toDomain() = ClassTask(
        id = id,
        classId = classId,
        experimentId = experimentId,
        experimentTitle = experimentTitle,
        title = title,
        instructions = instructions,
        targetScore = targetScore,
        createdByUserId = createdByUserId,
        createdAtMillis = createdAtMillis,
    )

    companion object {
        fun fromDomain(t: ClassTask) = ClassTaskEntity(
            id = t.id,
            classId = t.classId,
            experimentId = t.experimentId,
            experimentTitle = t.experimentTitle,
            title = t.title,
            instructions = t.instructions,
            targetScore = t.targetScore,
            createdByUserId = t.createdByUserId,
            createdAtMillis = t.createdAtMillis,
        )
    }
}

@Entity(
    tableName = "task_completions",
    primaryKeys = ["taskId", "userId"],
)
data class TaskCompletionEntity(
    val taskId: String,
    val userId: String,
    val score: Int,
    val accuracyPercent: Double,
    val completedAtMillis: Long,
) {
    fun toDomain() = TaskCompletion(
        taskId = taskId,
        userId = userId,
        score = score,
        accuracyPercent = accuracyPercent,
        completedAtMillis = completedAtMillis,
    )

    companion object {
        fun fromDomain(c: TaskCompletion) = TaskCompletionEntity(
            taskId = c.taskId,
            userId = c.userId,
            score = c.score,
            accuracyPercent = c.accuracyPercent,
            completedAtMillis = c.completedAtMillis,
        )
    }
}

@Entity(
    tableName = "user_favorites",
    primaryKeys = ["userId", "experimentId"],
)
data class UserFavoriteEntity(
    val userId: String,
    val experimentId: Int,
)
