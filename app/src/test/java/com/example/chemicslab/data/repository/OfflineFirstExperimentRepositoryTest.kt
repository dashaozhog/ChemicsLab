package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.ExperimentDao
import com.example.chemicslab.data.local.ExperimentEntity
import com.example.chemicslab.data.local.SyncStatus
import com.example.chemicslab.data.remote.DataError
import com.example.chemicslab.data.remote.ExperimentRemoteDataSource
import com.example.chemicslab.data.remote.dto.ExperimentDto
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.Subject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeExperimentDao : ExperimentDao {
    private val rows = MutableStateFlow<Map<Int, ExperimentEntity>>(emptyMap())

    override fun observeAll(): Flow<List<ExperimentEntity>> =
        rows.map { it.values.sortedByDescending { entity -> entity.updatedAt } }

    override fun observeById(id: Int): Flow<ExperimentEntity?> =
        rows.map { it[id] }

    override suspend fun getById(id: Int): ExperimentEntity? = rows.value[id]

    override suspend fun getPending(): List<ExperimentEntity> =
        rows.value.values.filter { it.syncStatus == SyncStatus.PENDING }

    override suspend fun upsert(item: ExperimentEntity) {
        rows.update { it + (item.id to item) }
    }

    override suspend fun upsertAll(items: List<ExperimentEntity>) {
        rows.update { it + items.associateBy { entity -> entity.id } }
    }

    override suspend fun markSynced(id: Int, updatedAt: Long) {
        rows.update { map ->
            val current = map[id]
            if (current != null && current.updatedAt == updatedAt) {
                map + (id to current.copy(syncStatus = SyncStatus.SYNCED))
            } else {
                map
            }
        }
    }
}

class FakeExperimentRemoteDataSource : ExperimentRemoteDataSource {
    var shouldFail = false
    val items = mutableListOf<ExperimentDto>()

    override suspend fun fetchExperiments(): List<ExperimentDto> {
        if (shouldFail) throw DataError.NoConnection()
        return items.toList()
    }

    override suspend fun pushExperiment(item: ExperimentDto) {
        if (shouldFail) throw DataError.NoConnection()
        items.removeAll { it.id == item.id }
        items += item
    }
}

class OfflineFirstExperimentRepositoryTest {

    private val dao = FakeExperimentDao()
    private val remote = FakeExperimentRemoteDataSource()
    private var syncScheduled = false
    private val repository = OfflineFirstExperimentRepository(
        dao = dao,
        remote = remote,
        scheduleSync = { syncScheduled = true },
        clock = { 1_000L },
    )

    private fun sampleExperiment(id: Int = 1) = Experiment(
        id = id,
        title = "Титрування",
        subject = Subject.CHEMISTRY,
        grade = 10,
        durationMinutes = 30,
        difficulty = Difficulty.MEDIUM,
        description = "Визначення концентрації розчину.",
        equipment = listOf("Бюретка"),
        safetyNote = "Одягніть окуляри",
        isFavorite = false,
    )

    @Test
    fun `addExperiment without network keeps PENDING status and schedules sync`() = runTest {
        remote.shouldFail = true

        repository.addExperiment(sampleExperiment(id = 1))

        assertEquals(SyncStatus.PENDING, dao.getById(1)?.syncStatus)
        assertTrue(syncScheduled)
    }

    @Test
    fun `observeExperiments with empty cache without network emits NoConnection`() = runTest {
        remote.shouldFail = true

        val error = runCatching { repository.observeExperiments().first() }.exceptionOrNull()

        assertTrue(error is DataError.NoConnection)
    }

    @Test
    fun `observeExperiments with cached data without network still emits cached items`() = runTest {
        remote.shouldFail = true
        repository.addExperiment(sampleExperiment(id = 7))

        val items = repository.observeExperiments().first()

        assertEquals(1, items.size)
        assertEquals("Титрування", items.first().title)
    }

    @Test
    fun `setFavorite offline marks PENDING and syncPending marks SYNCED when online`() = runTest {
        remote.shouldFail = true
        repository.addExperiment(sampleExperiment(id = 3))

        repository.setFavorite(id = 3, favorite = true)
        assertEquals(true, dao.getById(3)?.isFavorite)
        assertEquals(SyncStatus.PENDING, dao.getById(3)?.syncStatus)

        remote.shouldFail = false
        val syncResult = repository.syncPending()
        assertTrue(syncResult.isSuccess)
        assertEquals(SyncStatus.SYNCED, dao.getById(3)?.syncStatus)
        assertEquals(1, remote.items.size)
    }
}
