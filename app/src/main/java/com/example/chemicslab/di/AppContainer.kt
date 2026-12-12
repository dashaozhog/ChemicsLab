package com.example.chemicslab.di

import com.example.chemicslab.data.repository.InMemoryExperimentRepository
import com.example.chemicslab.domain.repository.ExperimentRepository
import com.example.chemicslab.domain.usecase.AddExperimentUseCase
import com.example.chemicslab.domain.usecase.GetRecommendedExperimentsUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentsUseCase
import com.example.chemicslab.domain.usecase.SetFavoriteUseCase

class AppContainer {
    private val experimentRepository: ExperimentRepository = InMemoryExperimentRepository()

    val observeExperiments = ObserveExperimentsUseCase(experimentRepository)
    val observeExperiment = ObserveExperimentUseCase(experimentRepository)
    val setFavorite = SetFavoriteUseCase(experimentRepository)
    val addExperiment = AddExperimentUseCase(experimentRepository)
    val getRecommendedExperiments = GetRecommendedExperimentsUseCase(experimentRepository)
}
