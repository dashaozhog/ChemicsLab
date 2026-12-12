package com.example.chemicslab.presentation.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.Subject
import com.example.chemicslab.ui.components.AppTextField
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.ErrorState
import com.example.chemicslab.ui.components.ItemCard
import com.example.chemicslab.ui.components.LightDarkPreviews
import com.example.chemicslab.ui.components.LoadingState
import com.example.chemicslab.ui.theme.AppTheme
import com.example.chemicslab.ui.theme.ChemicsLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    state: CatalogUiState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onItemClick: (Int) -> Unit,
    onAddClick: () -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Experiment Catalog") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Add experiment")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state) {
                CatalogUiState.Loading -> LoadingState()
                is CatalogUiState.Error -> ErrorState(message = state.message, onRetry = onRetry)
                is CatalogUiState.Success -> {
                    AppTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        label = "Search experiments",
                        leadingIcon = Icons.Default.Search,
                        modifier = Modifier.padding(AppTheme.spacing.m)
                    )
                    if (state.items.isEmpty()) {
                        EmptyState(
                            message = if (state.query.isBlank()) {
                                "There are no experiments yet"
                            } else {
                                "No experiments match \"${state.query}\""
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(AppTheme.spacing.m),
                            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)
                        ) {
                            items(state.items, key = { it.id }) { item ->
                                ItemCard(
                                    title = item.title,
                                    subtitle = item.description,
                                    caption = if (item.isFavorite) "★ ${item.subject.label}" else item.subject.label,
                                    onClick = { onItemClick(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val previewExperiments = listOf(
    Experiment(
        id = 1,
        title = "Acid-base titration",
        subject = Subject.CHEMISTRY,
        grade = 10,
        durationMinutes = 30,
        difficulty = Difficulty.HARD,
        description = "Find the concentration of hydrochloric acid.",
        equipment = listOf("Burette", "Conical flask"),
        safetyNote = "Wear goggles.",
        isFavorite = true
    ),
    Experiment(
        id = 2,
        title = "Pendulum period",
        subject = Subject.PHYSICS,
        grade = 9,
        durationMinutes = 20,
        difficulty = Difficulty.EASY,
        description = "Measure how thread length changes the period.",
        equipment = listOf("Thread", "Weight", "Stopwatch"),
        safetyNote = "Keep the angle small."
    )
)

@LightDarkPreviews
@Composable
private fun CatalogScreenLoadingPreview() {
    ChemicsLabTheme {
        CatalogScreen(
            state = CatalogUiState.Loading,
            onQueryChange = {},
            onRetry = {},
            onItemClick = {},
            onAddClick = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun CatalogScreenErrorPreview() {
    ChemicsLabTheme {
        CatalogScreen(
            state = CatalogUiState.Error("Не вдалося завантажити дані"),
            onQueryChange = {},
            onRetry = {},
            onItemClick = {},
            onAddClick = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun CatalogScreenSuccessPreview() {
    ChemicsLabTheme {
        CatalogScreen(
            state = CatalogUiState.Success(items = previewExperiments, query = ""),
            onQueryChange = {},
            onRetry = {},
            onItemClick = {},
            onAddClick = {}
        )
    }
}

@LightDarkPreviews
@Composable
private fun CatalogScreenEmptyPreview() {
    ChemicsLabTheme {
        CatalogScreen(
            state = CatalogUiState.Success(items = emptyList(), query = "Titration"),
            onQueryChange = {},
            onRetry = {},
            onItemClick = {},
            onAddClick = {}
        )
    }
}
