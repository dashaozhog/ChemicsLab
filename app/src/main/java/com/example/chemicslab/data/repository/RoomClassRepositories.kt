package com.example.chemicslab.data.repository

import android.content.Context
import com.example.chemicslab.data.local.ClassDao
import com.example.chemicslab.data.local.ClassEntity
import com.example.chemicslab.data.local.ClassMembershipEntity
import com.example.chemicslab.data.local.ClassTaskEntity
import com.example.chemicslab.data.local.TaskCompletionEntity
import com.example.chemicslab.data.local.UserDao
import com.example.chemicslab.data.local.UserEntity
import com.example.chemicslab.data.remote.ClassAndUserRemoteDataSource
import com.example.chemicslab.data.remote.dto.ClassMembershipDto
import com.example.chemicslab.data.remote.dto.ClassTaskDto
import com.example.chemicslab.data.remote.dto.LabClassDto
import com.example.chemicslab.data.remote.dto.TaskCompletionDto
import com.example.chemicslab.data.remote.dto.UserDto
import com.example.chemicslab.data.remote.safeCall
import com.example.chemicslab.domain.model.ClassSubmission
import com.example.chemicslab.domain.model.ClassTask
import com.example.chemicslab.domain.model.LabClass
import com.example.chemicslab.domain.model.TaskCompletion
import com.example.chemicslab.domain.model.UserAccount
import com.example.chemicslab.domain.repository.ClassRepository
import com.example.chemicslab.domain.repository.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoomUserRepository(
    context: Context,
    private val userDao: UserDao,
    private val remote: ClassAndUserRemoteDataSource? = null,
) : UserRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val currentUserId = MutableStateFlow(prefs.getString(KEY_USER_ID, null))

    override fun observeCurrentUser(): Flow<UserAccount?> = currentUserId.flatMapLatest { id ->
        if (id == null) flowOf(null) else userDao.observeById(id).map { it?.toDomain() }
    }

    override suspend fun getCurrentUser(): UserAccount? {
        val id = currentUserId.value ?: return null
        return userDao.getById(id)?.toDomain()
    }

    override suspend fun findByUsername(username: String): UserAccount? {
        val local = userDao.findByUsername(username)
        if (local != null) return local.toDomain()

        val remoteDto = safeCall { remote?.findUserByUsername(username) }.getOrNull() ?: return null
        val entity = remoteDto.toEntity()
        userDao.upsert(entity)
        return entity.toDomain()
    }

    override suspend fun getPasswordHash(username: String): String? {
        val local = userDao.findByUsername(username)
        if (local != null) return local.passwordHash

        val remoteDto = safeCall { remote?.findUserByUsername(username) }.getOrNull() ?: return null
        val entity = remoteDto.toEntity()
        userDao.upsert(entity)
        return entity.passwordHash
    }

    override suspend fun createUser(user: UserAccount, passwordHash: String) {
        val entity = UserEntity(
            id = user.id,
            username = user.username,
            passwordHash = passwordHash,
            createdAtMillis = user.createdAtMillis,
        )
        userDao.upsert(entity)
        safeCall {
            remote?.pushUser(
                UserDto(
                    id = user.id,
                    username = user.username,
                    passwordHash = passwordHash,
                    createdAtMillis = user.createdAtMillis,
                )
            )
        }
    }

    override suspend fun setCurrentUserId(userId: String?) {
        prefs.edit().apply {
            if (userId == null) remove(KEY_USER_ID) else putString(KEY_USER_ID, userId)
        }.apply()
        currentUserId.value = userId
    }

    private fun UserDto.toEntity() = UserEntity(
        id = id,
        username = username,
        passwordHash = passwordHash,
        createdAtMillis = createdAtMillis,
    )

    private companion object {
        const val PREFS_NAME = "chemicslab_session"
        const val KEY_USER_ID = "current_user_id"
    }
}

