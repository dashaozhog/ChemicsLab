package com.example.chemicslab.domain.repository

import com.example.chemicslab.domain.model.Experiment

/** Contract owned by the domain layer. Only what the use case needs right now. */
interface ExperimentRepository {
    suspend fun getExperiments(): List<Experiment>
    // getExperimentById, saveAttempt, etc. are added in later labs, only when needed
}
