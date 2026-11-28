package com.example.wellstride

import com.example.wellstride.domain.DistanceGoal
import com.example.wellstride.domain.GoalType
import com.example.wellstride.domain.PaceGoal
import com.example.wellstride.domain.TimeGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T04 — RunGoal: 3 loại mục tiêu, tiến độ, điều kiện đạt, nhãn trạng thái.
 * Chạy trên JVM thuần, không cần Android.
 */
class T04RunGoalTest {

    // ---------- DistanceGoal ----------

    @Test
    fun distance_progress_isHalfWay() {
        val goal = DistanceGoal(2f)
        assertEquals(50f, goal.progressPercent(1_000f, 600L, null), 0.01f)
    }

    @Test
    fun distance_progress_isCappedAt100() {
        val goal = DistanceGoal(2f)
        assertEquals(100f, goal.progressPercent(5_000f, 600L, null), 0.01f)
    }

    @Test
    fun distance_isMet_atExactTarget() {
        val goal = DistanceGoal(2f)
        assertTrue(goal.isMet(2_000f, 600L, null))
    }

    @Test
    fun distance_isNotMet_belowTarget() {
        val goal = DistanceGoal(2f)
        assertFalse(goal.isMet(1_999f, 600L, null))
    }

    // ---------- TimeGoal ----------

    @Test
    fun time_progress_isHalfWay() {
        val goal = TimeGoal(30f)
        assertEquals(50f, goal.progressPercent(0f, 900L, null), 0.01f)
    }

    @Test
    fun time_isMet_atExactTarget() {
        val goal = TimeGoal(30f)
        assertTrue(goal.isMet(0f, 1_800L, null))
    }

    @Test
    fun time_isNotMet_belowTarget() {
        val goal = TimeGoal(30f)
        assertFalse(goal.isMet(0f, 1_799L, null))
    }

    // ---------- PaceGoal ----------

    @Test
    fun pace_progress_isAlwaysZero() {
        val goal = PaceGoal(6f)
        assertEquals(0f, goal.progressPercent(5_000f, 1_800L, 5.5f), 0.01f)
    }

    @Test
    fun pace_isMet_whenFastEnoughAndLongEnough() {
        val goal = PaceGoal(6f)
        assertTrue(goal.isMet(1_000f, 300L, 5.9f))
    }

    @Test
    fun pace_isNotMet_whenDistanceTooShort() {
        val goal = PaceGoal(6f)
        assertFalse(goal.isMet(99f, 30L, 5.0f))
    }

    @Test
    fun pace_isNotMet_whenPaceIsNull() {
        val goal = PaceGoal(6f)
        assertFalse(goal.isMet(1_000f, 300L, null))
    }

    @Test
    fun pace_isNotMet_whenSlowerThanTarget() {
        val goal = PaceGoal(6f)
        assertFalse(goal.isMet(1_000f, 400L, 6.1f))
    }

    // ---------- Chống chia 0 ----------

    @Test
    fun zeroTarget_givesZeroProgressAndNotMet() {
        val goals = listOf(DistanceGoal(0f), TimeGoal(0f), PaceGoal(0f))
        goals.forEach { goal ->
            assertEquals("progress của ${goal.type}", 0f, goal.progressPercent(5_000f, 1_800L, 5f), 0.01f)
            assertFalse("isMet của ${goal.type}", goal.isMet(5_000f, 1_800L, 5f))
        }
    }

    @Test
    fun negativeTarget_doesNotCrash() {
        val goal = DistanceGoal(-3f)
        assertEquals(0f, goal.progressPercent(1_000f, 600L, null), 0.01f)
        assertFalse(goal.isMet(1_000f, 600L, null))
    }

    // ---------- type ----------

    @Test
    fun type_isReportedCorrectly() {
        assertEquals(GoalType.DISTANCE, DistanceGoal(1f).type)
        assertEquals(GoalType.TIME, TimeGoal(1f).type)
        assertEquals(GoalType.PACE, PaceGoal(1f).type)
    }

    // ---------- statusText ----------

    @Test
    fun distanceStatusText_showsRemainingKm() {
        val goal = DistanceGoal(2f)
        assertEquals("Còn lại 1.0 km", goal.statusText(1_000f, 600L, null))
    }

    @Test
    fun distanceStatusText_whenMet() {
        val goal = DistanceGoal(2f)
        assertEquals("Đạt mục tiêu", goal.statusText(2_500f, 600L, null))
    }

    @Test
    fun timeStatusText_showsRemainingMinutes() {
        val goal = TimeGoal(30f)
        assertEquals("Còn lại 15 phút", goal.statusText(0f, 900L, null))
    }

    @Test
    fun paceStatusText_whenOnPace() {
        val goal = PaceGoal(6f)
        assertEquals("Đạt nhịp", goal.statusText(1_000f, 300L, 5.9f))
    }

    @Test
    fun paceStatusText_whenSlower_showsSecondsPerKm() {
        val goal = PaceGoal(6f)
        assertEquals("Chậm hơn 12 giây/km", goal.statusText(1_000f, 372L, 6.2f))
    }

    @Test
    fun paceStatusText_whenNoData() {
        val goal = PaceGoal(6f)
        assertEquals("--:--", goal.statusText(0f, 0L, null))
    }

    @Test
    fun paceStatusText_whenFastButUnder100m_doesNotShowNegative() {
        val goal = PaceGoal(6f)
        assertEquals("Đạt nhịp", goal.statusText(50f, 16L, 5.5f))
    }
}
