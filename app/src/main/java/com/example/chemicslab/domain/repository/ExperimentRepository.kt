package com.example.chemicslab.domain.repository

import com.example.chemicslab.domain.model.Experiment
import kotlinx.coroutines.flow.Flow

/** Contract owned by the domain layer. */
interface ExperimentRepository {
    fun observeExperiments(): Flow<List<Experiment>>
    fun observeExperiment(id: Int): Flow<Experiment?>
    suspend fun addExperiment(experiment: Experiment)
    suspend fun setFavorite(id: Int, favorite: Boolean)
    suspend fun deleteExperiment(id: Int)
}
