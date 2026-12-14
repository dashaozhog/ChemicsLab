package com.example.chemicslab.domain.model

// Pure Kotlin: no android.* and no Compose imports.
data class Experiment(
    val id: Int,
    val title: String,
    val subject: Subject,
    val grade: Int,
    val durationMinutes: Int,
    val difficulty: Difficulty,
    val description: String,
    val equipment: List<String>,
    val safetyNote: String,
    val isFavorite: Boolean = false,
    val simulationTemplate: SimulationTemplate = SimulationTemplate.TITRATION
)
