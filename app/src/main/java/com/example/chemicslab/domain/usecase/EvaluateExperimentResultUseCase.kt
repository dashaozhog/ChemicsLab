package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.simulation.EvaluationResult
import com.example.chemicslab.domain.simulation.ExperimentEngine
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.SimulationState

class EvaluateExperimentResultUseCase {
    operator fun <S : SimulationState, A : LabAction> invoke(
        engine: ExperimentEngine<S, A>,
        state: S,
    ): EvaluationResult = engine.evaluate(state)
}
