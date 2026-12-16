package com.example.chemicslab.data.repository

import android.content.Context
import com.example.chemicslab.data.local.ClassDao
import com.example.chemicslab.data.local.ClassEntity
import com.example.chemicslab.data.local.ClassMembershipEntity
import com.example.chemicslab.data.local.ClassTaskEntity
import com.example.chemicslab.data.local.TaskCompletionEntity
import com.example.chemicslab.data.local.UserDao
import com.example.chemicslab.data.local.UserEntity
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class RoomUserRepository(
    context: Context,
    private val userDao: UserDao,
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

    override suspend fun findByUsername(username: String): UserAccount? =
        userDao.findByUsername(username)?.toDomain()

    override suspend fun getPasswordHash(username: String): String? =
        userDao.findByUsername(username)?.passwordHash

    override suspend fun createUser(user: UserAccount, passwordHash: String) {
        userDao.insert(
            UserEntity(
                id = user.id,
                username = user.username,
                passwordHash = passwordHash,
                createdAtMillis = user.createdAtMillis,
            )
        )
    }

    override suspend fun setCurrentUserId(userId: String?) {
        prefs.edit().apply {
            if (userId == null) remove(KEY_USER_ID) else putString(KEY_USER_ID, userId)
        }.apply()
        currentUserId.value = userId
    }

    private companion object {
        const val PREFS_NAME = "chemicslab_session"
        const val KEY_USER_ID = "current_user_id"
    }
}

class RoomClassRepository(
    private val classDao: ClassDao,
) : ClassRepository {

    override fun observeClassesForUser(userId: String): Flow<List<LabClass>> =
        classDao.observeClassesForUser(userId).map { list -> list.map { it.toDomain() } }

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

    override suspend fun findClassByCode(joinCode: String): LabClass? =
        classDao.findClassByCode(joinCode)?.toDomain()

    override suspend fun getClassById(classId: String): LabClass? =
        classDao.getClassById(classId)?.toDomain()

    override suspend fun isMember(classId: String, userId: String): Boolean =
        classDao.membershipCount(classId, userId) > 0

    override suspend fun createClass(labClass: LabClass) {
        classDao.insertClass(ClassEntity.fromDomain(labClass))
    }

    override suspend fun addMembership(classId: String, userId: String, joinedAtMillis: Long) {
        classDao.insertMembership(ClassMembershipEntity(classId, userId, joinedAtMillis))
    }

    override suspend fun addTask(task: ClassTask) {
        classDao.insertTask(ClassTaskEntity.fromDomain(task))
    }

    override suspend fun getTaskById(taskId: String): ClassTask? =
        classDao.getTaskById(taskId)?.toDomain()

    override suspend fun getPendingTasksForExperiment(userId: String, experimentId: Int): List<ClassTask> =
        classDao.getPendingTasksForExperiment(userId, experimentId).map { it.toDomain() }

    override suspend fun markTaskCompleted(completion: TaskCompletion) {
        classDao.upsertCompletion(TaskCompletionEntity.fromDomain(completion))
    }
}
