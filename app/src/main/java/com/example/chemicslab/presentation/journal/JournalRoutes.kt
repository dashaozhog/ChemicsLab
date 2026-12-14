package com.example.chemicslab.presentation.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chemicslab.App
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.ItemCard
import com.example.chemicslab.ui.components.LoadingState
import com.example.chemicslab.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalRoute(
    onAttemptClick: (Int) -> Unit,
) {
    val container = (LocalContext.current.applicationContext as App).container
    val attempts by container.observeAttempts()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Journal") }) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (attempts.isEmpty()) {
                EmptyState(message = "No completed lab attempts yet")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                ) {
                    items(attempts, key = { it.id }) { attempt ->
                        ItemCard(
                            title = attempt.experimentTitle,
                            subtitle = attempt.summary,
                            caption = "Score: ${attempt.score}/100 • Accuracy: ${attempt.accuracyPercent}%",
                            onClick = { onAttemptClick(attempt.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttemptDetailRoute(
    attemptId: Int,
    onRepeat: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val container = (LocalContext.current.applicationContext as App).container
    val attempt by container.observeAttempt(attemptId)
        .collectAsStateWithLifecycle(initialValue = null)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(attempt?.experimentTitle ?: "Attempt Detail") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        val current = attempt
        if (current == null) {
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                LoadingState()
            }
        } else {
            AttemptDetailContent(
                attempt = current,
                onRepeat = { onRepeat(current.experimentId) },
                onBack = onBack,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun AttemptDetailContent(
    attempt: ExperimentAttempt,
    onRepeat: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.xs),
                ) {
                    Text("Score: ${attempt.score}/100", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Accuracy: ${attempt.accuracyPercent}%", style = MaterialTheme.typography.bodyMedium)
                    Text(attempt.summary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Text("Recorded Measurements (${attempt.measurements.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(attempt.measurements) { m ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "#${m.stepIndex} (${m.label}): x=${m.xValue}, y=${m.yValue}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(AppTheme.spacing.m),
                )
            }
        }
        item {
            Button(onClick = onRepeat, modifier = Modifier.fillMaxWidth()) {
                Text("Repeat experiment")
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back")
            }
        }
    }
}
