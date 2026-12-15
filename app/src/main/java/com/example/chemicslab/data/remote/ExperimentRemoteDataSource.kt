package com.example.chemicslab.data.remote

import com.example.chemicslab.data.remote.dto.ExperimentDto

/**
 * Remote data source contract for fetching and upserting experiment DTOs.
 */
interface ExperimentRemoteDataSource {
    suspend fun fetchExperiments(): List<ExperimentDto>
    suspend fun pushExperiment(item: ExperimentDto)
    suspend fun deleteExperiment(remoteId: String)
}
