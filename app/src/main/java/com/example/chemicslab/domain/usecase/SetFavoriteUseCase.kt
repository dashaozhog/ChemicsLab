package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.repository.ExperimentRepository

class SetFavoriteUseCase(
    private val repository: ExperimentRepository
) {
    suspend operator fun invoke(id: Int, favorite: Boolean) {
        repository.setFavorite(id, favorite)
    }
}
