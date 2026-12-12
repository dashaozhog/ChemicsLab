package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.repository.ExperimentRepository

class FakeExperimentRepository(
    var experiments: List<Experiment> = emptyList()
) : ExperimentRepository {
    override suspend fun getExperiments(): List<Experiment> = experiments
}
