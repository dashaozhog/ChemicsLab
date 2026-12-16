package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.ClassSubmission
import com.example.chemicslab.domain.model.ClassTask
import com.example.chemicslab.domain.model.LabClass
import com.example.chemicslab.domain.model.TaskCompletion
import com.example.chemicslab.domain.model.UserAccount
import com.example.chemicslab.domain.repository.ClassRepository
import com.example.chemicslab.domain.repository.UserRepository
import com.example.chemicslab.domain.security.InviteCodeGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeUserRepository : UserRepository {
    private val users = mutableMapOf<String, Pair<UserAccount, String>>() // id -> (user, hash)
    private val currentId = MutableStateFlow<String?>(null)

    override fun observeCurrentUser(): Flow<UserAccount?> =
        currentId.map { id -> id?.let { users[it]?.first } }

    override suspend fun getCurrentUser(): UserAccount? =
        currentId.value?.let { users[it]?.first }

    override suspend fun findByUsername(username: String): UserAccount? =
        users.values.firstOrNull { it.first.username.equals(username, ignoreCase = true) }?.first

    override suspend fun getPasswordHash(username: String): String? =
        users.values.firstOrNull { it.first.username.equals(username, ignoreCase = true) }?.second

    override suspend fun createUser(user: UserAccount, passwordHash: String) {
        users[user.id] = user to passwordHash
    }

    override suspend fun setCurrentUserId(userId: String?) {
        currentId.value = userId
    }
}

private class FakeClassRepository(
    private val usernamesById: Map<String, String> = emptyMap(),
) : ClassRepository {
    private val classes = MutableStateFlow<List<LabClass>>(emptyList())
    private val memberships = MutableStateFlow<Set<Pair<String, String>>>(emptySet()) // (classId, userId)
    private val tasks = MutableStateFlow<List<ClassTask>>(emptyList())
    private val completions = MutableStateFlow<List<TaskCompletion>>(emptyList())

    override fun observeClassesForUser(userId: String): Flow<List<LabClass>> =
        memberships.map { mems ->
            val joinedIds = mems.filter { it.second == userId }.map { it.first }.toSet()
            classes.value.filter { it.id in joinedIds }
        }

    override fun observeTasksForUserClasses(userId: String): Flow<List<ClassTask>> =
        tasks.map { all ->
            val joinedIds = memberships.value.filter { it.second == userId }.map { it.first }.toSet()
            all.filter { it.classId in joinedIds }
        }

    override fun observeCompletionsForUser(userId: String): Flow<List<TaskCompletion>> =
        completions.map { all -> all.filter { it.userId == userId } }

    override fun observeSubmissionsForUserClasses(userId: String): Flow<List<ClassSubmission>> =
        completions.map { all ->
            val joinedIds = memberships.value.filter { it.second == userId }.map { it.first }.toSet()
            val tasksById = tasks.value.associateBy { it.id }
            all.mapNotNull { comp ->
                val task = tasksById[comp.taskId] ?: return@mapNotNull null
                if (task.classId !in joinedIds) return@mapNotNull null
                ClassSubmission(
                    classId = task.classId,
                    taskId = task.id,
                    experimentId = task.experimentId,
                    experimentTitle = task.experimentTitle,
                    taskTitle = task.title,
                    userId = comp.userId,
                    username = usernamesById[comp.userId] ?: comp.userId,
                    score = comp.score,
                    accuracyPercent = comp.accuracyPercent,
                    completedAtMillis = comp.completedAtMillis,
                )
            }
        }

    override suspend fun findClassByCode(joinCode: String): LabClass? =
        classes.value.firstOrNull { it.joinCode.equals(joinCode, ignoreCase = true) }

    override suspend fun getClassById(classId: String): LabClass? =
        classes.value.firstOrNull { it.id == classId }

    override suspend fun isMember(classId: String, userId: String): Boolean =
        (classId to userId) in memberships.value

    override suspend fun createClass(labClass: LabClass) {
        classes.update { it + labClass }
    }

    override suspend fun addMembership(classId: String, userId: String, joinedAtMillis: Long) {
        memberships.update { it + (classId to userId) }
    }

    override suspend fun addTask(task: ClassTask) {
        tasks.update { it + task }
    }

    override suspend fun getTaskById(taskId: String): ClassTask? =
        tasks.value.firstOrNull { it.id == taskId }

    override suspend fun getPendingTasksForExperiment(userId: String, experimentId: Int): List<ClassTask> {
        val joinedIds = memberships.value.filter { it.second == userId }.map { it.first }.toSet()
        val doneIds = completions.value.filter { it.userId == userId }.map { it.taskId }.toSet()
        return tasks.value.filter {
            it.classId in joinedIds && it.experimentId == experimentId && it.id !in doneIds
        }
    }

    override suspend fun markTaskCompleted(completion: TaskCompletion) {
        completions.update { list ->
            list.filterNot { it.taskId == completion.taskId && it.userId == completion.userId } + completion
        }
    }
}

