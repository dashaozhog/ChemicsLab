package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.ExperimentDao
import com.example.chemicslab.data.local.ExperimentEntity
import com.example.chemicslab.data.local.SyncStatus
import com.example.chemicslab.data.mapper.toDomain
import com.example.chemicslab.data.mapper.toDto
import com.example.chemicslab.data.mapper.toEntity
import com.example.chemicslab.data.mapper.uuidToStableInt
import com.example.chemicslab.data.remote.ExperimentRemoteDataSource
import com.example.chemicslab.data.remote.safeCall
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Offline-first implementation of [ExperimentRepository] backed by Room as the single source of truth
 * and [ExperimentRemoteDataSource] for network synchronization.
 */
class OfflineFirstExperimentRepository(
    private val dao: ExperimentDao,
    private val remote: ExperimentRemoteDataSource,
    private val scheduleSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) : ExperimentRepository {

    override fun observeExperiments(): Flow<List<Experiment>> = channelFlow {
        val refreshResult = MutableStateFlow<Result<Unit>?>(null) // null – оновлення триває
        launch { refreshResult.value = refresh() }

        combine(dao.observeAll(), refreshResult) { entities, result ->
            when {
                entities.isNotEmpty() -> entities.map { it.toDomain() } // кеш завжди в пріоритеті
                result == null -> null // чекаємо мережу (Loading)
                result.isFailure -> throw checkNotNull(result.exceptionOrNull())
                else -> emptyList()
            }
        }.filterNotNull().collect { send(it) }
    }

    override fun observeExperiment(id: Int): Flow<Experiment?> =
        dao.observeById(id).map { it?.toDomain() }

    override suspend fun addExperiment(experiment: Experiment) {
        val now = clock()
        val resolvedId = if (experiment.id == 0) {
            (now and 0x7fffffff).toInt().coerceAtLeast(1)
        } else {
            experiment.id
        }
        val entity = experiment.copy(id = resolvedId).toEntity(
            status = SyncStatus.PENDING,
            updatedAt = now,
            remoteId = UUID.randomUUID().toString(),
        )
        dao.upsert(entity) // спочатку локально – UI оновлюється одразу
        pushOrSchedule(entity)
    }

    override suspend fun setFavorite(id: Int, favorite: Boolean) {
        val current = dao.getById(id) ?: return
        val updated = current.copy(
            isFavorite = favorite,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(updated)
        pushOrSchedule(updated)
    }

    suspend fun refresh(): Result<Unit> = safeCall {
        pushAllPending() // спочатку віддати, потім забрати
        val pendingIds = dao.getPending().map { it.id }.toSet()
        val remoteDtos = remote.fetchExperiments()
            .filterNot { uuidToStableInt(it.id) in pendingIds }
        val entities = remoteDtos.map { dto ->
            val existing = dao.getById(uuidToStableInt(dto.id))
            dto.toEntity(existing = existing, updatedAt = clock())
        }
        dao.upsertAll(entities)
    }

    suspend fun syncPending(): Result<Unit> = safeCall { pushAllPending() }

    private suspend fun pushAllPending() {
        dao.getPending().forEach { entity ->
            remote.pushExperiment(entity.toDto())
            dao.markSynced(entity.id, entity.updatedAt)
        }
    }

    private suspend fun pushOrSchedule(entity: ExperimentEntity) {
        safeCall { remote.pushExperiment(entity.toDto()) }
            .onSuccess { dao.markSynced(entity.id, entity.updatedAt) }
            .onFailure { scheduleSync() } // зміна залишається в черзі PENDING
    }
}
