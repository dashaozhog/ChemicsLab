package com.example.chemicslab.presentation.add

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.model.Subject
import com.example.chemicslab.ui.components.AppTextField
import com.example.chemicslab.ui.components.LightDarkPreviews
import com.example.chemicslab.ui.components.PrimaryButton
import com.example.chemicslab.ui.theme.AppTheme
import com.example.chemicslab.ui.theme.ChemicsLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExperimentScreen(
    state: AddExperimentUiState,
    onTitleChange: (String) -> Unit,
    onSubjectChange: (Subject) -> Unit,
    onTemplateChange: (SimulationTemplate) -> Unit,
    onGradeChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onDifficultyChange: (Difficulty) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onEquipmentChange: (String) -> Unit,
    onSafetyNoteChange: (String) -> Unit,
    onSaveClick: () -> Unit,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Новий експеримент") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(AppTheme.spacing.m),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m)
        ) {
            AppTextField(
                value = state.title,
                onValueChange = onTitleChange,
                label = "Назва експерименту",
                errorText = state.error,
                enabled = !state.isSaving
            )

            Text("Предмет", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                Subject.entries.forEach { subject ->
                    FilterChip(
                        selected = state.subject == subject,
                        onClick = { onSubjectChange(subject) },
                        label = { Text(subject.label) },
                        enabled = !state.isSaving
                    )
                }
            }

            Text("Симулятор / шаблон", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)
            ) {
                SimulationTemplate.entries.forEach { template ->
                    FilterChip(
                        selected = state.simulationTemplate == template,
                        onClick = { onTemplateChange(template) },
                        label = { Text(template.label) },
                        enabled = !state.isSaving
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)
            ) {
                AppTextField(
                    value = state.grade,
                    onValueChange = onGradeChange,
                    label = "Клас (5–11)",
                    keyboardType = KeyboardType.Number,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = state.durationMinutes,
                    onValueChange = onDurationChange,
                    label = "Тривалість (хв)",
                    keyboardType = KeyboardType.Number,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Складність", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                Difficulty.entries.forEach { difficulty ->
                    FilterChip(
                        selected = state.difficulty == difficulty,
                        onClick = { onDifficultyChange(difficulty) },
                        label = { Text(difficulty.label) },
                        enabled = !state.isSaving
                    )
                }
            }

            AppTextField(
                value = state.description,
                onValueChange = onDescriptionChange,
                label = "Опис",
                singleLine = false,
                enabled = !state.isSaving
            )

            AppTextField(
                value = state.equipmentText,
                onValueChange = onEquipmentChange,
                label = "Обладнання (через кому)",
                enabled = !state.isSaving
            )

            AppTextField(
                value = state.safetyNote,
                onValueChange = onSafetyNoteChange,
                label = "Правила безпеки",
                singleLine = false,
                enabled = !state.isSaving
            )

            PrimaryButton(
                text = if (state.isSaving) "Збереження..." else "Зберегти",
                onClick = onSaveClick,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun AddExperimentDefaultPreview() {
    ChemicsLabTheme {
        AddExperimentScreen(
            state = AddExperimentUiState(),
            onTitleChange = {},
            onSubjectChange = {},
            onTemplateChange = {},
            onGradeChange = {},
            onDurationChange = {},
            onDifficultyChange = {},
            onDescriptionChange = {},
            onEquipmentChange = {},
            onSafetyNoteChange = {},
            onSaveClick = {},
            onNavigateBack = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun AddExperimentErrorPreview() {
    ChemicsLabTheme {
        AddExperimentScreen(
            state = AddExperimentUiState(
                title = "А",
                error = "Назва має містити від 2 до 50 символів"
            ),
            onTitleChange = {},
            onSubjectChange = {},
            onTemplateChange = {},
            onGradeChange = {},
            onDurationChange = {},
            onDifficultyChange = {},
            onDescriptionChange = {},
            onEquipmentChange = {},
            onSafetyNoteChange = {},
            onSaveClick = {},
            onNavigateBack = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun AddExperimentSavingPreview() {
    ChemicsLabTheme {
        AddExperimentScreen(
            state = AddExperimentUiState(
                title = "Титрування",
                description = "Визначення концентрації кислоти.",
                isSaving = true
            ),
            onTitleChange = {},
            onSubjectChange = {},
            onTemplateChange = {},
            onGradeChange = {},
            onDurationChange = {},
            onDifficultyChange = {},
            onDescriptionChange = {},
            onEquipmentChange = {},
            onSafetyNoteChange = {},
            onSaveClick = {},
            onNavigateBack = {}
        )
    }
}
