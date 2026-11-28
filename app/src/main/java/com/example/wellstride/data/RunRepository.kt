package com.example.wellstride.data

import kotlinx.coroutines.flow.Flow

data class WeekSummary(val totalKm: Float, val totalCalories: Int, val sessionCount: Int)

interface RunRepository {
    fun observeRuns(): Flow<List<RunSession>>
    suspend fun getLatest(): RunSession?
    suspend fun getWeekSummary(nowMillis: Long): WeekSummary
    suspend fun insert(session: RunSession): Long
    suspend fun update(session: RunSession)
    suspend fun delete(id: Int)
}

class LocalRunRepository(private val dao: RunDao) : RunRepository {

    override fun observeRuns(): Flow<List<RunSession>> = dao.observeAll()

    override suspend fun getLatest(): RunSession? = dao.getLatest()

    /**
     * Tổng hợp **7×24 GIỜ** gần nhất tính từ [nowMillis]
     * (`nowMillis - 7*24*3600*1000`), **không** phải 7 ngày lịch.
     *
     * DB rỗng → `WeekSummary(0f, 0, 0)`; dùng `sumOf` nên không ném trên list rỗng.
     */
    override suspend fun getWeekSummary(nowMillis: Long): WeekSummary {
        val sessions = dao.getSince(nowMillis - WEEK_WINDOW_MILLIS)
        return WeekSummary(
            totalKm = (sessions.sumOf { it.distanceMeters.toDouble() } / METERS_PER_KM).toFloat(),
            totalCalories = sessions.sumOf { it.calories },
            sessionCount = sessions.size
        )
    }

    override suspend fun insert(session: RunSession): Long = dao.insert(session)

    override suspend fun update(session: RunSession) = dao.update(session)

    override suspend fun delete(id: Int) = dao.delete(id)
}

private const val WEEK_WINDOW_MILLIS = 7L * 24L * 3_600L * 1_000L
private const val METERS_PER_KM = 1_000.0
