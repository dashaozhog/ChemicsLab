package com.example.chemicslab.data.remote.supabase

import com.example.chemicslab.data.remote.ClassAndUserRemoteDataSource
import com.example.chemicslab.data.remote.DataError
import com.example.chemicslab.data.remote.dto.ClassMembershipDto
import com.example.chemicslab.data.remote.dto.ClassTaskDto
import com.example.chemicslab.data.remote.dto.LabClassDto
import com.example.chemicslab.data.remote.dto.TaskCompletionDto
import com.example.chemicslab.data.remote.dto.UserDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.github.jan.supabase.postgrest.from

/**
 * Supabase Postgrest implementation of [ClassAndUserRemoteDataSource] enabling cross-device
 * user accounts, classes, tasks, and member result synchronization.
 */
class SupabaseClassAndUserRemoteDataSource(
    private val client: SupabaseClient,
) : ClassAndUserRemoteDataSource {

    override suspend fun findUserByUsername(username: String): UserDto? = mapSupabase {
        client.from(TABLE_USERS)
            .select {
                filter { ilike("username", username.trim()) }
            }
            .decodeSingleOrNull<UserDto>()
    }

    override suspend fun fetchUsersByIds(userIds: List<String>): List<UserDto> {
        if (userIds.isEmpty()) return emptyList()
        return mapSupabase {
            client.from(TABLE_USERS)
                .select {
                    filter { isIn("id", userIds.distinct()) }
                }
                .decodeList<UserDto>()
        }
    }

    override suspend fun pushUser(user: UserDto) {
        mapSupabase {
            client.from(TABLE_USERS).upsert(user)
        }
    }

    override suspend fun findClassByCode(joinCode: String): LabClassDto? = mapSupabase {
        client.from(TABLE_CLASSES)
            .select {
                filter { ilike("join_code", joinCode.trim()) }
            }
            .decodeSingleOrNull<LabClassDto>()
    }

    override suspend fun pushClass(labClass: LabClassDto) {
        mapSupabase {
            client.from(TABLE_CLASSES).upsert(labClass)
        }
    }

    override suspend fun pushMembership(membership: ClassMembershipDto) {
        mapSupabase {
            client.from(TABLE_MEMBERSHIPS).upsert(membership)
        }
    }

    override suspend fun fetchMembershipsForUser(userId: String): List<ClassMembershipDto> = mapSupabase {
        client.from(TABLE_MEMBERSHIPS)
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeList<ClassMembershipDto>()
    }

    override suspend fun fetchClassesByIds(classIds: List<String>): List<LabClassDto> {
        if (classIds.isEmpty()) return emptyList()
        return mapSupabase {
            client.from(TABLE_CLASSES)
                .select {
                    filter { isIn("id", classIds.distinct()) }
                }
                .decodeList<LabClassDto>()
        }
    }

    override suspend fun pushTask(task: ClassTaskDto) {
        mapSupabase {
            client.from(TABLE_TASKS).upsert(task)
        }
    }

    override suspend fun fetchTasksForClasses(classIds: List<String>): List<ClassTaskDto> {
        if (classIds.isEmpty()) return emptyList()
        return mapSupabase {
            client.from(TABLE_TASKS)
                .select {
                    filter { isIn("class_id", classIds.distinct()) }
                }
                .decodeList<ClassTaskDto>()
        }
    }

    override suspend fun pushCompletion(completion: TaskCompletionDto) {
        mapSupabase {
            client.from(TABLE_COMPLETIONS).upsert(completion)
        }
    }

    override suspend fun fetchCompletionsForTasks(taskIds: List<String>): List<TaskCompletionDto> {
        if (taskIds.isEmpty()) return emptyList()
        return mapSupabase {
            client.from(TABLE_COMPLETIONS)
                .select {
                    filter { isIn("task_id", taskIds.distinct()) }
                }
                .decodeList<TaskCompletionDto>()
        }
    }

    private suspend fun <T> mapSupabase(block: suspend () -> T): T = try {
        block()
    } catch (e: UnauthorizedRestException) {
        throw DataError.Unauthorized(e)
    } catch (e: RestException) {
        throw DataError.Server(e.statusCode, e)
    } catch (e: HttpRequestException) {
        throw DataError.NoConnection(e)
    }

    private companion object {
        const val TABLE_USERS = "lab_users"
        const val TABLE_CLASSES = "lab_classes"
        const val TABLE_MEMBERSHIPS = "lab_class_memberships"
        const val TABLE_TASKS = "lab_class_tasks"
        const val TABLE_COMPLETIONS = "lab_task_completions"
    }
}
