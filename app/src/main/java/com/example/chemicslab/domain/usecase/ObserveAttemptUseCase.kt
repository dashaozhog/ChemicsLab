package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.repository.AttemptRepository
import kotlinx.coroutines.flow.Flow

class ObserveAttemptUseCase(
    private val attemptRepository: AttemptRepository,
) {
    operator fun invoke(id: Int): Flow<ExperimentAttempt?> = attemptRepository.observeAttempt(id)
}
