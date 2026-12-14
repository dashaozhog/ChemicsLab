package com.example.chemicslab.domain.model

// Pure Kotlin: no android.* and no Compose imports.

data class Measurement(
    val stepIndex: Int,
    val label: String,
    val xValue: Double,
    val yValue: Double,
)

data class ExperimentAttempt(
    val id: Int = 0,
    val experimentId: Int,
    val experimentTitle: String,
    val score: Int,
    val accuracyPercent: Double,
    val summary: String,
    val measurements: List<Measurement>,
    val completedAtMillis: Long,
)
