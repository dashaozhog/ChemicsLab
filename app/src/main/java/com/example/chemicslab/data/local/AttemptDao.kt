package com.example.chemicslab.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AttemptDao {
    @Query("SELECT * FROM attempts ORDER BY completedAtMillis DESC")
    fun observeAll(): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE userId = :userId ORDER BY completedAtMillis DESC")
    fun observeByUser(userId: String): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts WHERE id = :id")
    fun observeById(id: Int): Flow<AttemptEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attempt: AttemptEntity): Long
}
