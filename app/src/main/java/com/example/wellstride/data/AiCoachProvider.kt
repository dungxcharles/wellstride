package com.example.wellstride.data

import com.example.wellstride.domain.GoalType
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import java.util.Locale
import kotlin.math.roundToInt

data class CoachInput(
    val distanceMeters: Float,
    val durationSeconds: Long,
    val averagePaceMinPerKm: Float?,
    val calories: Int,
    val goalType: GoalType,
    val goalTarget: Float,
    val isGoalMet: Boolean
)

interface AiCoachProvider {
    suspend fun evaluate(input: CoachInput): CoachFeedback
}

private const val BASE_SCORE = 6
private const val GOAL_MET_BONUS = 2
private const val FAST_PACE_BONUS = 1
private const val FAST_PACE_THRESHOLD_MIN_PER_KM = 6.5f
private const val MIN_SCORE = 1
private const val MAX_SCORE = 10
private const val NEXT_GOAL_MULTIPLIER = 1.10f

/** `PACE` là phút/km: nhỏ hơn = nhanh hơn = khó hơn, nên phải NHÂN 0,95 chứ không 1,10. */
private const val NEXT_GOAL_MULTIPLIER_PACE = 0.95f
private const val ROUNDING_FACTOR = 10f
private const val HIGH_CALORIES_THRESHOLD = 300
private const val METERS_PER_KM = 1_000f
private const val SECONDS_PER_MINUTE = 60L

private const val SUMMARY_FORMAT = "Bạn đã hoàn thành %.1f km trong %d phút."
private const val STRENGTH_GOAL_MET = "Hoàn thành mục tiêu đề ra"
private const val STRENGTH_GOAL_NOT_MET = "Đã duy trì vận động liên tục"
private const val IMPROVEMENT_NO_PACE = "Cần thêm dữ liệu GPS để đánh giá nhịp chạy"
private const val IMPROVEMENT_WITH_PACE = "Giữ nhịp đều hơn ở nửa sau buổi chạy"
private const val RECOVERY_HIGH_CALORIES = "Bù nước và giãn cơ đùi sau"
private const val RECOVERY_LOW_CALORIES = "Đi bộ thả lỏng 5 phút"

private const val KEY_DISTANCE_METERS = "distanceMeters"
private const val KEY_DURATION_SECONDS = "durationSeconds"
private const val KEY_AVERAGE_PACE = "averagePaceMinPerKm"
private const val KEY_CALORIES = "calories"
private const val KEY_GOAL_TYPE = "goalType"
private const val KEY_GOAL_TARGET = "goalTarget"
private const val KEY_IS_GOAL_MET = "isGoalMet"

/** Provider online: gọi Gemini qua [GeminiApiService] rồi parse. */
class GeminiCoachProvider(private val api: GeminiApiService) : AiCoachProvider {

    override suspend fun evaluate(input: CoachInput): CoachFeedback {
        val raw = api.generateFeedback(input.toRequestJson())
        // Ném để SafeAiCoachProvider rơi về fallback offline.
        return CoachFeedbackParser.parse(raw) ?: throw IllegalStateException("parse failed")
    }

    /** Chỉ 7 trường số liệu buổi chạy — envelope Gemini thuộc RetrofitGeminiApiService. */
    private fun CoachInput.toRequestJson(): String {
        val json = JsonObject()
        json.addProperty(KEY_DISTANCE_METERS, distanceMeters)
        json.addProperty(KEY_DURATION_SECONDS, durationSeconds)
        if (averagePaceMinPerKm != null) {
            json.addProperty(KEY_AVERAGE_PACE, averagePaceMinPerKm)
        } else {
            json.add(KEY_AVERAGE_PACE, JsonNull.INSTANCE)
        }
        json.addProperty(KEY_CALORIES, calories)
        json.addProperty(KEY_GOAL_TYPE, goalType.name)
        json.addProperty(KEY_GOAL_TARGET, goalTarget)
        json.addProperty(KEY_IS_GOAL_MET, isGoalMet)
        return json.toString()
    }
}

/** Provider offline: công thức thuần, không random, không đọc đồng hồ hệ thống. */
class OfflineRuleCoachProvider : AiCoachProvider {

    override suspend fun evaluate(input: CoachInput): CoachFeedback {
        val goalBonus = if (input.isGoalMet) GOAL_MET_BONUS else 0
        val paceBonus = if (input.averagePaceMinPerKm != null &&
            input.averagePaceMinPerKm <= FAST_PACE_THRESHOLD_MIN_PER_KM
        ) FAST_PACE_BONUS else 0

        return CoachFeedback(
            score = (BASE_SCORE + goalBonus + paceBonus).coerceIn(MIN_SCORE, MAX_SCORE),
            summary = buildSummary(input),
            strength = if (input.isGoalMet) STRENGTH_GOAL_MET else STRENGTH_GOAL_NOT_MET,
            improvement = if (input.averagePaceMinPerKm == null) {
                IMPROVEMENT_NO_PACE
            } else {
                IMPROVEMENT_WITH_PACE
            },
            recoveryTip = if (input.calories >= HIGH_CALORIES_THRESHOLD) {
                RECOVERY_HIGH_CALORIES
            } else {
                RECOVERY_LOW_CALORIES
            },
            nextGoalType = input.goalType,
            nextGoalValue = nextGoalValue(input)
        )
    }

    private fun buildSummary(input: CoachInput): String = String.format(
        Locale.US,
        SUMMARY_FORMAT,
        input.distanceMeters / METERS_PER_KM,
        input.durationSeconds / SECONDS_PER_MINUTE
    )

    /** Làm tròn 1 chữ số thập phân: 5f * 1.10f = 5.5000001 → 5.5f. */
    private fun nextGoalValue(input: CoachInput): Float {
        val multiplier = if (input.goalType == GoalType.PACE) {
            NEXT_GOAL_MULTIPLIER_PACE
        } else {
            NEXT_GOAL_MULTIPLIER
        }
        val raw = if (input.isGoalMet) input.goalTarget * multiplier else input.goalTarget
        return (raw * ROUNDING_FACTOR).roundToInt() / ROUNDING_FACTOR
    }
}

/**
 * Decorator: `runCatching` bắt **mọi** `Throwable` (kể cả `OutOfMemoryError`),
 * `getOrElse` là inline nên gọi được hàm suspend bên trong.
 */
class SafeAiCoachProvider(
    private val primary: AiCoachProvider,
    private val fallback: AiCoachProvider
) : AiCoachProvider {

    override suspend fun evaluate(input: CoachInput): CoachFeedback =
        runCatching { primary.evaluate(input) }.getOrElse { fallback.evaluate(input) }
}
