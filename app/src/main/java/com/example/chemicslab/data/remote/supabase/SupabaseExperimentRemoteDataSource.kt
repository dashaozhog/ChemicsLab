package com.example.chemicslab.data.remote.supabase

import com.example.chemicslab.data.remote.DataError
import com.example.chemicslab.data.remote.ExperimentRemoteDataSource
import com.example.chemicslab.data.remote.dto.ExperimentDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.github.jan.supabase.postgrest.from

/**
 * Supabase Postgrest implementation of [ExperimentRemoteDataSource].
 */
class SupabaseExperimentRemoteDataSource(
    private val client: SupabaseClient,
) : ExperimentRemoteDataSource {

    override suspend fun fetchExperiments(): List<ExperimentDto> =
        mapSupabase { client.from("experiments").select().decodeList<ExperimentDto>() }

    override suspend fun pushExperiment(item: ExperimentDto) {
        mapSupabase { client.from("experiments").upsert(item) }
    }

    override suspend fun deleteExperiment(remoteId: String) {
        mapSupabase {
            client.from("experiments").delete {
                filter { eq("id", remoteId) }
            }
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
}
