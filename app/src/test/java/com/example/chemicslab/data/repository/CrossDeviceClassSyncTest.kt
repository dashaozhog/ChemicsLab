package com.example.chemicslab.data.repository

import com.example.chemicslab.data.local.ClassDao
import com.example.chemicslab.data.local.ClassEntity
import com.example.chemicslab.data.local.ClassMembershipEntity
import com.example.chemicslab.data.local.ClassSubmissionRow
import com.example.chemicslab.data.local.ClassTaskEntity
import com.example.chemicslab.data.local.TaskCompletionEntity
import com.example.chemicslab.data.local.UserDao
import com.example.chemicslab.data.local.UserEntity
import com.example.chemicslab.data.remote.ClassAndUserRemoteDataSource
import com.example.chemicslab.data.remote.DataError
import com.example.chemicslab.data.remote.dto.ClassMembershipDto
import com.example.chemicslab.data.remote.dto.ClassTaskDto
import com.example.chemicslab.data.remote.dto.LabClassDto
import com.example.chemicslab.data.remote.dto.TaskCompletionDto
import com.example.chemicslab.data.remote.dto.UserDto
import com.example.chemicslab.domain.model.ClassTask
import com.example.chemicslab.domain.model.LabClass
import com.example.chemicslab.domain.model.TaskCompletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryUserDao : UserDao {
    private val users = MutableStateFlow<Map<String, UserEntity>>(emptyMap())

    override fun observeById(id: String): Flow<UserEntity?> = users.map { it[id] }
    override suspend fun getById(id: String): UserEntity? = users.value[id]
    override suspend fun findByUsername(username: String): UserEntity? =
        users.value.values.firstOrNull { it.username.equals(username, ignoreCase = true) }

    override suspend fun insert(user: UserEntity) {
        users.update { it + (user.id to user) }
    }

    override suspend fun upsert(user: UserEntity) {
        users.update { it + (user.id to user) }
    }

    override suspend fun upsertAll(users: List<UserEntity>) {
        this.users.update { current -> current + users.associateBy { it.id } }
    }
}

private class InMemoryClassDao(private val userDao: InMemoryUserDao) : ClassDao {
    private val classes = MutableStateFlow<Map<String, ClassEntity>>(emptyMap())
    private val memberships = MutableStateFlow<List<ClassMembershipEntity>>(emptyList())
    private val tasks = MutableStateFlow<Map<String, ClassTaskEntity>>(emptyMap())
    private val completions = MutableStateFlow<Map<Pair<String, String>, TaskCompletionEntity>>(emptyMap())

    override fun observeClassesForUser(userId: String): Flow<List<ClassEntity>> =
        combine(classes, memberships) { clsMap, memList ->
            memList.filter { it.userId == userId }
                .sortedByDescending { it.joinedAtMillis }
                .mapNotNull { clsMap[it.classId] }
        }

    override fun observeTasksForUserClasses(userId: String): Flow<List<ClassTaskEntity>> =
        combine(tasks, memberships) { taskMap, memList ->
            val classIds = memList.filter { it.userId == userId }.map { it.classId }.toSet()
            taskMap.values
                .filter { it.classId in classIds }
                .sortedByDescending { it.createdAtMillis }
        }

    override fun observeCompletionsForUser(userId: String): Flow<List<TaskCompletionEntity>> =
        completions.map { map ->
            map.values
                .filter { it.userId == userId }
                .sortedByDescending { it.completedAtMillis }
        }

    override fun observeSubmissionsForUserClasses(userId: String): Flow<List<ClassSubmissionRow>> =
        combine(completions, tasks, memberships) { compMap, taskMap, memList ->
            val myClassIds = memList.filter { it.userId == userId }.map { it.classId }.toSet()
            val list = mutableListOf<ClassSubmissionRow>()
            for (c in compMap.values) {
                val task = taskMap[c.taskId] ?: continue
                if (task.classId !in myClassIds) continue
                val submitter = userDao.getById(c.userId) ?: continue
                list += ClassSubmissionRow(
                    classId = task.classId,
                    taskId = task.id,
                    experimentId = task.experimentId,
                    experimentTitle = task.experimentTitle,
                    taskTitle = task.title,
                    userId = c.userId,
                    username = submitter.username,
                    score = c.score,
                    accuracyPercent = c.accuracyPercent,
                    completedAtMillis = c.completedAtMillis,
                )
            }
            list.sortedByDescending { it.completedAtMillis }
        }

