package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeExperimentRepository(
    var experiments: List<Experiment> = emptyList()
) : ExperimentRepository {

    val saved = mutableListOf<Experiment>()

    override fun observeExperiments(): Flow<List<Experiment>> = flowOf(experiments + saved)

    override fun observeExperiment(id: Int): Flow<Experiment?> =
        flowOf((experiments + saved).find { it.id == id })

    override suspend fun addExperiment(experiment: Experiment) {
        saved.add(experiment)
    }

    override suspend fun setFavorite(id: Int, favorite: Boolean) {
        experiments = experiments.map {
            if (it.id == id) it.copy(isFavorite = favorite) else it
        }
    }

    override suspend fun deleteExperiment(id: Int) {
        experiments = experiments.filterNot { it.id == id }
        saved.removeAll { it.id == id }
    }
}
