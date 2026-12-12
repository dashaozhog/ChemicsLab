package com.example.chemicslab.presentation.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.Subject
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.ErrorState
import com.example.chemicslab.ui.components.InfoRow
import com.example.chemicslab.ui.components.LightDarkPreviews
import com.example.chemicslab.ui.components.LoadingState
import com.example.chemicslab.ui.components.PrimaryButton
import com.example.chemicslab.ui.components.SecondaryButton
import com.example.chemicslab.ui.theme.AppTheme
import com.example.chemicslab.ui.theme.ChemicsLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentDetailScreen(
    state: ExperimentDetailUiState,
    onToggleFavorite: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onStartSetup: (Int) -> Unit = {}
) {
    val topBarTitle = when (state) {
        ExperimentDetailUiState.Loading -> "Loading..."
        ExperimentDetailUiState.NotFound -> "Not found"
        is ExperimentDetailUiState.Error -> "Error"
        is ExperimentDetailUiState.Success -> state.item.title
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(topBarTitle) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (state) {
            ExperimentDetailUiState.Loading -> LoadingState(modifier = Modifier.padding(innerPadding))
            ExperimentDetailUiState.NotFound -> EmptyState(
                message = "Experiment not found",
                actionText = "Назад",
                onAction = onNavigateBack,
                modifier = Modifier.padding(innerPadding)
            )
            is ExperimentDetailUiState.Error -> ErrorState(
                message = state.message,
                onRetry = onNavigateBack,
                modifier = Modifier.padding(innerPadding)
            )
            is ExperimentDetailUiState.Success -> {
                val item = state.item
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)
                ) {
                    Text(item.title, style = MaterialTheme.typography.headlineMedium)
                    Text(item.description, style = MaterialTheme.typography.bodyLarge)
                    InfoRow(label = "Subject", value = item.subject.label)
                    InfoRow(label = "Grade", value = item.grade.toString())
                    InfoRow(label = "Duration", value = "${item.durationMinutes} min")
                    InfoRow(label = "Difficulty", value = item.difficulty.label)
                    InfoRow(label = "Equipment", value = item.equipment.joinToString(", "))
                    InfoRow(label = "Safety", value = item.safetyNote)
                    SecondaryButton(
                        text = if (item.isFavorite) "Remove from favorites" else "Add to favorites",
                        onClick = { onToggleFavorite(!item.isFavorite) }
                    )
                    PrimaryButton(
                        text = "Set up experiment",
                        onClick = { onStartSetup(item.id) }
                    )
                }
            }
        }
    }
}

private val previewExperiment = Experiment(
    id = 1,
    title = "Acid-base titration",
    subject = Subject.CHEMISTRY,
    grade = 10,
    durationMinutes = 30,
    difficulty = Difficulty.HARD,
    description = "Find the concentration of hydrochloric acid by adding sodium hydroxide drop by drop.",
    equipment = listOf("Burette", "Conical flask", "Pipette", "Phenolphthalein"),
    safetyNote = "Wear goggles and gloves.",
    isFavorite = false
)

@LightDarkPreviews
@Composable
private fun ExperimentDetailLoadingPreview() {
    ChemicsLabTheme {
        ExperimentDetailScreen(
            state = ExperimentDetailUiState.Loading,
            onToggleFavorite = {},
            onNavigateBack = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun ExperimentDetailErrorPreview() {
    ChemicsLabTheme {
        ExperimentDetailScreen(
            state = ExperimentDetailUiState.Error("Не вдалося завантажити експеримент"),
            onToggleFavorite = {},
            onNavigateBack = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun ExperimentDetailSuccessPreview() {
    ChemicsLabTheme {
        ExperimentDetailScreen(
            state = ExperimentDetailUiState.Success(previewExperiment),
            onToggleFavorite = {},
            onNavigateBack = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun ExperimentDetailNotFoundPreview() {
    ChemicsLabTheme {
        ExperimentDetailScreen(
            state = ExperimentDetailUiState.NotFound,
            onToggleFavorite = {},
            onNavigateBack = {}
        )
    }
}
