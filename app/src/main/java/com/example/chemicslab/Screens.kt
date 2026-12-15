package com.example.chemicslab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.chemicslab.ui.components.GasParticleBackground

/**
 * Shared stub layout: Scaffold + TopAppBar with the screen title,
 * content placed inside innerPadding. Real UI comes in later labs.
 * Screens never see NavController - only plain lambdas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StubScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            content()
        }
    }
}

// ---------- Outside the main graph ----------

@Composable
fun OnboardingScreen(
    onStart: () -> Unit,
    onSignIn: () -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Interactive 2D ideal-gas particle layer behind the welcome card
            GasParticleBackground(modifier = Modifier.fillMaxSize())

            ElevatedCard(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "ChemicsLab",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Virtual Laboratory for interactive Chemistry & Physics experiments.",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tap anywhere or tilt your device to interact with the gas particles.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onStart,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Start")
                    }
                    OutlinedButton(
                        onClick = onSignIn,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Sign In / Create Account")
                    }
                }
            }
        }
    }
}

// ---------- Top-level: Experiments ----------

@Composable
fun SetupScreen(experimentId: Int, onRun: () -> Unit, onBack: () -> Unit) {
    StubScaffold("Setup", onBack) {
        Text("Parameters and reagents for experiment id = $experimentId")
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRun) { Text("Run simulation") }
    }
}

@Composable
fun SimulationScreen(experimentId: Int, onFinish: () -> Unit, onBack: () -> Unit) {
    StubScaffold("Simulation", onBack) {
        Text("Lab bench for experiment id = $experimentId")
        Spacer(Modifier.height(16.dp))
        Button(onClick = onFinish) { Text("Finish and see analysis") }
    }
}

// ---------- Shared: Journal / Experiments ----------

@Composable
fun AttemptDetailScreen(attemptId: Int, onRepeat: () -> Unit, onBack: () -> Unit) {
    StubScaffold("Attempt Detail", onBack) {
        Text("Attempt with id = $attemptId")
        Text("Tabs: Data / Graph / Mistake Analysis (later)")
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRepeat) { Text("Repeat experiment") }
        Button(onClick = onBack) { Text("Back") }
    }
}

// ---------- Top-level: Journal ----------

@Composable
fun JournalScreen(onAttemptClick: (Int) -> Unit) {
    StubScaffold("Journal") {
        Text("History of attempts (stub)")
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onAttemptClick(101) }) { Text("Attempt 101") }
        Button(onClick = { onAttemptClick(102) }) { Text("Attempt 102") }
    }
}

// ---------- Top-level: Teacher ----------

@Composable
fun TeacherHomeScreen(onOpenEditor: () -> Unit, onOpenRules: () -> Unit, onOpenResults: () -> Unit) {
    StubScaffold("Teacher Home") {
        Button(onClick = onOpenEditor) { Text("Experiment Editor") }
        Button(onClick = onOpenRules) { Text("Mistake Rules Editor") }
        Button(onClick = onOpenResults) { Text("Class Results") }
    }
}

@Composable
fun ExperimentEditorScreen(onBack: () -> Unit) {
    StubScaffold("Experiment Editor", onBack) {
        Text("Step-by-step wizard (stub)")
        Button(onClick = onBack) { Text("Back") }
    }
}

@Composable
fun RulesEditorScreen(onBack: () -> Unit) {
    StubScaffold("Mistake Rules Editor", onBack) {
        Text("Rules and hint texts (stub)")
        Button(onClick = onBack) { Text("Back") }
    }
}

@Composable
fun ClassResultsScreen(onBack: () -> Unit) {
    StubScaffold("Class Results", onBack) {
        Text("Imported results and analytics (stub)")
        Button(onClick = onBack) { Text("Back") }
    }
}

// ---------- Top-level: Settings ----------

@Composable
fun SettingsScreen(
    currentUsername: String?,
    onOpenAuth: () -> Unit,
    onLogout: () -> Unit,
    onOpenAbout: () -> Unit
) {
    StubScaffold("Settings") {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (currentUsername != null) "Signed in as @$currentUsername" else "Not signed in",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Every account can create or join classes, assign lab tasks, and complete experiments.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (currentUsername != null) {
                    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                        Text("Log Out")
                    }
                } else {
                    Button(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) {
                        Text("Sign In / Create Account")
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) { Text("About / Help") }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    StubScaffold("About / Help", onBack) {
        Text("Chemics Lab v0.1")
        Text("Created by: Ozhoh Daria 67")
        Button(onClick = onBack) { Text("Back") }
    }
}
