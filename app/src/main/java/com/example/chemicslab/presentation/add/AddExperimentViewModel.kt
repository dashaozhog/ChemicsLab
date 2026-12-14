package com.example.chemicslab.presentation.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.model.Subject
import com.example.chemicslab.domain.usecase.AddExperimentUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddExperimentUiState(
    val title: String = "",
    val subject: Subject = Subject.CHEMISTRY,
    val simulationTemplate: SimulationTemplate = SimulationTemplate.TITRATION,
    val grade: String = "9",
    val durationMinutes: String = "20",
    val difficulty: Difficulty = Difficulty.EASY,
    val description: String = "",
    val equipmentText: String = "",
    val safetyNote: String = "",
    val error: String? = null,
    val isSaving: Boolean = false
)

class AddExperimentViewModel(
    private val addExperiment: AddExperimentUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(AddExperimentUiState())
    val state: StateFlow<AddExperimentUiState> = _state.asStateFlow()

    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved: Flow<Unit> = _saved.receiveAsFlow()

    fun onTitleChange(value: String) {
        _state.update { it.copy(title = value, error = null) }
    }

    fun onSubjectChange(value: Subject) {
        _state.update { current ->
            val updatedTemplate = when {
                value == Subject.PHYSICS && current.simulationTemplate.defaultSubject != Subject.PHYSICS ->
                    SimulationTemplate.OHMS_LAW
                value == Subject.CHEMISTRY && current.simulationTemplate.defaultSubject != Subject.CHEMISTRY ->
                    SimulationTemplate.TITRATION
                else -> current.simulationTemplate
            }
            current.copy(subject = value, simulationTemplate = updatedTemplate, error = null)
        }
    }

    fun onTemplateChange(value: SimulationTemplate) {
        _state.update { it.copy(simulationTemplate = value, subject = value.defaultSubject, error = null) }
    }

    fun onGradeChange(value: String) {
        _state.update { it.copy(grade = value, error = null) }
    }

    fun onDurationChange(value: String) {
        _state.update { it.copy(durationMinutes = value, error = null) }
    }

    fun onDifficultyChange(value: Difficulty) {
        _state.update { it.copy(difficulty = value, error = null) }
    }

    fun onDescriptionChange(value: String) {
        _state.update { it.copy(description = value, error = null) }
    }

    fun onEquipmentChange(value: String) {
        _state.update { it.copy(equipmentText = value, error = null) }
    }

    fun onSafetyNoteChange(value: String) {
        _state.update { it.copy(safetyNote = value, error = null) }
    }

    fun onSaveClick() {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                val current = _state.value
                val grade = current.grade.trim().toIntOrNull() ?: -1
                val duration = current.durationMinutes.trim().toIntOrNull() ?: -1
                val equipment = current.equipmentText.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                addExperiment(
                    title = current.title,
                    subject = current.subject,
                    grade = grade,
                    durationMinutes = duration,
                    difficulty = current.difficulty,
                    description = current.description,
                    equipment = equipment,
                    safetyNote = current.safetyNote,
                    simulationTemplate = current.simulationTemplate
                )
                _saved.send(Unit)
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(error = e.message ?: "Помилка валідації") }
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }
}
