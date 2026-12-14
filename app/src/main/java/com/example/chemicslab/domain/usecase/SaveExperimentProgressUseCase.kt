package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.repository.AttemptRepository

class SaveExperimentProgressUseCase(
    private val attemptRepository: AttemptRepository,
) {
    suspend operator fun invoke(attempt: ExperimentAttempt): Int =
        attemptRepository.saveAttempt(attempt)
}
