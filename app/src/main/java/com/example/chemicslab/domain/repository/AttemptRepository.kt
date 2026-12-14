package com.example.chemicslab.domain.repository

import com.example.chemicslab.domain.model.ExperimentAttempt
import kotlinx.coroutines.flow.Flow

interface AttemptRepository {
    fun observeAttempts(): Flow<List<ExperimentAttempt>>
    fun observeAttempt(id: Int): Flow<ExperimentAttempt?>
    suspend fun saveAttempt(attempt: ExperimentAttempt): Int
}
