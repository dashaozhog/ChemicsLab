package com.example.chemicslab.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.usecase.DeleteExperimentUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentsUseCase
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

sealed interface CatalogUiState {
    data object Loading : CatalogUiState
    data class Error(val message: String) : CatalogUiState
    data class Success(val items: List<Experiment>, val query: String) : CatalogUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModel(
    private val observeExperiments: ObserveExperimentsUseCase,
    private val deleteExperiment: DeleteExperimentUseCase
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<CatalogUiState> = reload
        .flatMapLatest {
            combine(observeExperiments(), query) { items, q ->
                val filtered = items.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.subject.label.contains(q, ignoreCase = true)
                }
                CatalogUiState.Success(filtered, q) as CatalogUiState
            }
                .onStart { emit(CatalogUiState.Loading) }
                .catch { emit(CatalogUiState.Error(it.message ?: "Невідома помилка")) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CatalogUiState.Loading
        )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onRetry() {
        reload.value++
    }

    fun onDeleteExperiment(id: Int) {
        viewModelScope.launch {
            deleteExperiment(id)
        }
    }
}
