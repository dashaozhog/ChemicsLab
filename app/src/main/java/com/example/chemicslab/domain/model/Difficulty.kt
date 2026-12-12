package com.example.chemicslab.domain.model

/** Declaration order matters: EASY < MEDIUM < HARD. The use case sorts by this order. */
enum class Difficulty(val label: String) { EASY("Easy"), MEDIUM("Medium"), HARD("Hard") }
