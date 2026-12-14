package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.simulation.ExperimentEngine
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.SimulationState

class StartExperimentUseCase {
    operator fun <S : SimulationState, A : LabAction> invoke(
        engine: ExperimentEngine<S, A>,
        experimentId: Int,
    ): S = engine.initialState(experimentId)
}
