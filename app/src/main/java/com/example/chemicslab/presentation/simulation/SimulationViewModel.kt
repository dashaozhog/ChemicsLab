package com.example.chemicslab.presentation.simulation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.simulation.EvaluationResult
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.OhmsLawAction
import com.example.chemicslab.domain.simulation.OhmsLawEngine
import com.example.chemicslab.domain.simulation.OhmsLawState
import com.example.chemicslab.domain.simulation.ReactionRateAction
import com.example.chemicslab.domain.simulation.ReactionRateEngine
import com.example.chemicslab.domain.simulation.ReactionRateState
import com.example.chemicslab.domain.simulation.SimulationState
import com.example.chemicslab.domain.simulation.TitrationAction
import com.example.chemicslab.domain.simulation.TitrationEngine
import com.example.chemicslab.domain.simulation.TitrationState
import com.example.chemicslab.domain.usecase.EvaluateExperimentResultUseCase
import com.example.chemicslab.domain.usecase.ObserveExperimentUseCase
import com.example.chemicslab.domain.usecase.PerformLabActionUseCase
import com.example.chemicslab.domain.usecase.SaveExperimentProgressUseCase
import com.example.chemicslab.domain.usecase.StartExperimentUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SimulationUiState {
    data object Loading : SimulationUiState
    data object NotFound : SimulationUiState
    data class Ready(
        val experiment: Experiment,
        val simulation: SimulationState,
        val evaluation: EvaluationResult? = null,
        val savedAttemptId: Int? = null,
        val isSaving: Boolean = false,
    ) : SimulationUiState
}

class SimulationViewModel(
    savedStateHandle: SavedStateHandle,
    private val observeExperiment: ObserveExperimentUseCase,
    private val titrationEngine: TitrationEngine,
    private val ohmsLawEngine: OhmsLawEngine,
    private val reactionRateEngine: ReactionRateEngine,
    private val startExperiment: StartExperimentUseCase,
    private val performLabAction: PerformLabActionUseCase,
    private val evaluateExperimentResult: EvaluateExperimentResultUseCase,
    private val saveExperimentProgress: SaveExperimentProgressUseCase,
) : ViewModel() {

    private val experimentId: Int = checkNotNull(savedStateHandle["id"])

    private val _uiState = MutableStateFlow<SimulationUiState>(SimulationUiState.Loading)
    val uiState: StateFlow<SimulationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val experiment = observeExperiment(experimentId).first()
            if (experiment == null) {
                _uiState.value = SimulationUiState.NotFound
            } else {
                val initial: SimulationState = when (experiment.simulationTemplate) {
                    SimulationTemplate.OHMS_LAW -> startExperiment(ohmsLawEngine, experiment.id)
                    SimulationTemplate.REACTION_RATE -> startExperiment(reactionRateEngine, experiment.id)
                    SimulationTemplate.TITRATION -> startExperiment(titrationEngine, experiment.id)
                }
                _uiState.value = SimulationUiState.Ready(
                    experiment = experiment,
                    simulation = initial,
                )
            }
        }
    }

    fun onAction(action: LabAction) {
        val current = _uiState.value as? SimulationUiState.Ready ?: return
        val updated: SimulationState = when {
            current.simulation is TitrationState && action is TitrationAction ->
                performLabAction(titrationEngine, current.simulation, action)
            current.simulation is OhmsLawState && action is OhmsLawAction ->
                performLabAction(ohmsLawEngine, current.simulation, action)
            current.simulation is ReactionRateState && action is ReactionRateAction ->
                performLabAction(reactionRateEngine, current.simulation, action)
            else -> return
        }
        val isReset = action is TitrationAction.Reset ||
            action is OhmsLawAction.Reset ||
            action is ReactionRateAction.Reset
        _uiState.update {
            current.copy(
                simulation = updated,
                evaluation = if (isReset) null else current.evaluation,
                savedAttemptId = if (isReset) null else current.savedAttemptId,
            )
        }
    }

    fun onFinishClick() {
        val current = _uiState.value as? SimulationUiState.Ready ?: return
        if (current.isSaving || current.savedAttemptId != null) return

        val (completedSim, evaluation) = when (val sim = current.simulation) {
            is TitrationState -> {
                val done = performLabAction(titrationEngine, sim, TitrationAction.Complete)
                done to evaluateExperimentResult(titrationEngine, done)
            }
            is OhmsLawState -> {
                val done = performLabAction(ohmsLawEngine, sim, OhmsLawAction.Complete)
                done to evaluateExperimentResult(ohmsLawEngine, done)
            }
            is ReactionRateState -> {
                val done = performLabAction(reactionRateEngine, sim, ReactionRateAction.Complete)
                done to evaluateExperimentResult(reactionRateEngine, done)
            }
        }

        _uiState.value = current.copy(
            simulation = completedSim,
            evaluation = evaluation,
            isSaving = true,
        )

        viewModelScope.launch {
            val attemptId = saveExperimentProgress(
                ExperimentAttempt(
                    experimentId = current.experiment.id,
                    experimentTitle = current.experiment.title,
                    score = evaluation.score,
                    accuracyPercent = evaluation.accuracyPercent,
                    summary = evaluation.summary,
                    measurements = completedSim.measurements,
                    completedAtMillis = System.currentTimeMillis(),
                )
            )
            _uiState.update { state ->
                (state as? SimulationUiState.Ready)?.copy(
                    savedAttemptId = attemptId,
                    isSaving = false,
                ) ?: state
            }
        }
    }
}
