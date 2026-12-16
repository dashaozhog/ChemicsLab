package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.ClassTask
import com.example.chemicslab.domain.model.ClassTaskWithStatus
import com.example.chemicslab.domain.model.ExperimentSubmissionGroup
import com.example.chemicslab.domain.model.JournalClassTab
import com.example.chemicslab.domain.model.JournalWorkspace
import com.example.chemicslab.domain.model.LabClass
import com.example.chemicslab.domain.model.TaskCompletion
import com.example.chemicslab.domain.model.UserAccount
import com.example.chemicslab.domain.repository.ClassRepository
import com.example.chemicslab.domain.repository.UserRepository
import com.example.chemicslab.domain.security.InviteCodeGenerator
import com.example.chemicslab.domain.security.PasswordHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class RegisterUserUseCase(
    private val userRepository: UserRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(username: String, password: String): UserAccount {
        val normalized = username.trim()
        require(normalized.length in 3..30) { "Username must be 3–30 characters" }
        require(normalized.all { it.isLetterOrDigit() || it == '_' || it == '.' }) {
            "Username can only contain letters, numbers, '_' or '.'"
        }
        require(password.length >= 4) { "Password must be at least 4 characters" }
        require(userRepository.findByUsername(normalized) == null) {
            "Username \"$normalized\" is already taken"
        }

        val user = UserAccount(
            id = UUID.randomUUID().toString(),
            username = normalized,
            createdAtMillis = clock(),
        )
        val hash = PasswordHasher.hash(password)
        userRepository.createUser(user, hash)
        userRepository.setCurrentUserId(user.id)
        return user
    }
}

class LoginUserUseCase(
    private val userRepository: UserRepository,
) {
    suspend operator fun invoke(username: String, password: String): UserAccount {
        val normalized = username.trim()
        require(normalized.isNotEmpty() && password.isNotEmpty()) {
            "Enter both username and password"
        }
        val user = userRepository.findByUsername(normalized)
            ?: throw IllegalArgumentException("Account \"$normalized\" not found")
        val storedHash = userRepository.getPasswordHash(normalized)
            ?: throw IllegalArgumentException("Invalid credentials")
        require(PasswordHasher.verify(password, storedHash)) {
            "Incorrect password"
        }
        userRepository.setCurrentUserId(user.id)
        return user
    }
}

class LogoutUserUseCase(
    private val userRepository: UserRepository,
) {
    suspend operator fun invoke() {
        userRepository.setCurrentUserId(null)
    }
}

class ObserveCurrentUserUseCase(
    private val userRepository: UserRepository,
) {
    operator fun invoke(): Flow<UserAccount?> = userRepository.observeCurrentUser()
}

