package com.example.wellstride.domain

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Loại mục tiêu của một buổi chạy. */
enum class GoalType { DISTANCE, TIME, PACE }

/**
 * Mục tiêu buổi chạy. Thêm loại mới (CalorieGoal, StepGoal) chỉ cần thêm một
 * `data class` implement interface này — UI và ViewModel không phải sửa.
 */
sealed interface RunGoal {
    val type: GoalType
    val targetValue: Float

    fun progressPercent(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Float
    fun isMet(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Boolean
    fun statusText(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): String
}

private const val METERS_PER_KM = 1_000f
private const val SECONDS_PER_MINUTE = 60f
private const val PERCENT_FULL = 100f
private const val MIN_PACE_DISTANCE_METERS = 100f

private const val TEXT_GOAL_MET = "Đạt mục tiêu"
private const val TEXT_ON_PACE = "Đạt nhịp"
private const val TEXT_NO_PACE = "--:--"

/** Phần trăm đã đạt, kẹp trong [0, 100]; target <= 0 trả 0 thay vì chia 0. */
private fun percentOf(achieved: Float, target: Float): Float =
    if (target <= 0f) 0f else min(PERCENT_FULL, max(0f, achieved / target * PERCENT_FULL))

data class DistanceGoal(override val targetValue: Float) : RunGoal {

    override val type: GoalType get() = GoalType.DISTANCE

    private fun distanceKm(distanceMeters: Float): Float = distanceMeters / METERS_PER_KM

    override fun progressPercent(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Float =
        percentOf(distanceKm(distanceMeters), targetValue)

    override fun isMet(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Boolean =
        targetValue > 0f && distanceKm(distanceMeters) >= targetValue

    override fun statusText(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): String {
        if (isMet(distanceMeters, durationSeconds, avgPaceMinPerKm)) return TEXT_GOAL_MET
        val remainingKm = max(0f, targetValue - distanceKm(distanceMeters))
        return String.format(Locale.US, "Còn lại %.1f km", remainingKm)
    }
}

data class TimeGoal(override val targetValue: Float) : RunGoal {

    override val type: GoalType get() = GoalType.TIME

    private fun durationMinutes(durationSeconds: Long): Float = durationSeconds / SECONDS_PER_MINUTE

    override fun progressPercent(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Float =
        percentOf(durationMinutes(durationSeconds), targetValue)

    override fun isMet(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Boolean =
        targetValue > 0f && durationMinutes(durationSeconds) >= targetValue

    override fun statusText(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): String {
        if (isMet(distanceMeters, durationSeconds, avgPaceMinPerKm)) return TEXT_GOAL_MET
        val remainingMinutes = (targetValue - durationMinutes(durationSeconds)).roundToInt().coerceAtLeast(0)
        return String.format(Locale.US, "Còn lại %d phút", remainingMinutes)
    }
}

data class PaceGoal(override val targetValue: Float) : RunGoal {

    override val type: GoalType get() = GoalType.PACE

    /** Nhịp không có "phần trăm hoàn thành" — UI đọc [statusText]. */
    override fun progressPercent(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Float = 0f

    override fun isMet(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Boolean =
        targetValue > 0f &&
            distanceMeters >= MIN_PACE_DISTANCE_METERS &&
            avgPaceMinPerKm != null &&
            avgPaceMinPerKm <= targetValue

    /**
     * Chỉ nói về nhịp, không dựa vào [isMet]: dưới 100 m vẫn báo "Đạt nhịp"
     * thay vì in số giây âm.
     */
    override fun statusText(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): String {
        if (avgPaceMinPerKm == null || targetValue <= 0f) return TEXT_NO_PACE
        if (avgPaceMinPerKm <= targetValue) return TEXT_ON_PACE
        val slowerSeconds = ((avgPaceMinPerKm - targetValue) * SECONDS_PER_MINUTE).roundToInt()
        return String.format(Locale.US, "Chậm hơn %d giây/km", slowerSeconds)
    }
}
