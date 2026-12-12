package com.example.chemicslab.data.repository

import com.example.chemicslab.data.sampleItems
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository

/** Temporary data source from SampleData.kt. Replaced by Room in lab No. 5. */
class InMemoryExperimentRepository(
    private val experiments: List<Experiment> = sampleItems
) : ExperimentRepository {
    override suspend fun getExperiments(): List<Experiment> = experiments
}