package com.example.wellstride.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RunDao {

    @Insert
    suspend fun insert(session: RunSession): Long

    @Update
    suspend fun update(session: RunSession)

    @Query("DELETE FROM run_sessions WHERE id = :id")
    suspend fun delete(id: Int)

    /** `id DESC` là tie-breaker bắt buộc: 2 buổi cùng `dateMillis` vẫn ra thứ tự xác định. */
    @Query("SELECT * FROM run_sessions ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<RunSession>>

    @Query("SELECT * FROM run_sessions ORDER BY dateMillis DESC, id DESC LIMIT 1")
    suspend fun getLatest(): RunSession?

    @Query("SELECT * FROM run_sessions WHERE dateMillis >= :sinceMillis ORDER BY dateMillis DESC")
    suspend fun getSince(sinceMillis: Long): List<RunSession>
}
