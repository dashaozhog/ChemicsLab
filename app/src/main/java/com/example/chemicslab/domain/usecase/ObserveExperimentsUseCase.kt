package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.flow.Flow

class ObserveExperimentsUseCase(
    private val repository: ExperimentRepository
) {
    operator fun invoke(): Flow<List<Experiment>> = repository.observeExperiments()
}
