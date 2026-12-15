package com.example.chemicslab.presentation.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.chemicslab.App

@Composable
fun CatalogRoute(
    isTeacherMode: Boolean,
    onItemClick: (Int) -> Unit,
    onAddClick: () -> Unit
) {
    val container = (LocalContext.current.applicationContext as App).container
    val viewModel: CatalogViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                CatalogViewModel(
                    observeExperiments = container.observeExperiments,
                    deleteExperiment = container.deleteExperiment
                )
            }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    CatalogScreen(
        state = state,
        isTeacherMode = isTeacherMode,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::onRetry,
        onItemClick = onItemClick,
        onAddClick = onAddClick,
        onDeleteExperiment = viewModel::onDeleteExperiment
    )
}
