package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.repository.ExperimentRepository

class DeleteExperimentUseCase(
    private val repository: ExperimentRepository
) {
    suspend operator fun invoke(id: Int) {
        repository.deleteExperiment(id)
    }
}