    override suspend fun findClassByCode(joinCode: String): ClassEntity? =
        classes.value.values.firstOrNull { it.joinCode.equals(joinCode, ignoreCase = true) }

    override suspend fun getClassById(classId: String): ClassEntity? = classes.value[classId]

    override suspend fun membershipCount(classId: String, userId: String): Int =
        memberships.value.count { it.classId == classId && it.userId == userId }

    override suspend fun insertClass(entity: ClassEntity) {
        classes.update { it + (entity.id to entity) }
    }

    override suspend fun upsertClasses(entities: List<ClassEntity>) {
        classes.update { current -> current + entities.associateBy { it.id } }
    }

    override suspend fun insertMembership(entity: ClassMembershipEntity) {
        memberships.update { current ->
            if (current.any { it.classId == entity.classId && it.userId == entity.userId }) current
            else current + entity
        }
    }

    override suspend fun upsertMemberships(entities: List<ClassMembershipEntity>) {
        memberships.update { current ->
            val byKey = current.associateBy { it.classId to it.userId }.toMutableMap()
            entities.forEach { byKey[it.classId to it.userId] = it }
            byKey.values.toList()
        }
    }

    override suspend fun insertTask(entity: ClassTaskEntity) {
        tasks.update { it + (entity.id to entity) }
    }

    override suspend fun upsertTasks(entities: List<ClassTaskEntity>) {
        tasks.update { current -> current + entities.associateBy { it.id } }
    }

    override suspend fun upsertCompletions(entities: List<TaskCompletionEntity>) {
        completions.update { current ->
            current + entities.associateBy { it.taskId to it.userId }
        }
    }

    override suspend fun getTaskById(taskId: String): ClassTaskEntity? = tasks.value[taskId]

    override suspend fun getPendingTasksForExperiment(userId: String, experimentId: Int): List<ClassTaskEntity> {
        val myClassIds = memberships.value.filter { it.userId == userId }.map { it.classId }.toSet()
        return tasks.value.values.filter { task ->
            task.classId in myClassIds &&
                task.experimentId == experimentId &&
                !completions.value.containsKey(task.id to userId)
        }
    }

    override suspend fun upsertCompletion(entity: TaskCompletionEntity) {
        completions.update { it + ((entity.taskId to entity.userId) to entity) }
    }
}

private class FakeClassAndUserRemoteDataSource : ClassAndUserRemoteDataSource {
    var shouldFail = false
    val users = linkedMapOf<String, UserDto>()
    val classes = linkedMapOf<String, LabClassDto>()
    val memberships = mutableListOf<ClassMembershipDto>()
    val tasks = linkedMapOf<String, ClassTaskDto>()
    val completions = linkedMapOf<Pair<String, String>, TaskCompletionDto>()

    private fun checkOnline() {
        if (shouldFail) throw DataError.NoConnection()
    }

    override suspend fun findUserByUsername(username: String): UserDto? {
        checkOnline()
        return users.values.firstOrNull { it.username.equals(username, ignoreCase = true) }
    }

    override suspend fun fetchUsersByIds(userIds: List<String>): List<UserDto> {
        checkOnline()
        val idSet = userIds.toSet()
        return users.values.filter { it.id in idSet }
    }

    override suspend fun pushUser(user: UserDto) {
        checkOnline()
        users[user.id] = user
    }

    override suspend fun findClassByCode(joinCode: String): LabClassDto? {
        checkOnline()
        return classes.values.firstOrNull { it.joinCode.equals(joinCode, ignoreCase = true) }
    }

    override suspend fun pushClass(labClass: LabClassDto) {
        checkOnline()
        classes[labClass.id] = labClass
    }

    override suspend fun pushMembership(membership: ClassMembershipDto) {
        checkOnline()
        memberships.removeAll { it.classId == membership.classId && it.userId == membership.userId }
        memberships += membership
    }

    override suspend fun fetchMembershipsForUser(userId: String): List<ClassMembershipDto> {
        checkOnline()
        return memberships.filter { it.userId == userId }
    }

    override suspend fun fetchClassesByIds(classIds: List<String>): List<LabClassDto> {
        checkOnline()
        val idSet = classIds.toSet()
        return classes.values.filter { it.id in idSet }
    }

