package com.example.chemicslab.presentation.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.chemicslab.App

@Composable
fun ExperimentDetailRoute(
    isTeacherMode: Boolean,
    onNavigateBack: () -> Unit,
    onStartSetup: (Int) -> Unit
) {
    val container = (LocalContext.current.applicationContext as App).container
    val viewModel: ExperimentDetailViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ExperimentDetailViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    observeExperiment = container.observeExperiment,
                    setFavorite = container.setFavorite,
                    deleteExperiment = container.deleteExperiment
                )
            }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.deleted.collect { onNavigateBack() }
    }

    ExperimentDetailScreen(
        state = state,
        isTeacherMode = isTeacherMode,
        onToggleFavorite = viewModel::onToggleFavorite,
        onDelete = viewModel::onDelete,
        onNavigateBack = onNavigateBack,
        onStartSetup = onStartSetup
    )
}
