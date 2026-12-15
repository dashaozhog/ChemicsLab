package com.example.chemicslab.presentation.journal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chemicslab.App
import com.example.chemicslab.domain.model.ClassTaskWithStatus
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.ExperimentAttempt
import com.example.chemicslab.domain.model.ExperimentSubmissionGroup
import com.example.chemicslab.domain.model.JournalClassTab
import com.example.chemicslab.domain.model.JournalWorkspace
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.ItemCard
import com.example.chemicslab.ui.components.LoadingState
import com.example.chemicslab.ui.theme.AppTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalRoute(
    onAttemptClick: (Int) -> Unit,
    onLaunchTask: (experimentId: Int, taskId: String) -> Unit,
    onOpenAuth: () -> Unit,
) {
    val container = (LocalContext.current.applicationContext as App).container
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current

    val currentUser by container.observeCurrentUser().collectAsStateWithLifecycle(initialValue = null)
    val attempts by container.observeAttempts().collectAsStateWithLifecycle(initialValue = emptyList())
    val experiments by container.observeExperiments().collectAsStateWithLifecycle(initialValue = emptyList())

    val workspaceFlow = remember(currentUser?.id) {
        val uid = currentUser?.id
        if (uid == null) flowOf(JournalWorkspace(emptyList(), emptyList()))
        else container.observeJournalWorkspace(uid)
    }
    val workspace by workspaceFlow.collectAsStateWithLifecycle(
        initialValue = JournalWorkspace(emptyList(), emptyList())
    )

    var showCreateClassDialog by remember { mutableStateOf(false) }
    var showJoinClassDialog by remember { mutableStateOf(false) }
    var assignTaskClassId by remember { mutableStateOf<String?>(null) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val totalTabs = workspace.classTabs.size + 1 // Dynamic class tabs + "Completed" tab
    LaunchedEffect(totalTabs) {
        if (selectedTabIndex >= totalTabs) {
            selectedTabIndex = (totalTabs - 1).coerceAtLeast(0)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val user = currentUser
                    Text(if (user != null) "Journal • @${user.username}" else "Journal")
                },
                actions = {
                    if (currentUser != null) {
                        IconButton(onClick = { showJoinClassDialog = true }) {
                            Icon(Icons.Default.GroupAdd, contentDescription = "Join class")
                        }
                        IconButton(onClick = { showCreateClassDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Create class")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val user = currentUser
            if (user == null) {
                UnauthenticatedJournalState(
                    onOpenAuth = onOpenAuth,
                    attempts = attempts,
                    onAttemptClick = onAttemptClick,
                )
            } else if (workspace.classTabs.isEmpty() && workspace.completedTasks.isEmpty() && attempts.isEmpty()) {
                EmptyClassesState(
                    onCreateClass = { showCreateClassDialog = true },
                    onJoinClass = { showJoinClassDialog = true },
                )
            } else {
                // Dynamic Top Tab Row: [Class 1] [Class 2] ... [Completed]
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTabIndex.coerceIn(0, (totalTabs - 1).coerceAtLeast(0)),
                    edgePadding = 12.dp,
                ) {
                    workspace.classTabs.forEachIndexed { idx, classTab ->
                        Tab(
                            selected = selectedTabIndex == idx,
                            onClick = { selectedTabIndex = idx },
                            text = {
                                val badge = if (classTab.pendingTasks.isNotEmpty()) {
                                    " (${classTab.pendingTasks.size})"
                                } else ""
                                Text("${classTab.labClass.name}$badge")
                            },
                        )
                    }
                    val completedTabIdx = workspace.classTabs.size
                    Tab(
                        selected = selectedTabIndex == completedTabIdx,
                        onClick = { selectedTabIndex = completedTabIdx },
                        text = { Text("Completed (${workspace.completedTasks.size})") },
                    )
                }

                if (selectedTabIndex < workspace.classTabs.size) {
                    val activeTab = workspace.classTabs[selectedTabIndex]
                    ClassTabContent(
                        classTab = activeTab,
                        isCreator = activeTab.labClass.creatorId == user.id,
                        onCopyCode = { code ->
                            clipboard.setText(AnnotatedString(code))
                            scope.launch { snackbarHostState.showSnackbar("Copied class code: $code") }
                        },
                        onCreateTask = { assignTaskClassId = activeTab.labClass.id },
                        onLaunchTask = onLaunchTask,
                    )
                } else {
                    CompletedTabContent(
                        completedTasks = workspace.completedTasks,
                        attempts = attempts,
                        onAttemptClick = onAttemptClick,
                        onCreateClass = if (workspace.classTabs.isEmpty()) ({ showCreateClassDialog = true }) else null,
                        onJoinClass = if (workspace.classTabs.isEmpty()) ({ showJoinClassDialog = true }) else null,
                    )
                }
            }
        }
    }

    val activeUser = currentUser
    if (showCreateClassDialog && activeUser != null) {
        CreateClassDialog(
            onDismiss = { showCreateClassDialog = false },
            onCreate = { name, desc ->
                scope.launch {
                    val created = container.createClass(activeUser.id, name, desc)
                    showCreateClassDialog = false
                    selectedTabIndex = 0
                    snackbarHostState.showSnackbar("Created \"${created.name}\" • Code: ${created.joinCode}")
                }
            },
        )
    }

    if (showJoinClassDialog && activeUser != null) {
        JoinClassDialog(
            onDismiss = { showJoinClassDialog = false },
            onJoin = { code, onError ->
                scope.launch {
                    try {
                        val joined = container.joinClassByCode(activeUser.id, code)
                        showJoinClassDialog = false
                        selectedTabIndex = 0
                        snackbarHostState.showSnackbar("Joined \"${joined.name}\"")
                    } catch (e: IllegalArgumentException) {
                        onError(e.message ?: "Invalid code")
                    }
                }
            },
        )
    }

    val targetClassId = assignTaskClassId
    if (targetClassId != null && activeUser != null) {
        AssignTaskDialog(
            experiments = experiments,
            onDismiss = { assignTaskClassId = null },
            onAssign = { exp, title, instructions, targetScore, onError ->
                scope.launch {
                    try {
                        container.assignClassTask(
                            classId = targetClassId,
                            userId = activeUser.id,
                            experimentId = exp.id,
                            experimentTitle = exp.title,
                            title = title,
                            instructions = instructions,
                            targetScore = targetScore,
                        )
                        assignTaskClassId = null
                        snackbarHostState.showSnackbar("Task \"$title\" assigned")
                    } catch (e: IllegalArgumentException) {
                        onError(e.message ?: "Validation error")
                    }
                }
            },
        )
    }
}

@Composable
private fun UnauthenticatedJournalState(
    onOpenAuth: () -> Unit,
    attempts: List<ExperimentAttempt>,
    onAttemptClick: (Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                ) {
                    Text(
                        text = "Sign in to use Classes & Tasks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Create classes with 6-character invite codes, join with a code, assign virtual lab experiments, and track completed tasks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) {
                        Text("Sign In / Create Account")
                    }
                }
            }
        }
        if (attempts.isNotEmpty()) {
            item {
                Text("Local Lab Attempts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(attempts, key = { it.id }) { attempt ->
                ItemCard(
                    title = attempt.experimentTitle,
                    subtitle = attempt.summary,
                    caption = "Score: ${attempt.score}/100",
                    onClick = { onAttemptClick(attempt.id) },
                )
            }
        }
    }
}

@Composable
private fun EmptyClassesState(
    onCreateClass: () -> Unit,
    onJoinClass: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppTheme.spacing.l),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No classes yet",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Create your own class to share an invite code and assign lab tasks, or join an existing class with a 6-character code.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onCreateClass, modifier = Modifier.fillMaxWidth()) {
            Text("Create Class")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onJoinClass, modifier = Modifier.fillMaxWidth()) {
            Text("Join with Code")
        }
    }
}

