package com.example.chemicslab.presentation.add

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.chemicslab.App

@Composable
fun AddExperimentRoute(
    onSaved: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val container = (LocalContext.current.applicationContext as App).container
    val viewModel: AddExperimentViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AddExperimentViewModel(container.addExperiment) }
        }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.saved.collect { onSaved() }
    }

    AddExperimentScreen(
        state = state,
        onTitleChange = viewModel::onTitleChange,
        onSubjectChange = viewModel::onSubjectChange,
        onTemplateChange = viewModel::onTemplateChange,
        onGradeChange = viewModel::onGradeChange,
        onDurationChange = viewModel::onDurationChange,
        onDifficultyChange = viewModel::onDifficultyChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onEquipmentChange = viewModel::onEquipmentChange,
        onSafetyNoteChange = viewModel::onSafetyNoteChange,
        onSaveClick = viewModel::onSaveClick,
        onNavigateBack = onNavigateBack
    )
}
