package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.sampleItems
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import java.io.IOException

/** In-memory repository acting as a single source of truth. Replaced by Room in lab No. 5. */
class InMemoryExperimentRepository(
    initialItems: List<Experiment> = sampleItems
) : ExperimentRepository {

    private val items = MutableStateFlow(initialItems)
    private val shouldFail = false // тимчасово змініть на true для перевірки стану помилки

    override fun observeExperiments(): Flow<List<Experiment>> = items.onStart {
        delay(500)
        if (shouldFail) throw IOException("Не вдалося завантажити дані")
    }

    override fun observeExperiment(id: Int): Flow<Experiment?> =
        items.map { list -> list.find { it.id == id } }

    override suspend fun addExperiment(experiment: Experiment) {
        delay(300)
        val newId = (items.value.maxOfOrNull { it.id } ?: 0) + 1
        items.update { it + experiment.copy(id = newId) }
    }

    override suspend fun setFavorite(id: Int, favorite: Boolean) {
        items.update { list ->
            list.map { if (it.id == id) it.copy(isFavorite = favorite) else it }
        }
    }

    override suspend fun deleteExperiment(id: Int) {
        items.update { list -> list.filterNot { it.id == id } }
    }
}
