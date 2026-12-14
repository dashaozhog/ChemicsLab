package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.repository.AttemptRepository
import kotlinx.coroutines.flow.Flow

class ObserveAttemptsUseCase(
    private val attemptRepository: AttemptRepository,
) {
    operator fun invoke(): Flow<List<ExperimentAttempt>> = attemptRepository.observeAttempts()
}
