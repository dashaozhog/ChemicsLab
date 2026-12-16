package com.example.chemicslab.domain.repository

import com.example.chemicslab.domain.model.ClassSubmission
import com.example.chemicslab.domain.model.ClassTask
import com.example.chemicslab.domain.model.LabClass
import com.example.chemicslab.domain.model.TaskCompletion
import com.example.chemicslab.domain.model.UserAccount
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun observeCurrentUser(): Flow<UserAccount?>
    suspend fun getCurrentUser(): UserAccount?
    suspend fun findByUsername(username: String): UserAccount?
    suspend fun getPasswordHash(username: String): String?
    suspend fun createUser(user: UserAccount, passwordHash: String)
    suspend fun setCurrentUserId(userId: String?)
}

interface ClassRepository {
    fun observeClassesForUser(userId: String): Flow<List<LabClass>>
    fun observeTasksForUserClasses(userId: String): Flow<List<ClassTask>>
    fun observeCompletionsForUser(userId: String): Flow<List<TaskCompletion>>
    fun observeSubmissionsForUserClasses(userId: String): Flow<List<ClassSubmission>>
    suspend fun findClassByCode(joinCode: String): LabClass?
    suspend fun getClassById(classId: String): LabClass?
    suspend fun isMember(classId: String, userId: String): Boolean
    suspend fun createClass(labClass: LabClass)
    suspend fun addMembership(classId: String, userId: String, joinedAtMillis: Long)
    suspend fun addTask(task: ClassTask)
    suspend fun getTaskById(taskId: String): ClassTask?
    suspend fun getPendingTasksForExperiment(userId: String, experimentId: Int): List<ClassTask>
    suspend fun markTaskCompleted(completion: TaskCompletion)
}