class ClassAndAuthUseCasesTest {

    @Test
    fun `invite code generator produces unique 6-char codes without ambiguous chars`() {
        val generated = (1..200).map { InviteCodeGenerator.generate() }.toSet()
        assertTrue("Expected nearly all codes unique", generated.size >= 198)
        for (code in generated) {
            assertEquals(6, code.length)
            assertFalse(code.contains('0'))
            assertFalse(code.contains('O'))
            assertFalse(code.contains('1'))
            assertFalse(code.contains('I'))
        }
    }

    @Test
    fun `register hashes password with salt, rejects duplicates, and authenticates on login`() = runTest {
        val userRepo = FakeUserRepository()
        val register = RegisterUserUseCase(userRepo)
        val login = LoginUserUseCase(userRepo)
        val logout = LogoutUserUseCase(userRepo)

        val alice = register("alice_lab", "secret123")
        val storedHash = checkNotNull(userRepo.getPasswordHash("alice_lab"))
        assertNotEquals("secret123", storedHash)
        assertTrue(storedHash.contains(":"))
        assertEquals(alice.id, userRepo.getCurrentUser()?.id)

        // Duplicate username rejected
        val dupError = runCatching { register("alice_lab", "other456") }.exceptionOrNull()
        assertTrue(dupError is IllegalArgumentException)

        // Logout & wrong password rejected
        logout()
        assertEquals(null, userRepo.getCurrentUser())
        val wrongPass = runCatching { login("alice_lab", "wrong") }.exceptionOrNull()
        assertTrue(wrongPass is IllegalArgumentException)

        // Valid login restores session
        val loggedIn = login("alice_lab", "secret123")
        assertEquals(alice.id, loggedIn.id)
    }

