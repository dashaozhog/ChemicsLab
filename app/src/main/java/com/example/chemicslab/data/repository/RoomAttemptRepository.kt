package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.AttemptDao
import com.example.chemicslab.data.local.AttemptEntity
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.repository.AttemptRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAttemptRepository(
    private val attemptDao: AttemptDao,
) : AttemptRepository {
    override fun observeAttempts(): Flow<List<ExperimentAttempt>> =
        attemptDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeAttempt(id: Int): Flow<ExperimentAttempt?> =
        attemptDao.observeById(id).map { it?.toDomain() }

    override suspend fun saveAttempt(attempt: ExperimentAttempt): Int =
        attemptDao.insert(AttemptEntity.fromDomain(attempt)).toInt()
}
