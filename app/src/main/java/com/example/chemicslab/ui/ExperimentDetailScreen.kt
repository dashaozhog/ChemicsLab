package com.example.chemicslab.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.data.sampleItems
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.InfoRow
import com.example.chemicslab.ui.components.LightDarkPreviews
import com.example.chemicslab.ui.components.PrimaryButton
import com.example.chemicslab.ui.components.SecondaryButton
import com.example.chemicslab.ui.theme.AppTheme
import com.example.chemicslab.ui.theme.ChemicsLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentDetailScreen(
    item: Experiment?,
    onNavigateBack: () -> Unit,
    onStartSetup: () -> Unit = {} // keeps the Detail -> Setup -> Simulation flow from lab No. 2 working
) {
    // Interactive action: favorite toggle. Stored per experiment, survives rotation.
    var isFavorite by rememberSaveable(item?.id) { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.title ?: "Not found") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (item == null) {
            EmptyState(
                message = "Experiment not found",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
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
                // State is shown as text, not only by color
                SecondaryButton(
                    text = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    onClick = { isFavorite = !isFavorite }
                )
                PrimaryButton(text = "Set up experiment", onClick = onStartSetup)
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun ExperimentDetailScreenPreview() {
    ChemicsLabTheme() {
        ExperimentDetailScreen(item = sampleItems.first(), onNavigateBack = {})
    }
}

@LightDarkPreviews
@Composable
private fun ExperimentDetailNotFoundPreview() {
    ChemicsLabTheme() {
        ExperimentDetailScreen(item = null, onNavigateBack = {})
    }
}
