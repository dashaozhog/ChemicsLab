package com.example.chemicslab.presentation.simulation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.chemicslab.App

@Composable
fun SimulationRoute(
    onNavigateToAttempt: (Int) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val container = (LocalContext.current.applicationContext as App).container
    val viewModel: SimulationViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SimulationViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    observeExperiment = container.observeExperiment,
                    titrationEngine = container.titrationEngine,
                    ohmsLawEngine = container.ohmsLawEngine,
                    reactionRateEngine = container.reactionRateEngine,
                    densityEngine = container.densityEngine,
                    statesOfMatterEngine = container.statesOfMatterEngine,
                    ballisticsEngine = container.ballisticsEngine,
                    missileInterceptEngine = container.missileInterceptEngine,
                    inclinedPlaneEngine = container.inclinedPlaneEngine,
                    startExperiment = container.startExperiment,
                    performLabAction = container.performLabAction,
                    evaluateExperimentResult = container.evaluateExperimentResult,
                    saveExperimentProgress = container.saveExperimentProgress,
                    completeClassTask = container.completeClassTask,
                )
            }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SimulationScreen(
        state = state,
        onAction = viewModel::onAction,
        onFinishClick = viewModel::onFinishClick,
        onNavigateToAttempt = onNavigateToAttempt,
        onBack = onNavigateBack,
    )
}
