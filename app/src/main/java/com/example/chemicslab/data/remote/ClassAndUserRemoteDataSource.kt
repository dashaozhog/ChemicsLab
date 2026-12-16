package com.example.chemicslab.data.remote

import com.example.chemicslab.data.remote.dto.ClassMembershipDto
import com.example.chemicslab.data.remote.dto.ClassTaskDto
import com.example.chemicslab.data.remote.dto.LabClassDto
import com.example.chemicslab.data.remote.dto.TaskCompletionDto
import com.example.chemicslab.data.remote.dto.UserDto

interface ClassAndUserRemoteDataSource {
    suspend fun findUserByUsername(username: String): UserDto?
    suspend fun fetchUsersByIds(userIds: List<String>): List<UserDto>
    suspend fun pushUser(user: UserDto)

    suspend fun findClassByCode(joinCode: String): LabClassDto?
    suspend fun pushClass(labClass: LabClassDto)
    suspend fun pushMembership(membership: ClassMembershipDto)
    suspend fun fetchMembershipsForUser(userId: String): List<ClassMembershipDto>
    suspend fun fetchClassesByIds(classIds: List<String>): List<LabClassDto>

    suspend fun pushTask(task: ClassTaskDto)
    suspend fun fetchTasksForClasses(classIds: List<String>): List<ClassTaskDto>

    suspend fun pushCompletion(completion: TaskCompletionDto)
    suspend fun fetchCompletionsForTasks(taskIds: List<String>): List<TaskCompletionDto>
}
