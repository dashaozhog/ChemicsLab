package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.flow.Flow

class ObserveExperimentUseCase(
    private val repository: ExperimentRepository
) {
    operator fun invoke(id: Int): Flow<Experiment?> = repository.observeExperiment(id)
}
