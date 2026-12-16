package com.example.chemicslab.domain.model

// Pure Kotlin: no android.* and no Compose imports.

data class UserAccount(
    val id: String,
    val username: String,
    val createdAtMillis: Long,
)

data class LabClass(
    val id: String,
    val name: String,
    val description: String,
    val joinCode: String,
    val creatorId: String,
    val createdAtMillis: Long,
)

data class ClassTask(
    val id: String,
    val classId: String,
    val experimentId: Int,
    val experimentTitle: String,
    val title: String,
    val instructions: String,
    val targetScore: Int? = null,
    val createdByUserId: String,
    val createdAtMillis: Long,
)

data class TaskCompletion(
    val taskId: String,
    val userId: String,
    val score: Int,
    val accuracyPercent: Double,
    val completedAtMillis: Long,
)

data class ClassTaskWithStatus(
    val task: ClassTask,
    val className: String,
    val completion: TaskCompletion? = null,
) {
    val isCompleted: Boolean
        get() = completion != null
}

data class ClassSubmission(
    val classId: String,
    val taskId: String,
    val experimentId: Int,
    val experimentTitle: String,
    val taskTitle: String,
    val userId: String,
    val username: String,
    val score: Int,
    val accuracyPercent: Double,
    val completedAtMillis: Long,
)

data class ExperimentSubmissionGroup(
    val experimentId: Int,
    val experimentTitle: String,
    val submissions: List<ClassSubmission>,
)

data class JournalClassTab(
    val labClass: LabClass,
    val pendingTasks: List<ClassTaskWithStatus>,
    val memberResultsByExperiment: List<ExperimentSubmissionGroup> = emptyList(),
)

data class JournalWorkspace(
    val classTabs: List<JournalClassTab>,
    val completedTasks: List<ClassTaskWithStatus>,
)
