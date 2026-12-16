package com.example.chemicslab.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: String,
    val username: String,
    @SerialName("password_hash") val passwordHash: String,
    @SerialName("created_at_ms") val createdAtMillis: Long,
)

@Serializable
data class LabClassDto(
    val id: String,
    val name: String,
    val description: String = "",
    @SerialName("join_code") val joinCode: String,
    @SerialName("creator_id") val creatorId: String,
    @SerialName("created_at_ms") val createdAtMillis: Long,
)

@Serializable
data class ClassMembershipDto(
    @SerialName("class_id") val classId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("joined_at_ms") val joinedAtMillis: Long,
)

@Serializable
data class ClassTaskDto(
    val id: String,
    @SerialName("class_id") val classId: String,
    @SerialName("experiment_id") val experimentId: Int,
    @SerialName("experiment_title") val experimentTitle: String,
    val title: String,
    val instructions: String = "",
    @SerialName("target_score") val targetScore: Int? = null,
    @SerialName("created_by_user_id") val createdByUserId: String,
    @SerialName("created_at_ms") val createdAtMillis: Long,
)

@Serializable
data class TaskCompletionDto(
    @SerialName("task_id") val taskId: String,
    @SerialName("user_id") val userId: String,
    val score: Int,
    @SerialName("accuracy_percent") val accuracyPercent: Double,
    @SerialName("completed_at_ms") val completedAtMillis: Long,
)
