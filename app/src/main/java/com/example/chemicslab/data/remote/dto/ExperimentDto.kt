package com.example.chemicslab.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Network DTO matching the Supabase `experiments` table row format (snake_case).
 */
@Serializable
data class ExperimentDto(
    val id: String,
    @SerialName("template_id") val templateId: String? = null,
    val title: String? = null,
    val subject: String? = null,
    @SerialName("grade_min") val gradeMin: Int? = null,
    @SerialName("grade_max") val gradeMax: Int? = null,
    val difficulty: String? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val description: String? = null,
    @SerialName("safety_note") val safetyNote: String? = null,
    @SerialName("is_published") val isPublished: Boolean? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)
