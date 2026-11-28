package com.example.wellstride

import com.example.wellstride.data.CoachFeedback
import com.example.wellstride.data.CoachFeedbackParser
import com.example.wellstride.domain.GoalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * T15 — CoachFeedbackParser: parse JSON Gemini, clamp score, không ném khi JSON hỏng.
 * Không gọi mạng. Không cần Android.
 */
class T15CoachFeedbackJsonTest {

    private val validInner = """
        {"score":8,"summary":"Buổi chạy tốt","strength":"Giữ nhịp đều",
         "improvement":"Tăng tốc cuối","recoveryTip":"Giãn cơ đùi sau",
         "nextGoalType":"DISTANCE","nextGoalValue":5.5}
    """.trimIndent()

    private fun envelope(inner: String): String {
        val escaped = inner.replace("\"", "\\\"").replace("\n", "\\n")
        return """{"candidates":[{"content":{"parts":[{"text":"$escaped"}]}}]}"""
    }

    // ---------- Parse thành công ----------

    @Test
    fun parse_fullGeminiEnvelope() {
        val feedback = CoachFeedbackParser.parse(envelope(validInner))
        assertNotNull(feedback)
        assertEquals(8, feedback!!.score)
        assertEquals("Buổi chạy tốt", feedback.summary)
        assertEquals(GoalType.DISTANCE, feedback.nextGoalType)
        assertEquals(5.5f, feedback.nextGoalValue, 0.001f)
    }

    @Test
    fun parse_bareFeedbackObject() {
        val feedback = CoachFeedbackParser.parse(validInner)
        assertNotNull(feedback)
        assertEquals(8, feedback!!.score)
    }

    @Test
    fun parse_allThreeGoalTypes() {
        listOf("DISTANCE" to GoalType.DISTANCE, "TIME" to GoalType.TIME, "PACE" to GoalType.PACE)
            .forEach { (raw, expected) ->
                val json = validInner.replace("\"DISTANCE\"", "\"$raw\"")
                assertEquals(expected, CoachFeedbackParser.parse(json)!!.nextGoalType)
            }
    }

    // ---------- Clamp score ----------

    @Test
    fun parse_clampsScoreBelowRange() {
        val json = validInner.replace("\"score\":8", "\"score\":0")
        assertEquals(1, CoachFeedbackParser.parse(json)!!.score)
    }

    @Test
    fun parse_clampsScoreAboveRange() {
        val json = validInner.replace("\"score\":8", "\"score\":99")
        assertEquals(10, CoachFeedbackParser.parse(json)!!.score)
    }

    // ---------- Trả null thay vì ném ----------

    @Test
    fun parse_returnsNullForEmptyString() {
        assertNull(CoachFeedbackParser.parse(""))
    }

    @Test
    fun parse_returnsNullForEmptyObject() {
        assertNull(CoachFeedbackParser.parse("{}"))
    }

    @Test
    fun parse_returnsNullForBrokenJson() {
        assertNull(CoachFeedbackParser.parse("{not json at all"))
    }

    @Test
    fun parse_returnsNullWhenFieldMissing() {
        val json = validInner.replace("\"recoveryTip\":\"Giãn cơ đùi sau\",", "")
        assertNull(CoachFeedbackParser.parse(json))
    }

    @Test
    fun parse_returnsNullForUnknownGoalType() {
        val json = validInner.replace("\"DISTANCE\"", "\"FOO\"")
        assertNull(CoachFeedbackParser.parse(json))
    }

    @Test
    fun parse_returnsNullWhenCandidatesEmpty() {
        assertNull(CoachFeedbackParser.parse("""{"candidates":[]}"""))
    }

    @Test
    fun parse_returnsNullWhenPartsEmpty() {
        assertNull(CoachFeedbackParser.parse("""{"candidates":[{"content":{"parts":[]}}]}"""))
    }

    // ---------- Roundtrip với fallbackJson ----------

    @Test
    fun fallbackJson_roundTripsThroughParse() {
        val original = CoachFeedback(
            score = 7,
            summary = "Ổn",
            strength = "Đều",
            improvement = "Nhanh hơn",
            recoveryTip = "Uống nước",
            nextGoalType = GoalType.TIME,
            nextGoalValue = 33f
        )
        val roundTripped = CoachFeedbackParser.parse(CoachFeedbackParser.fallbackJson(original))

        assertNotNull(roundTripped)
        assertEquals(original, roundTripped)
    }
}
