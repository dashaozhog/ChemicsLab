package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.ExperimentDao
import com.example.chemicslab.data.local.ExperimentEntity
import com.example.chemicslab.data.local.SyncStatus
import com.example.chemicslab.data.local.UserFavoriteDao
import com.example.chemicslab.data.local.UserFavoriteEntity
import com.example.chemicslab.data.mapper.toDomain
import com.example.chemicslab.data.mapper.toDto
import com.example.chemicslab.data.mapper.toEntity
import com.example.chemicslab.data.mapper.uuidToStableInt
import com.example.chemicslab.data.remote.ExperimentRemoteDataSource
import com.example.chemicslab.data.remote.safeCall
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Offline-first implementation of [ExperimentRepository] backed by Room as the single source of truth
 * and [ExperimentRemoteDataSource] for network synchronization.
 * User-created experiments and favorites are scoped per active user account.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstExperimentRepository(
    private val dao: ExperimentDao,
    private val remote: ExperimentRemoteDataSource,
    private val scheduleSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val observeCurrentUserId: Flow<String?> = flowOf(null),
    private val getCurrentUserId: suspend () -> String? = { null },
    private val favoriteDao: UserFavoriteDao? = null,
) : ExperimentRepository {

    private fun observeFavoriteIdSet(): Flow<Set<Int>?> =
        if (favoriteDao == null) {
            flowOf(null)
        } else {
            observeCurrentUserId.flatMapLatest { userId ->
                favoriteDao.observeFavoriteIds(userId ?: "").map { it.toSet() }
            }
        }

    override fun observeExperiments(): Flow<List<Experiment>> = channelFlow {
        val refreshResult = MutableStateFlow<Result<Unit>?>(null) // null – оновлення триває
        launch { refreshResult.value = refresh() }

        combine(
            dao.observeAll(),
            observeCurrentUserId,
            observeFavoriteIdSet(),
            refreshResult,
        ) { entities, activeUserId, favIds, result ->
            val visible = entities.filter { entity ->
                entity.ownerUserId == null || entity.ownerUserId == (activeUserId ?: "")
            }
            when {
                visible.isNotEmpty() -> visible.map { entity ->
                    val domain = entity.toDomain()
                    if (favIds != null) domain.copy(isFavorite = entity.id in favIds) else domain
                }
                entities.isNotEmpty() -> emptyList()
                result == null -> null // чекаємо мережу (Loading)
                result.isFailure -> throw checkNotNull(result.exceptionOrNull())
                else -> emptyList()
            }
        }.filterNotNull().collect { send(it) }
    }

    override fun observeExperiment(id: Int): Flow<Experiment?> =
        combine(dao.observeById(id), observeFavoriteIdSet()) { entity, favIds ->
            entity?.toDomain()?.let { domain ->
                if (favIds != null) domain.copy(isFavorite = domain.id in favIds) else domain
            }
        }

    override suspend fun addExperiment(experiment: Experiment) {
        val now = clock()
        val remoteId = UUID.randomUUID().toString()
        val resolvedId = if (experiment.id == 0) {
            uuidToStableInt(remoteId)
        } else {
            experiment.id
        }
        val ownerId = getCurrentUserId()
        val entity = experiment.copy(id = resolvedId).toEntity(
            status = SyncStatus.PENDING,
            updatedAt = now,
            remoteId = remoteId,
            ownerUserId = ownerId,
        )
        dao.upsert(entity) // спочатку локально – UI оновлюється одразу
        pushOrSchedule(entity)
    }

    override suspend fun setFavorite(id: Int, favorite: Boolean) {
        if (favoriteDao != null) {
            val userId = getCurrentUserId() ?: ""
            if (favorite) {
                favoriteDao.addFavorite(UserFavoriteEntity(userId = userId, experimentId = id))
            } else {
                favoriteDao.removeFavorite(userId = userId, experimentId = id)
            }
            return
        }
        val current = dao.getById(id) ?: return
        val updated = current.copy(
            isFavorite = favorite,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(updated)
        pushOrSchedule(updated)
    }

    override suspend fun deleteExperiment(id: Int) {
        val current = dao.getById(id) ?: return
        dao.deleteById(id)
        safeCall { remote.deleteExperiment(current.remoteId) }
    }

    suspend fun refresh(): Result<Unit> = safeCall {
        pushAllPending() // спочатку віддати, потім забрати
        val pendingRemoteIds = dao.getPending().map { it.remoteId }.toSet()
        val pendingIds = dao.getPending().map { it.id }.toSet()
        val remoteDtos = remote.fetchExperiments()
            .filterNot { it.id in pendingRemoteIds || uuidToStableInt(it.id) in pendingIds }
        val entities = remoteDtos.map { dto ->
            val existing = dao.getByRemoteId(dto.id) ?: dao.getById(uuidToStableInt(dto.id))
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