    @Test
    fun `join class by code enrolls member, rejects invalid code and duplicates`() = runTest {
        val classRepo = FakeClassRepository()
        val createClass = CreateClassUseCase(classRepo)
        val joinClass = JoinClassByCodeUseCase(classRepo)

        val labClass = createClass(creatorId = "u1", className = "Physics 9A")
        assertTrue(classRepo.isMember(labClass.id, "u1"))

        // Invalid code fails
        assertTrue(runCatching { joinClass("u2", "ZZZZZZ") }.exceptionOrNull() is IllegalArgumentException)

        // Valid code enrolls user u2 (case-insensitive with hyphen)
        val formattedCode = "${labClass.joinCode.take(3)}-${labClass.joinCode.drop(3)}".lowercase()
        val joined = joinClass("u2", formattedCode)
        assertEquals(labClass.id, joined.id)
        assertTrue(classRepo.isMember(labClass.id, "u2"))

        // Duplicate enrollment fails
        assertTrue(runCatching { joinClass("u2", labClass.joinCode) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `completing linked experiment moves task from class tab to Completed tab`() = runTest {
        val userRepo = FakeUserRepository()
        val classRepo = FakeClassRepository()
        val register = RegisterUserUseCase(userRepo)
        val createClass = CreateClassUseCase(classRepo)
        val assignTask = AssignClassTaskUseCase(classRepo)
        val completeTask = CompleteClassTaskUseCase(userRepo, classRepo, clock = { 5_000L })
        val observeJournal = ObserveJournalWorkspaceUseCase(classRepo)

        val user = register("daria", "pass1234")
        val labClass = createClass(user.id, "Chem 10B", "Weekly labs")
        val task = assignTask(
            classId = labClass.id,
            userId = user.id,
            experimentId = 9,
            experimentTitle = "Density & Buoyancy Lab",
            title = "Find 50% floating block",
            targetScore = 80,
        )

        // Before completion: task is in class tab, Completed tab is empty
        val before = observeJournal(user.id).first()
        assertEquals(1, before.classTabs.size)
        assertEquals(1, before.classTabs.first().pendingTasks.size)
        assertEquals(0, before.completedTasks.size)

        // Complete linked experiment
        val markedCount = completeTask(
            experimentId = 9,
            score = 100,
            accuracyPercent = 100.0,
            taskId = task.id,
        )
        assertEquals(1, markedCount)

        // After completion: task moved from Class tab to Completed tab with score & timestamp
        val after = observeJournal(user.id).first()
        assertEquals(0, after.classTabs.first().pendingTasks.size)
        assertEquals(1, after.completedTasks.size)
        val done = after.completedTasks.first()
        assertEquals(task.id, done.task.id)
        assertEquals("Chem 10B", done.className)
        assertEquals(100, done.completion?.score)
        assertEquals(5_000L, done.completion?.completedAtMillis)
    }

    @Test
    fun `joined member cannot create tasks, only class creator can`() = runTest {
        val classRepo = FakeClassRepository()
        val createClass = CreateClassUseCase(classRepo)
        val joinClass = JoinClassByCodeUseCase(classRepo)
        val assignTask = AssignClassTaskUseCase(classRepo)

        val labClass = createClass(creatorId = "creator-1", className = "Physics 10A")
        joinClass(userId = "member-2", rawCode = labClass.joinCode)

        // Joined member is rejected
        val err = runCatching {
            assignTask(
                classId = labClass.id,
                userId = "member-2",
                experimentId = 10,
                experimentTitle = "States of Matter",
                title = "Unauthorized task",
            )
        }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)

        // Creator succeeds
        val created = assignTask(
            classId = labClass.id,
            userId = "creator-1",
            experimentId = 10,
            experimentTitle = "States of Matter",
            title = "Authorized task",
        )
        assertEquals("creator-1", created.createdByUserId)
    }

    @Test
    fun `member results are grouped by assigned experiment including empty groups`() = runTest {
        val classRepo = FakeClassRepository(
            usernamesById = mapOf("creator-1" to "prof_daria", "member-2" to "alex_chem")
        )
        val createClass = CreateClassUseCase(classRepo)
        val joinClass = JoinClassByCodeUseCase(classRepo)
        val assignTask = AssignClassTaskUseCase(classRepo)
        val observeJournal = ObserveJournalWorkspaceUseCase(classRepo)

        val labClass = createClass(creatorId = "creator-1", className = "Chem 10A")
        joinClass(userId = "member-2", rawCode = labClass.joinCode)

        val densityTask = assignTask(
            classId = labClass.id,
            userId = "creator-1",
            experimentId = 9,
            experimentTitle = "Density & Buoyancy Lab",
            title = "Buoyancy Check",
        )
        assignTask(
            classId = labClass.id,
            userId = "creator-1",
            experimentId = 10,
            experimentTitle = "States of Matter",
            title = "Steam Compression",
        )

        // Member completes Density task; nobody has completed States of Matter yet
        classRepo.markTaskCompleted(
            TaskCompletion(
                taskId = densityTask.id,
                userId = "member-2",
                score = 92,
                accuracyPercent = 92.0,
                completedAtMillis = 9_000L,
            )
        )

        val workspace = observeJournal("creator-1").first()
        val results = workspace.classTabs.first().memberResultsByExperiment
        assertEquals(2, results.size)

        val densityGroup = results.first { it.experimentId == 9 }
        assertEquals("Density & Buoyancy Lab", densityGroup.experimentTitle)
        assertEquals(1, densityGroup.submissions.size)
        assertEquals("alex_chem", densityGroup.submissions.first().username)
        assertEquals(92, densityGroup.submissions.first().score)

        val matterGroup = results.first { it.experimentId == 10 }
        assertEquals("States of Matter", matterGroup.experimentTitle)
        assertEquals(0, matterGroup.submissions.size)
    }
}