class RoomClassRepository(
    private val classDao: ClassDao,
    private val userDao: UserDao? = null,
    private val remote: ClassAndUserRemoteDataSource? = null,
) : ClassRepository {

    override fun observeClassesForUser(userId: String): Flow<List<LabClass>> = channelFlow {
        if (remote != null) {
            launch { refreshWorkspaceForUser(userId) }
        }
        classDao.observeClassesForUser(userId)
            .map { list -> list.map { it.toDomain() } }
            .collect { send(it) }
    }

    override fun observeTasksForUserClasses(userId: String): Flow<List<ClassTask>> =
        classDao.observeTasksForUserClasses(userId).map { list -> list.map { it.toDomain() } }

    override fun observeCompletionsForUser(userId: String): Flow<List<TaskCompletion>> =
        classDao.observeCompletionsForUser(userId).map { list -> list.map { it.toDomain() } }

    override fun observeSubmissionsForUserClasses(userId: String): Flow<List<ClassSubmission>> =
        classDao.observeSubmissionsForUserClasses(userId).map { rows ->
            rows.map { r ->
                ClassSubmission(
                    classId = r.classId,
                    taskId = r.taskId,
                    experimentId = r.experimentId,
                    experimentTitle = r.experimentTitle,
                    taskTitle = r.taskTitle,
                    userId = r.userId,
                    username = r.username,
                    score = r.score,
                    accuracyPercent = r.accuracyPercent,
                    completedAtMillis = r.completedAtMillis,
                )
            }
        }

    override suspend fun findClassByCode(joinCode: String): LabClass? {
        val local = classDao.findClassByCode(joinCode)
        if (local != null) return local.toDomain()

        val remoteDto = safeCall { remote?.findClassByCode(joinCode) }.getOrNull() ?: return null
        val entity = remoteDto.toEntity()
        classDao.upsertClasses(listOf(entity))
        return entity.toDomain()
    }

    override suspend fun getClassById(classId: String): LabClass? {
        val local = classDao.getClassById(classId)
        if (local != null) return local.toDomain()

        val remoteDto = safeCall { remote?.fetchClassesByIds(listOf(classId)) }
            .getOrNull()
            ?.firstOrNull()
            ?: return null
        val entity = remoteDto.toEntity()
        classDao.upsertClasses(listOf(entity))
        return entity.toDomain()
    }

    override suspend fun isMember(classId: String, userId: String): Boolean =
        classDao.membershipCount(classId, userId) > 0

    override suspend fun createClass(labClass: LabClass) {
        classDao.upsertClasses(listOf(ClassEntity.fromDomain(labClass)))
        safeCall {
            remote?.pushClass(
                LabClassDto(
                    id = labClass.id,
                    name = labClass.name,
                    description = labClass.description,
                    joinCode = labClass.joinCode,
                    creatorId = labClass.creatorId,
                    createdAtMillis = labClass.createdAtMillis,
                )
            )
        }
    }

    override suspend fun addMembership(classId: String, userId: String, joinedAtMillis: Long) {
        classDao.insertMembership(ClassMembershipEntity(classId, userId, joinedAtMillis))
        safeCall {
            remote?.pushMembership(
                ClassMembershipDto(
                    classId = classId,
                    userId = userId,
                    joinedAtMillis = joinedAtMillis,
                )
            )
            refreshClassesByIds(listOf(classId))
        }
    }

    override suspend fun addTask(task: ClassTask) {
        classDao.upsertTasks(listOf(ClassTaskEntity.fromDomain(task)))
        safeCall {
            remote?.pushTask(
                ClassTaskDto(
                    id = task.id,
                    classId = task.classId,
                    experimentId = task.experimentId,
                    experimentTitle = task.experimentTitle,
                    title = task.title,
                    instructions = task.instructions,
                    targetScore = task.targetScore,
                    createdByUserId = task.createdByUserId,
                    createdAtMillis = task.createdAtMillis,
                )
            )
        }
    }

    override suspend fun getTaskById(taskId: String): ClassTask? =
        classDao.getTaskById(taskId)?.toDomain()

    override suspend fun getPendingTasksForExperiment(userId: String, experimentId: Int): List<ClassTask> =
        classDao.getPendingTasksForExperiment(userId, experimentId).map { it.toDomain() }

    override suspend fun markTaskCompleted(completion: TaskCompletion) {
        classDao.upsertCompletion(TaskCompletionEntity.fromDomain(completion))
        safeCall {
            remote?.pushCompletion(
                TaskCompletionDto(
                    taskId = completion.taskId,
                    userId = completion.userId,
                    score = completion.score,
                    accuracyPercent = completion.accuracyPercent,
                    completedAtMillis = completion.completedAtMillis,
                )
            )
        }
    }

    suspend fun refreshWorkspaceForUser(userId: String): Result<Unit> = safeCall {
        val remoteSource = remote ?: return@safeCall
        val memberships = remoteSource.fetchMembershipsForUser(userId)
        if (memberships.isNotEmpty()) {
            classDao.upsertMemberships(
                memberships.map { ClassMembershipEntity(it.classId, it.userId, it.joinedAtMillis) }
            )
            val classIds = memberships.map { it.classId }.distinct()
            refreshClassesByIds(classIds)
        }
    }

    private suspend fun refreshClassesByIds(classIds: List<String>) {
        val remoteSource = remote ?: return
        if (classIds.isEmpty()) return

        val remoteClasses = remoteSource.fetchClassesByIds(classIds)
        if (remoteClasses.isNotEmpty()) {
            classDao.upsertClasses(remoteClasses.map { it.toEntity() })
        }

        val remoteTasks = remoteSource.fetchTasksForClasses(classIds)
        if (remoteTasks.isNotEmpty()) {
            classDao.upsertTasks(remoteTasks.map { it.toEntity() })
            val taskIds = remoteTasks.map { it.id }.distinct()
            val remoteCompletions = remoteSource.fetchCompletionsForTasks(taskIds)
            if (remoteCompletions.isNotEmpty()) {
                classDao.upsertCompletions(remoteCompletions.map { it.toEntity() })
                val submitterIds = remoteCompletions.map { it.userId }.distinct()
                if (userDao != null && submitterIds.isNotEmpty()) {
                    val users = remoteSource.fetchUsersByIds(submitterIds)
                    if (users.isNotEmpty()) {
                        userDao.upsertAll(
                            users.map { UserEntity(it.id, it.username, it.passwordHash, it.createdAtMillis) }
                        )
                    }
                }
            }
        }
    }

    private fun LabClassDto.toEntity() = ClassEntity(
        id = id,
        name = name,
        description = description,
        joinCode = joinCode,
        creatorId = creatorId,
        createdAtMillis = createdAtMillis,
    )

    private fun ClassTaskDto.toEntity() = ClassTaskEntity(
        id = id,
        classId = classId,
        experimentId = experimentId,
        experimentTitle = experimentTitle,
        title = title,
        instructions = instructions,
        targetScore = targetScore,
        createdByUserId = createdByUserId,
        createdAtMillis = createdAtMillis,
    )

    private fun TaskCompletionDto.toEntity() = TaskCompletionEntity(
        taskId = taskId,
        userId = userId,
        score = score,
        accuracyPercent = accuracyPercent,
        completedAtMillis = completedAtMillis,
    )
}