@Composable
private fun ClassTabContent(
    classTab: JournalClassTab,
    isCreator: Boolean,
    onCopyCode: (String) -> Unit,
    onCreateTask: () -> Unit,
    onLaunchTask: (experimentId: Int, taskId: String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = classTab.labClass.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (classTab.labClass.description.isNotBlank()) {
                                Text(
                                    text = classTab.labClass.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp),
                            ) {
                                Text(
                                    text = classTab.labClass.joinCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(onClick = { onCopyCode(classTab.labClass.joinCode) }) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Code",
                                    )
                                }
                            }
                        }
                    }

                    if (isCreator) {
                        Button(
                            onClick = onCreateTask,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Add Task")
                        }
                    } else {
                        Text(
                            text = "Joined class • Only the class creator can add tasks.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Active Tasks Section (Top)
        if (classTab.pendingTasks.isEmpty()) {
            item {
                val emptyMsg = if (isCreator) {
                    "No active tasks in ${classTab.labClass.name}. Tap \"Add Task\" to assign a lab experiment."
                } else {
                    "No active tasks in ${classTab.labClass.name} right now."
                }
                Text(
                    text = emptyMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = AppTheme.spacing.s),
                )
            }
        } else {
            item {
                Text(
                    text = "Active Tasks (${classTab.pendingTasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(classTab.pendingTasks, key = { it.task.id }) { item ->
                val targetText = item.task.targetScore?.let { " • Goal: ≥$it%" } ?: ""
                val subtitle = buildString {
                    append("Lab: ${item.task.experimentTitle}$targetText")
                    if (item.task.instructions.isNotBlank()) {
                        append("\n${item.task.instructions}")
                    }
                }
                ItemCard(
                    title = item.task.title,
                    subtitle = subtitle,
                    caption = "Tap to start",
                    onClick = { onLaunchTask(item.task.experimentId, item.task.id) },
                )
            }
        }

        // Member Results Section (Grouped by Experiment)
        if (classTab.memberResultsByExperiment.isNotEmpty()) {
            item {
                Spacer(Modifier.height(AppTheme.spacing.s))
                Text(
                    text = "Member Results",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(
                items = classTab.memberResultsByExperiment,
                key = { "results-${classTab.labClass.id}-${it.experimentId}" },
            ) { group ->
                ExperimentSubmissionSectionCard(group = group)
            }
        }
    }
}

@Composable
private fun ExperimentSubmissionSectionCard(group: ExperimentSubmissionGroup) {
    var expanded by remember(group.experimentId) { mutableStateOf(true) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(AppTheme.spacing.m),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.experimentTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "${group.submissions.size} completed",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            if (expanded) {
                HorizontalDivider()
                if (group.submissions.isEmpty()) {
                    Text(
                        text = "No completions yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(AppTheme.spacing.m),
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(AppTheme.spacing.m),
                        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                    ) {
                        group.submissions.forEach { sub ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${sub.username}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = sub.experimentTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "${sub.score}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedTabContent(
    completedTasks: List<ClassTaskWithStatus>,
    attempts: List<ExperimentAttempt>,
    onAttemptClick: (Int) -> Unit,
    onCreateClass: (() -> Unit)?,
    onJoinClass: (() -> Unit)?,
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
    ) {
        if (onCreateClass != null && onJoinClass != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                ) {
                    Button(onClick = onCreateClass, modifier = Modifier.weight(1f)) {
                        Text("Create Class")
                    }
                    OutlinedButton(onClick = onJoinClass, modifier = Modifier.weight(1f)) {
                        Text("Join with Code")
                    }
                }
            }
        }

        if (completedTasks.isNotEmpty()) {
            item {
                Text(
                    text = "Completed Class Tasks (${completedTasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(completedTasks, key = { it.task.id }) { item ->
                val comp = item.completion
                val dateText = comp?.let { dateFormat.format(Date(it.completedAtMillis)) } ?: ""
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(AppTheme.spacing.m),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.task.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = item.className,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = "Lab: ${item.task.experimentTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (comp != null) {
                            Text(
                                text = "Score: ${comp.score}/100 • Accuracy: ${comp.accuracyPercent}% • $dateText",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        if (attempts.isNotEmpty()) {
            item {
                Text(
                    text = "Lab Attempt History (${attempts.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(attempts, key = { it.id }) { attempt ->
                ItemCard(
                    title = attempt.experimentTitle,
                    subtitle = attempt.summary,
                    caption = "Score: ${attempt.score}/100",
                    onClick = { onAttemptClick(attempt.id) },
                )
            }
        } else if (completedTasks.isEmpty()) {
            item {
                EmptyState(message = "No completed tasks or lab attempts yet.")
            }
        }
    }
}

@Composable
private fun CreateClassDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Class") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Class Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length < 2) {
                        error = "Class name must be at least 2 characters"
                    } else {
                        onCreate(name, description)
                    }
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun JoinClassDialog(
    onDismiss: () -> Unit,
    onJoin: (code: String, onError: (String) -> Unit) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Class with Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase(); error = null },
                    label = { Text("6-character Code (e.g. K4P9M2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onJoin(code) { error = it } }) { Text("Join") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AssignTaskDialog(
    experiments: List<Experiment>,
    onDismiss: () -> Unit,
    onAssign: (Experiment, String, String, Int?, (String) -> Unit) -> Unit,
) {
    var selectedExp by remember(experiments) { mutableStateOf(experiments.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var targetScoreText by remember { mutableStateOf("80") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Class Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
                Text("Select Virtual Lab Experiment", style = MaterialTheme.typography.labelLarge)
                if (experiments.isEmpty()) {
                    Text(
                        text = "No experiments loaded yet. Open the Experiments tab first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.xs),
                    ) {
                        experiments.forEach { exp ->
                            FilterChip(
                                selected = selectedExp?.id == exp.id,
                                onClick = {
                                    selectedExp = exp
                                    if (title.isBlank()) title = exp.title
                                },
                                label = { Text(exp.title) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Task Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetScoreText,
                    onValueChange = { targetScoreText = it; error = null },
                    label = { Text("Target Score 1–100 (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedExp != null,
                onClick = {
                    val exp = selectedExp ?: return@Button
                    val target = targetScoreText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                    if (targetScoreText.isNotBlank() && target == null) {
                        error = "Target score must be a number"
                    } else {
                        onAssign(exp, title, instructions, target) { error = it }
                    }
                },
            ) { Text("Assign") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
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
