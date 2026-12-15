package com.example.chemicslab.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExperimentDao {
    @Query("SELECT * FROM experiments ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ExperimentEntity>>

    @Query("SELECT * FROM experiments WHERE id = :id")
    fun observeById(id: Int): Flow<ExperimentEntity?>

    @Query("SELECT * FROM experiments WHERE id = :id")
    suspend fun getById(id: Int): ExperimentEntity?

    @Query("SELECT * FROM experiments WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): ExperimentEntity?

    @Query("SELECT * FROM experiments WHERE syncStatus = 'PENDING'")
    suspend fun getPending(): List<ExperimentEntity>

    @Upsert
    suspend fun upsert(item: ExperimentEntity)

    @Upsert
    suspend fun upsertAll(items: List<ExperimentEntity>)

    // Статус змінюється, лише якщо запис не редагували під час надсилання
    @Query("UPDATE experiments SET syncStatus = 'SYNCED' WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: Int, updatedAt: Long)

    @Query("DELETE FROM experiments WHERE id = :id")
    suspend fun deleteById(id: Int)
}