class CreateClassUseCase(
    private val classRepository: ClassRepository,
    private val codeGenerator: () -> String = { InviteCodeGenerator.generate() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(
        creatorId: String,
        className: String,
        description: String = "",
    ): LabClass {
        val normalizedName = className.trim()
        require(normalizedName.length in 2..50) { "Class name must be 2–50 characters" }

        var code = InviteCodeGenerator.normalize(codeGenerator())
        var attempts = 0
        while (classRepository.findClassByCode(code) != null && attempts < 20) {
            code = InviteCodeGenerator.normalize(codeGenerator())
            attempts++
        }
        require(classRepository.findClassByCode(code) == null) {
            "Could not generate unique class code, please retry"
        }

        val now = clock()
        val labClass = LabClass(
            id = UUID.randomUUID().toString(),
            name = normalizedName,
            description = description.trim(),
            joinCode = code,
            creatorId = creatorId,
            createdAtMillis = now,
        )
        classRepository.createClass(labClass)
        classRepository.addMembership(labClass.id, creatorId, now)
        return labClass
    }
}

class JoinClassByCodeUseCase(
    private val classRepository: ClassRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(userId: String, rawCode: String): LabClass {
        val code = InviteCodeGenerator.normalize(rawCode)
        require(code.length == InviteCodeGenerator.CODE_LENGTH) {
            "Enter a valid 6-character class code"
        }
        val labClass = classRepository.findClassByCode(code)
            ?: throw IllegalArgumentException("Class with code \"$code\" not found")
        require(!classRepository.isMember(labClass.id, userId)) {
            "You are already enrolled in \"${labClass.name}\""
        }
        classRepository.addMembership(labClass.id, userId, clock())
        return labClass
    }
}

class AssignClassTaskUseCase(
    private val classRepository: ClassRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(
        classId: String,
        userId: String,
        experimentId: Int,
        experimentTitle: String,
        title: String,
        instructions: String = "",
        targetScore: Int? = null,
    ): ClassTask {
        val normalizedTitle = title.trim()
        require(normalizedTitle.length in 2..80) { "Task title must be 2–80 characters" }
        val labClass = classRepository.getClassById(classId)
            ?: throw IllegalArgumentException("Class not found")
        require(labClass.creatorId == userId) {
            "Only the class creator can create tasks. Create your own class to assign tasks."
        }
        if (targetScore != null) {
            require(targetScore in 1..100) { "Target score must be between 1 and 100" }
        }
        val task = ClassTask(
            id = UUID.randomUUID().toString(),
            classId = classId,
            experimentId = experimentId,
            experimentTitle = experimentTitle,
            title = normalizedTitle,
            instructions = instructions.trim(),
            targetScore = targetScore,
            createdByUserId = userId,
            createdAtMillis = clock(),
        )
        classRepository.addTask(task)
        return task
    }
}

class CompleteClassTaskUseCase(
    private val userRepository: UserRepository,
    private val classRepository: ClassRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /**
     * Marks either the explicitly launched [taskId] or any matching uncompleted class tasks
     * linked to [experimentId] as completed for the currently logged-in user.
     */
    suspend operator fun invoke(
        experimentId: Int,
        score: Int,
        accuracyPercent: Double,
        taskId: String? = null,
    ): Int {
        val user = userRepository.getCurrentUser() ?: return 0
        val now = clock()
        var completedCount = 0

        if (!taskId.isNullOrBlank()) {
            val task = classRepository.getTaskById(taskId)
            if (task != null) {
                classRepository.markTaskCompleted(
                    TaskCompletion(
                        taskId = task.id,
                        userId = user.id,
                        score = score,
                        accuracyPercent = accuracyPercent,
                        completedAtMillis = now,
                    )
                )
                completedCount++
            }
        }

        val matchingPending = classRepository.getPendingTasksForExperiment(user.id, experimentId)
        for (task in matchingPending) {
            if (task.id == taskId) continue
            classRepository.markTaskCompleted(
                TaskCompletion(
                    taskId = task.id,
                    userId = user.id,
                    score = score,
                    accuracyPercent = accuracyPercent,
                    completedAtMillis = now,
                )
            )
            completedCount++
        }
        return completedCount
    }
}

class ObserveJournalWorkspaceUseCase(
    private val classRepository: ClassRepository,
) {
    operator fun invoke(userId: String): Flow<JournalWorkspace> = combine(
        classRepository.observeClassesForUser(userId),
        classRepository.observeTasksForUserClasses(userId),
        classRepository.observeCompletionsForUser(userId),
        classRepository.observeSubmissionsForUserClasses(userId),
    ) { classes, tasks, completions, submissions ->
        val classNamesById = classes.associate { it.id to it.name }
        val completionByTaskId = completions.associateBy { it.taskId }

        val enriched = tasks.map { task ->
            ClassTaskWithStatus(
                task = task,
                className = classNamesById[task.classId] ?: "Class",
                completion = completionByTaskId[task.id],
            )
        }

        val tabs = classes.map { labClass ->
            val classTasks = tasks.filter { it.classId == labClass.id }
            val classSubmissions = submissions.filter { it.classId == labClass.id }
            val experimentsInClass = linkedMapOf<Int, String>()
            for (t in classTasks) {
                experimentsInClass.putIfAbsent(t.experimentId, t.experimentTitle)
            }
            val groupedResults = experimentsInClass.entries.map { (expId, expTitle) ->
                ExperimentSubmissionGroup(
                    experimentId = expId,
                    experimentTitle = expTitle,
                    submissions = classSubmissions
                        .filter { it.experimentId == expId }
                        .sortedByDescending { it.completedAtMillis },
                )
            }

            JournalClassTab(
                labClass = labClass,
                pendingTasks = enriched
                    .filter { it.task.classId == labClass.id && !it.isCompleted }
                    .sortedByDescending { it.task.createdAtMillis },
                memberResultsByExperiment = groupedResults,
            )
        }

        val completed = enriched
            .filter { it.isCompleted }
            .sortedByDescending { it.completion?.completedAtMillis ?: 0L }

        JournalWorkspace(
            classTabs = tabs,
            completedTasks = completed,
        )
    }
}
