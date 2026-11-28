package com.example.wellstride.data

import com.example.wellstride.domain.GoalType
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive

data class CoachFeedback(
    val score: Int,
    val summary: String,
    val strength: String,
    val improvement: String,
    val recoveryTip: String,
    val nextGoalType: GoalType,
    val nextGoalValue: Float
)

/**
 * Parse phản hồi Gemini **không bao giờ ném** — trả `null` để `SafeAiCoachProvider`
 * (T16) rơi về fallback offline.
 *
 * Không dùng `gson.fromJson(str, CoachFeedback::class.java)`: Gson dùng reflection nên
 * bỏ qua null-safety của Kotlin, `"{}"` vẫn cho ra object có `summary = null` mà không ném.
 */
object CoachFeedbackParser {

    private const val MIN_SCORE = 1
    private const val MAX_SCORE = 10

    private const val CANDIDATES = "candidates"
    private const val CONTENT = "content"
    private const val PARTS = "parts"
    private const val TEXT = "text"

    private const val SCORE = "score"
    private const val SUMMARY = "summary"
    private const val STRENGTH = "strength"
    private const val IMPROVEMENT = "improvement"
    private const val RECOVERY_TIP = "recoveryTip"
    private const val NEXT_GOAL_TYPE = "nextGoalType"
    private const val NEXT_GOAL_VALUE = "nextGoalValue"

    fun parse(raw: String): CoachFeedback? = runCatching {
        // JsonParser.parseString("") trả JsonNull chứ không ném, nên phải kiểm isJsonObject.
        val root = JsonParser.parseString(raw)
        if (root.isJsonObject) parseObject(root.asJsonObject) else null
    }.getOrNull()

    /** Object trần 7 trường (không bọc envelope) để [parse] đọc lại được — roundtrip. */
    fun fallbackJson(feedback: CoachFeedback): String = JsonObject().apply {
        addProperty(SCORE, feedback.score)
        addProperty(SUMMARY, feedback.summary)
        addProperty(STRENGTH, feedback.strength)
        addProperty(IMPROVEMENT, feedback.improvement)
        addProperty(RECOVERY_TIP, feedback.recoveryTip)
        addProperty(NEXT_GOAL_TYPE, feedback.nextGoalType.name)
        addProperty(NEXT_GOAL_VALUE, feedback.nextGoalValue)
    }.toString()

    private fun parseObject(root: JsonObject): CoachFeedback? {
        val payload = if (root.has(CANDIDATES)) extractPayload(root) else root
        return payload?.let(::toFeedback)
    }

    /** Bóc `candidates[0].content.parts[0].text`; envelope rỗng/hỏng → `null`. */
    private fun extractPayload(root: JsonObject): JsonObject? {
        val parts = root.get(CANDIDATES)?.takeIf { it.isJsonArray }?.asJsonArray
            ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get(CONTENT)?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get(PARTS)?.takeIf { it.isJsonArray }?.asJsonArray
        val text = parts?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get(TEXT)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
            ?.takeIf { it.isString }?.asString
            ?: return null
        val inner = JsonParser.parseString(text)
        return if (inner.isJsonObject) inner.asJsonObject else null
    }

    private fun toFeedback(payload: JsonObject): CoachFeedback? {
        val score = payload.intOrNull(SCORE) ?: return null
        val summary = payload.stringOrNull(SUMMARY) ?: return null
        val strength = payload.stringOrNull(STRENGTH) ?: return null
        val improvement = payload.stringOrNull(IMPROVEMENT) ?: return null
        val recoveryTip = payload.stringOrNull(RECOVERY_TIP) ?: return null
        val goalTypeName = payload.stringOrNull(NEXT_GOAL_TYPE) ?: return null
        val goalType = GoalType.entries.firstOrNull { it.name == goalTypeName } ?: return null
        val goalValue = payload.floatOrNull(NEXT_GOAL_VALUE) ?: return null

        return CoachFeedback(
            score = score.coerceIn(MIN_SCORE, MAX_SCORE),
            summary = summary,
            strength = strength,
            improvement = improvement,
            recoveryTip = recoveryTip,
            nextGoalType = goalType,
            nextGoalValue = goalValue
        )
    }

    private fun JsonObject.primitiveOrNull(name: String): JsonPrimitive? =
        get(name)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive

    private fun JsonObject.stringOrNull(name: String): String? =
        primitiveOrNull(name)?.takeIf { it.isString }?.asString?.takeIf { it.isNotBlank() }

    private fun JsonObject.intOrNull(name: String): Int? =
        primitiveOrNull(name)?.takeIf { it.isNumber }?.asInt

    private fun JsonObject.floatOrNull(name: String): Float? =
        primitiveOrNull(name)?.takeIf { it.isNumber }?.asFloat
}
