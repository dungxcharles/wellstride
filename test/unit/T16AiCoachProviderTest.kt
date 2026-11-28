package com.example.wellstride

import com.example.wellstride.data.AiCoachProvider
import com.example.wellstride.data.CoachFeedback
import com.example.wellstride.data.CoachInput
import com.example.wellstride.data.GeminiApiService
import com.example.wellstride.data.GeminiCoachProvider
import com.example.wellstride.data.OfflineRuleCoachProvider
import com.example.wellstride.data.SafeAiCoachProvider
import com.example.wellstride.domain.GoalType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T16 — AiCoachProvider: rule offline, decorator fallback, tính deterministic.
 * Không gọi mạng: GeminiCoachProvider được thay bằng fake.
 */
class T16AiCoachProviderTest {

    private val rule = OfflineRuleCoachProvider()

    private fun input(
        distanceMeters: Float = 1_000f,
        durationSeconds: Long = 600L,
        pace: Float? = 6.0f,
        calories: Int = 100,
        goalType: GoalType = GoalType.DISTANCE,
        goalTarget: Float = 5f,
        isGoalMet: Boolean = false
    ) = CoachInput(distanceMeters, durationSeconds, pace, calories, goalType, goalTarget, isGoalMet)

    // ---------- OfflineRuleCoachProvider: score ----------

    @Test
    fun rule_scoreIsSixAsBaseline() = runTest {
        val feedback = rule.evaluate(input(pace = 7.0f, isGoalMet = false))
        assertEquals(6, feedback.score)
    }

    @Test
    fun rule_goalMetAddsTwoPoints() = runTest {
        val feedback = rule.evaluate(input(pace = 7.0f, isGoalMet = true))
        assertEquals(8, feedback.score)
    }

    @Test
    fun rule_fastPaceAddsOnePoint() = runTest {
        val feedback = rule.evaluate(input(pace = 6.0f, isGoalMet = false))
        assertEquals(7, feedback.score)
    }

    @Test
    fun rule_goalMetAndFastPaceGivesNine() = runTest {
        val feedback = rule.evaluate(input(pace = 6.0f, isGoalMet = true))
        assertEquals(9, feedback.score)
    }

    @Test
    fun rule_nullPaceDoesNotAddPoint() = runTest {
        val feedback = rule.evaluate(input(pace = null, isGoalMet = false))
        assertEquals(6, feedback.score)
    }

    // ---------- OfflineRuleCoachProvider: nextGoal ----------

    @Test
    fun rule_nextGoalIncreases10PercentWhenGoalMet() = runTest {
        val feedback = rule.evaluate(input(goalTarget = 5f, isGoalMet = true))
        assertEquals(5.5f, feedback.nextGoalValue, 0.001f)
    }

    @Test
    fun rule_nextGoalStaysWhenGoalNotMet() = runTest {
        val feedback = rule.evaluate(input(goalTarget = 5f, isGoalMet = false))
        assertEquals(5f, feedback.nextGoalValue, 0.001f)
    }

    @Test
    fun rule_nextGoalTypeMatchesInput() = runTest {
        assertEquals(GoalType.TIME, rule.evaluate(input(goalType = GoalType.TIME)).nextGoalType)
        assertEquals(GoalType.PACE, rule.evaluate(input(goalType = GoalType.PACE)).nextGoalType)
    }

    @Test
    fun rule_zeroTargetDoesNotProduceNaN() = runTest {
        val feedback = rule.evaluate(input(goalTarget = 0f, isGoalMet = true))
        assertEquals(0f, feedback.nextGoalValue, 0.001f)
        assertTrue(!feedback.nextGoalValue.isNaN())
    }

    // ---------- OfflineRuleCoachProvider: nội dung ----------

    @Test
    fun rule_allTextFieldsAreNonBlank() = runTest {
        val feedback = rule.evaluate(input())
        assertTrue(feedback.summary.isNotBlank())
        assertTrue(feedback.strength.isNotBlank())
        assertTrue(feedback.improvement.isNotBlank())
        assertTrue(feedback.recoveryTip.isNotBlank())
    }

