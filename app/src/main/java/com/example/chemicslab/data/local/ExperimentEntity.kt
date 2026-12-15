package com.example.chemicslab.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SyncStatus { SYNCED, PENDING }

/**
 * Room entity representing a cached experiment row with offline-first sync metadata.
 */
@Entity(tableName = "experiments")
data class ExperimentEntity(
    @PrimaryKey val id: Int,
    val remoteId: String,
    val templateId: String?,
    val title: String,
    val subject: String,
    val grade: Int,
    val durationMinutes: Int,
    val difficulty: String,
    val description: String,
    val equipment: List<String>,
    val safetyNote: String,
    val isFavorite: Boolean,
    val updatedAt: Long,
    val syncStatus: SyncStatus,
    val ownerUserId: String? = null,
)