    override suspend fun pushTask(task: ClassTaskDto) {
        checkOnline()
        tasks[task.id] = task
    }

    override suspend fun fetchTasksForClasses(classIds: List<String>): List<ClassTaskDto> {
        checkOnline()
        val idSet = classIds.toSet()
        return tasks.values.filter { it.classId in idSet }
    }

    override suspend fun pushCompletion(completion: TaskCompletionDto) {
        checkOnline()
        completions[completion.taskId to completion.userId] = completion
    }

    override suspend fun fetchCompletionsForTasks(taskIds: List<String>): List<TaskCompletionDto> {
        checkOnline()
        val idSet = taskIds.toSet()
        return completions.values.filter { it.taskId in idSet }
    }
}

class CrossDeviceClassSyncTest {

    @Test
    fun device2_findsRemoteClassByCode_joins_andSyncsTasksCompletionsAndSubmitters() = runTest {
        val remote = FakeClassAndUserRemoteDataSource()

        // Device 1 repositories & local DB
        val device1Users = InMemoryUserDao()
        val device1Classes = InMemoryClassDao(device1Users)
        val device1Repo = RoomClassRepository(device1Classes, device1Users, remote)

        // Device 1 creates user, class, task, and submits a completion
        val creator = UserDto("u1", "alex_chem", "hash1", 100L)
        remote.pushUser(creator)
        device1Users.upsert(UserEntity(creator.id, creator.username, creator.passwordHash, creator.createdAtMillis))

        val labClass = LabClass(
            id = "c1",
            name = "Physics 101",
            description = "Kinematics",
            joinCode = "K4P9M2",
            creatorId = "u1",
            createdAtMillis = 200L,
        )
        device1Repo.createClass(labClass)
        device1Repo.addMembership("c1", "u1", 201L)

        val task = ClassTask(
            id = "t1",
            classId = "c1",
            experimentId = 1,
            experimentTitle = "Density & Buoyancy",
            title = "Lab 1",
            instructions = "Float 50%",
            targetScore = 80,
            createdByUserId = "u1",
            createdAtMillis = 300L,
        )
        device1Repo.addTask(task)
        device1Repo.markTaskCompleted(
            TaskCompletion(
                taskId = "t1",
                userId = "u1",
                score = 94,
                accuracyPercent = 94.0,
                completedAtMillis = 400L,
            )
        )

        // Device 2 starts with completely empty local Room DAOs
        val device2Users = InMemoryUserDao()
        val device2Classes = InMemoryClassDao(device2Users)
        val device2Repo = RoomClassRepository(device2Classes, device2Users, remote)

        // Device 2 looks up the class by join code from Device 1
        val found = device2Repo.findClassByCode("k4p9m2")
        assertNotNull(found)
        assertEquals("Physics 101", found?.name)

        // Device 2 joins and syncs workspace
        device2Repo.addMembership("c1", "u2", 500L)
        device2Repo.refreshWorkspaceForUser("u2")

        val device2MyClasses = device2Repo.observeClassesForUser("u2").first()
        val device2Tasks = device2Repo.observeTasksForUserClasses("u2").first()
        val device2Submissions = device2Repo.observeSubmissionsForUserClasses("u2").first()

        assertEquals(listOf("Physics 101"), device2MyClasses.map { it.name })
        assertEquals(listOf("Lab 1"), device2Tasks.map { it.title })
        assertEquals(1, device2Submissions.size)
        assertEquals("alex_chem", device2Submissions.first().username)
        assertEquals(94, device2Submissions.first().score)
    }

    @Test
    fun offlineFallback_servesCachedRoomDataWithoutCrashingWhenRemoteFails() = runTest {
        val remote = FakeClassAndUserRemoteDataSource().apply { shouldFail = true }
        val userDao = InMemoryUserDao()
        val classDao = InMemoryClassDao(userDao)
        val repo = RoomClassRepository(classDao, userDao, remote)

        val cachedClass = LabClass(
            id = "c-local",
            name = "Offline Lab",
            description = "",
            joinCode = "OFF999",
            creatorId = "u1",
            createdAtMillis = 100L,
        )
        repo.createClass(cachedClass)
        repo.addMembership("c-local", "u1", 101L)

        val classes = repo.observeClassesForUser("u1").first()
        assertEquals(1, classes.size)
        assertEquals("Offline Lab", classes.first().name)
        assertTrue(remote.classes.isEmpty())
    }
}
