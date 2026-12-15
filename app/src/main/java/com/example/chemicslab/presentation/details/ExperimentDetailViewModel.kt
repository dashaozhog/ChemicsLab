package com.example.chemicslab.presentation.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.usecase.DeleteExperimentUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentUseCase
import com.example.chemicslab.domain.usecase.SetFavoriteUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ExperimentDetailUiState {
    data object Loading : ExperimentDetailUiState
    data object NotFound : ExperimentDetailUiState
    data class Error(val message: String) : ExperimentDetailUiState
    data class Success(val item: Experiment) : ExperimentDetailUiState
}

class ExperimentDetailViewModel(
    savedStateHandle: SavedStateHandle,
    observeExperiment: ObserveExperimentUseCase,
    private val setFavorite: SetFavoriteUseCase,
    private val deleteExperiment: DeleteExperimentUseCase
) : ViewModel() {

    private val itemId: Int = savedStateHandle["id"] ?: -1

    private val _deleted = Channel<Unit>(Channel.BUFFERED)
    val deleted: Flow<Unit> = _deleted.receiveAsFlow()

    val uiState: StateFlow<ExperimentDetailUiState> = observeExperiment(itemId)
        .map<Experiment?, ExperimentDetailUiState> { item ->
            if (item == null) ExperimentDetailUiState.NotFound
            else ExperimentDetailUiState.Success(item)
        }
        .onStart { emit(ExperimentDetailUiState.Loading) }
        .catch { emit(ExperimentDetailUiState.Error(it.message ?: "Невідома помилка")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExperimentDetailUiState.Loading
        )

    fun onToggleFavorite(favorite: Boolean) {
        viewModelScope.launch {
            setFavorite(itemId, favorite)
        }
    }

    fun onDelete() {
        viewModelScope.launch {
            deleteExperiment(itemId)
            _deleted.send(Unit)
        }
    }
}
