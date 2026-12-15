package com.example.chemicslab.presentation.simulation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.simulation.BallisticsAction
import com.example.chemicslab.domain.simulation.BallisticsEngine
import com.example.chemicslab.domain.simulation.BallisticsState
import com.example.chemicslab.domain.simulation.DensityAction
import com.example.chemicslab.domain.simulation.DensityExperimentEngine
import com.example.chemicslab.domain.simulation.DensityState
import com.example.chemicslab.domain.simulation.EvaluationResult
import com.example.chemicslab.domain.simulation.InclinedPlaneAction
import com.example.chemicslab.domain.simulation.InclinedPlaneEngine
import com.example.chemicslab.domain.simulation.InclinedPlaneState
import com.example.chemicslab.domain.simulation.LabAction
import com.example.chemicslab.domain.simulation.MissileInterceptAction
import com.example.chemicslab.domain.simulation.MissileInterceptEngine
import com.example.chemicslab.domain.simulation.MissileInterceptState
import com.example.chemicslab.domain.simulation.OhmsLawAction
import com.example.chemicslab.domain.simulation.OhmsLawEngine
import com.example.chemicslab.domain.simulation.OhmsLawState
import com.example.chemicslab.domain.simulation.ReactionRateAction
import com.example.chemicslab.domain.simulation.ReactionRateEngine
import com.example.chemicslab.domain.simulation.ReactionRateState
import com.example.chemicslab.domain.simulation.SimulationState
import com.example.chemicslab.domain.simulation.StatesOfMatterAction
import com.example.chemicslab.domain.simulation.StatesOfMatterEngine
import com.example.chemicslab.domain.simulation.StatesOfMatterState
import com.example.chemicslab.domain.simulation.TitrationAction
import com.example.chemicslab.domain.simulation.TitrationEngine
import com.example.chemicslab.domain.simulation.TitrationState
import com.example.chemicslab.domain.usecase.CompleteClassTaskUseCase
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
    private val densityEngine: DensityExperimentEngine,
    private val statesOfMatterEngine: StatesOfMatterEngine,
    private val ballisticsEngine: BallisticsEngine,
    private val missileInterceptEngine: MissileInterceptEngine,
    private val inclinedPlaneEngine: InclinedPlaneEngine,
    private val startExperiment: StartExperimentUseCase,
    private val performLabAction: PerformLabActionUseCase,
    private val evaluateExperimentResult: EvaluateExperimentResultUseCase,
    private val saveExperimentProgress: SaveExperimentProgressUseCase,
    private val completeClassTask: CompleteClassTaskUseCase,
) : ViewModel() {

    private val experimentId: Int = checkNotNull(savedStateHandle["id"])
    private val linkedTaskId: String? = savedStateHandle["taskId"]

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
                    SimulationTemplate.DENSITY -> startExperiment(densityEngine, experiment.id)
                    SimulationTemplate.STATES_OF_MATTER -> startExperiment(statesOfMatterEngine, experiment.id)
                    SimulationTemplate.BALLISTICS -> startExperiment(ballisticsEngine, experiment.id)
                    SimulationTemplate.MISSILE_INTERCEPT -> startExperiment(missileInterceptEngine, experiment.id)
                    SimulationTemplate.INCLINED_PLANE -> startExperiment(inclinedPlaneEngine, experiment.id)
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
            current.simulation is DensityState && action is DensityAction ->
                performLabAction(densityEngine, current.simulation, action)
            current.simulation is StatesOfMatterState && action is StatesOfMatterAction ->
                performLabAction(statesOfMatterEngine, current.simulation, action)
            current.simulation is BallisticsState && action is BallisticsAction ->
                performLabAction(ballisticsEngine, current.simulation, action)
            current.simulation is MissileInterceptState && action is MissileInterceptAction ->
                performLabAction(missileInterceptEngine, current.simulation, action)
            current.simulation is InclinedPlaneState && action is InclinedPlaneAction ->
                performLabAction(inclinedPlaneEngine, current.simulation, action)
            else -> return
        }
        val isReset = action is TitrationAction.Reset ||
            action is OhmsLawAction.Reset ||
            action is ReactionRateAction.Reset ||
            action is DensityAction.Reset ||
            action is StatesOfMatterAction.Reset ||
            action is BallisticsAction.Reset ||
            action is MissileInterceptAction.Reset ||
            action is InclinedPlaneAction.Reset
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
            is DensityState -> {
                val done = performLabAction(densityEngine, sim, DensityAction.Complete)
                done to evaluateExperimentResult(densityEngine, done)
            }
            is StatesOfMatterState -> {
                val done = performLabAction(statesOfMatterEngine, sim, StatesOfMatterAction.Complete)
                done to evaluateExperimentResult(statesOfMatterEngine, done)
            }
            is BallisticsState -> {
                val done = performLabAction(ballisticsEngine, sim, BallisticsAction.Complete)
                done to evaluateExperimentResult(ballisticsEngine, done)
            }
            is MissileInterceptState -> {
                val done = performLabAction(missileInterceptEngine, sim, MissileInterceptAction.Complete)
                done to evaluateExperimentResult(missileInterceptEngine, done)
            }
            is InclinedPlaneState -> {
                val done = performLabAction(inclinedPlaneEngine, sim, InclinedPlaneAction.Complete)
                done to evaluateExperimentResult(inclinedPlaneEngine, done)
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
            completeClassTask(
                experimentId = current.experiment.id,
                score = evaluation.score,
                accuracyPercent = evaluation.accuracyPercent,
                taskId = linkedTaskId,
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
