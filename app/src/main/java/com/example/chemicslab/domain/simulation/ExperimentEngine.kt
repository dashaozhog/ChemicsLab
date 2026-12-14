package com.example.chemicslab.domain.simulation

import com.example.chemicslab.domain.model.Measurement

/**
 * Pure-Kotlin contract for interactive virtual lab simulation engines.
 */
interface ExperimentEngine<S : SimulationState, A : LabAction> {
    fun initialState(experimentId: Int): S
    fun reduce(state: S, action: A): S
    fun evaluate(state: S): EvaluationResult
}

sealed interface SimulationState {
    val experimentId: Int
    val stepInstruction: String
    val safetyWarning: String?
    val isCompleted: Boolean
    val measurements: List<Measurement>
}

sealed interface LabAction

data class EvaluationResult(
    val score: Int,
    val accuracyPercent: Double,
    val summary: String,
)
