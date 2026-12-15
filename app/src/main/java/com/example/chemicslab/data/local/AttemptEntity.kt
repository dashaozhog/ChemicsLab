package com.example.chemicslab.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.model.Measurement
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MeasurementDto(
    val stepIndex: Int,
    val label: String,
    val xValue: Double,
    val yValue: Double,
)

@Entity(tableName = "attempts")
data class AttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: String = "",
    val experimentId: Int,
    val experimentTitle: String,
    val score: Int,
    val accuracyPercent: Double,
    val summary: String,
    val measurementsJson: String,
    val completedAtMillis: Long,
) {
    fun toDomain(): ExperimentAttempt {
        val decoded = if (measurementsJson.isBlank()) {
            emptyList()
        } else {
            Json.decodeFromString<List<MeasurementDto>>(measurementsJson).map {
                Measurement(
                    stepIndex = it.stepIndex,
                    label = it.label,
                    xValue = it.xValue,
                    yValue = it.yValue,
                )
            }
        }
        return ExperimentAttempt(
            id = id,
            experimentId = experimentId,
            experimentTitle = experimentTitle,
            score = score,
            accuracyPercent = accuracyPercent,
            summary = summary,
            measurements = decoded,
            completedAtMillis = completedAtMillis,
        )
    }

    companion object {
        fun fromDomain(attempt: ExperimentAttempt, userId: String = ""): AttemptEntity {
            val encoded = Json.encodeToString(
                attempt.measurements.map {
                    MeasurementDto(it.stepIndex, it.label, it.xValue, it.yValue)
                }
            )
            return AttemptEntity(
                id = attempt.id,
                userId = userId,
                experimentId = attempt.experimentId,
                experimentTitle = attempt.experimentTitle,
                score = attempt.score,
                accuracyPercent = attempt.accuracyPercent,
                summary = attempt.summary,
                measurementsJson = encoded,
                completedAtMillis = attempt.completedAtMillis,
            )
        }
    }
}
