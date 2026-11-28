package com.example.wellstride.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Một buổi chạy đã lưu. `avgPace` **không** nullable: lưu `0f` khi pace không hợp lệ
 * (Room không nhận `Float?` cho cột này ở MVP).
 */
@Entity(tableName = "run_sessions")
data class RunSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val dateMillis: Long,
    val distanceMeters: Float,
    val durationSeconds: Long,
    val avgPace: Float,
    val calories: Int,
    val targetType: String,
    val targetValue: Float,
    val isGoalMet: Boolean,
    val score: Int?,
    val aiFeedback: String,
    val nextGoalType: String?,
    val nextGoalValue: Float?,
    val routePoints: String? = null
)
