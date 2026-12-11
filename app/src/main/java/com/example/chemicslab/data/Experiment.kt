package com.example.chemicslab.data

// Adapt to the entity class from lab No. 1 if yours differs (field names are used in screens below).
enum class Subject(val label: String) { CHEMISTRY("Chemistry"), PHYSICS("Physics") }

enum class Difficulty(val label: String) { EASY("Easy"), MEDIUM("Medium"), HARD("Hard") }

data class Experiment(
    val id: Int,
    val title: String,
    val subject: Subject,
    val grade: Int,
    val durationMinutes: Int,
    val difficulty: Difficulty,
    val description: String,
    val equipment: List<String>,
    val safetyNote: String
)
