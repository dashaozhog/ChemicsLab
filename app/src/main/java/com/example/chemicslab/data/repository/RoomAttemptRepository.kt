package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.AttemptDao
import com.example.chemicslab.data.local.AttemptEntity
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.repository.AttemptRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class RoomAttemptRepository(
    private val attemptDao: AttemptDao,
    private val observeCurrentUserId: Flow<String?> = flowOf(null),
    private val getCurrentUserId: suspend () -> String? = { null },
) : AttemptRepository {
    override fun observeAttempts(): Flow<List<ExperimentAttempt>> =
        observeCurrentUserId.flatMapLatest { userId ->
            attemptDao.observeByUser(userId ?: "").map { list -> list.map { it.toDomain() } }
        }

    override fun observeAttempt(id: Int): Flow<ExperimentAttempt?> =
        attemptDao.observeById(id).map { it?.toDomain() }

    override suspend fun saveAttempt(attempt: ExperimentAttempt): Int {
        val userId = getCurrentUserId() ?: ""
        return attemptDao.insert(AttemptEntity.fromDomain(attempt, userId = userId)).toInt()
    }
}