    @Test
    fun rule_recoveryTipDependsOnCalories() = runTest {
        val low = rule.evaluate(input(calories = 100)).recoveryTip
        val high = rule.evaluate(input(calories = 500)).recoveryTip
        assertNotEquals(low, high)
    }

    @Test
    fun rule_isDeterministic() = runTest {
        val a = rule.evaluate(input())
        val b = rule.evaluate(input())
        assertEquals(a, b)
    }

    // ---------- SafeAiCoachProvider ----------

    @Test
    fun safe_usesPrimaryWhenItSucceeds() = runTest {
        val primary = FixedCoach(score = 10)
        val fallback = FixedCoach(score = 1)
        val safe = SafeAiCoachProvider(primary, fallback)

        assertEquals(10, safe.evaluate(input()).score)
    }

    @Test
    fun safe_fallsBackWhenPrimaryThrows() = runTest {
        val safe = SafeAiCoachProvider(FailingCoach(), FixedCoach(score = 4))
        assertEquals(4, safe.evaluate(input()).score)
    }

    @Test
    fun safe_fallsBackWhenPrimaryThrowsRuntimeError() = runTest {
        val safe = SafeAiCoachProvider(
            primary = object : AiCoachProvider {
                override suspend fun evaluate(input: CoachInput): CoachFeedback =
                    throw OutOfMemoryError("boom")
            },
            fallback = OfflineRuleCoachProvider()
        )
        // runCatching bắt cả Throwable -> không được ném ra ngoài
        assertTrue(safe.evaluate(input()).score in 1..10)
    }

    @Test
    fun safe_fallsBackToRuleWhenNetworkFails() = runTest {
        val safe = SafeAiCoachProvider(FailingCoach(), OfflineRuleCoachProvider())
        val feedback = safe.evaluate(input(pace = 6.0f, isGoalMet = true))

        assertEquals(9, feedback.score)
        assertEquals(GoalType.DISTANCE, feedback.nextGoalType)
    }

    // ---------- GeminiCoachProvider với FakeApi ----------

    @Test
    fun gemini_parsesValidResponseFromApi() = runTest {
        val fakeApi = object : GeminiApiService {
            override suspend fun generateFeedback(requestJson: String): String =
                """{"candidates":[{"content":{"parts":[{"text":"{\"score\":10,\"summary\":\"Tuyệt vời\",\"strength\":\"Nhịp đều\",\"improvement\":\"Giữ vững\",\"recoveryTip\":\"Uống nước\",\"nextGoalType\":\"DISTANCE\",\"nextGoalValue\":6.0}"}]}}]}"""
        }
        val provider = GeminiCoachProvider(fakeApi)
        val feedback = provider.evaluate(input())

        assertEquals(10, feedback.score)
        assertEquals(GoalType.DISTANCE, feedback.nextGoalType)
        assertEquals(6.0f, feedback.nextGoalValue, 0.001f)
    }

    @Test
    fun safe_fallsBackToRuleWhenGeminiReturnsBrokenJson() = runTest {
        val brokenApi = object : GeminiApiService {
            override suspend fun generateFeedback(requestJson: String): String = "{broken json"
        }
        val safe = SafeAiCoachProvider(GeminiCoachProvider(brokenApi), OfflineRuleCoachProvider())
        val feedback = safe.evaluate(input(pace = 6.0f, isGoalMet = true))

        assertEquals(9, feedback.score)
        assertTrue(feedback.summary.isNotBlank())
    }
}

// ---------- Fakes ----------

private class FixedCoach(private val score: Int) : AiCoachProvider {
    override suspend fun evaluate(input: CoachInput): CoachFeedback = CoachFeedback(
        score = score,
        summary = "fixed",
        strength = "fixed",
        improvement = "fixed",
        recoveryTip = "fixed",
        nextGoalType = GoalType.DISTANCE,
        nextGoalValue = 1f
    )
}

private class FailingCoach : AiCoachProvider {
    override suspend fun evaluate(input: CoachInput): CoachFeedback =
        throw java.io.IOException("mất mạng")
}
