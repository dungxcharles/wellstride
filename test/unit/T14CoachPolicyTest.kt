package com.example.wellstride

import com.example.wellstride.domain.RunCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T14 — Coach Policy: cooldown, ngưỡng chậm 15%, mốc động viên.
 * Toàn bộ là hàm thuần trong RunCalculator nên test được trên JVM.
 */
class T14CoachPolicyTest {

    // ---------- Hằng số phải đúng như Spec §2.2 ----------

    @Test
    fun constants_matchSpec() {
        assertEquals(180L, RunCalculator.COOLDOWN_SECONDS)
        assertEquals(30L, RunCalculator.SLOW_DURATION_SECONDS)
        assertEquals(1.15f, RunCalculator.SLOW_TOLERANCE, 0.0001f)
    }

    // ---------- Ngưỡng chậm 15% ----------

    @Test
    fun slow_whenPaceExceeds115Percent() {
        // target 6:00/km -> ngưỡng 6:54/km. 7:00/km là chậm.
        assertTrue(RunCalculator.isSlowPace(7.0f, 6.0f))
    }

    @Test
    fun notSlow_whenPaceJustUnderThreshold() {
        // 6.89 < 6.00 * 1.15 = 6.90
        assertFalse(RunCalculator.isSlowPace(6.89f, 6.0f))
    }

    @Test
    fun slow_isExactlyAtThresholdIsNotSlow() {
        // Bằng đúng ngưỡng thì chưa tính là chậm (dùng dấu >)
        assertFalse(RunCalculator.isSlowPace(6.9f, 6.0f))
    }

    @Test
    fun notSlow_whenCurrentPaceMissing() {
        assertFalse(RunCalculator.isSlowPace(null, 6.0f))
    }

    @Test
    fun notSlow_whenTargetPaceMissing() {
        assertFalse(RunCalculator.isSlowPace(7.0f, null))
    }

    @Test
    fun notSlow_whenTargetPaceIsZero() {
        assertFalse(RunCalculator.isSlowPace(7.0f, 0f))
    }

    // ---------- Cooldown 180 giây ----------

    @Test
    fun cooldown_isElapsedWhenNeverAnnounced() {
        assertTrue(RunCalculator.isCooldownElapsed(1_000L, null))
    }

    @Test
    fun cooldown_isElapsedAfter180Seconds() {
        assertTrue(RunCalculator.isCooldownElapsed(180_000L, 0L))
    }

    @Test
    fun cooldown_isNotElapsedBefore180Seconds() {
        assertFalse(RunCalculator.isCooldownElapsed(179_999L, 0L))
    }

    @Test
    fun cooldown_blocksSecondAnnouncementWithinWindow() {
        val firstAnnounce = 10_000L
        // 2 phút sau: vẫn trong cooldown 3 phút
        assertFalse(RunCalculator.isCooldownElapsed(firstAnnounce + 120_000L, firstAnnounce))
        // 3 phút 1 giây sau: đã hết cooldown
        assertTrue(RunCalculator.isCooldownElapsed(firstAnnounce + 181_000L, firstAnnounce))
    }

    // ---------- Mốc động viên ----------

    @Test
    fun milestone50_firesOnce() {
        assertTrue(RunCalculator.crossedMilestone(49.9f, 50.0f, 50f))
        // Lần cập nhật kế tiếp không được phát lại
        assertFalse(RunCalculator.crossedMilestone(50.0f, 50.1f, 50f))
    }

    @Test
    fun milestone80_firesOnce() {
        assertTrue(RunCalculator.crossedMilestone(79.5f, 80.2f, 80f))
        assertFalse(RunCalculator.crossedMilestone(80.2f, 85.0f, 80f))
    }

    @Test
    fun milestone_doesNotFireOnFirstTickAboveZero() {
        // 0 -> 3% không được coi là vượt mốc 50
        assertFalse(RunCalculator.crossedMilestone(0f, 3f, 50f))
    }

    @Test
    fun milestone_doesNotFireWhenProgressGoesBackwards() {
        assertFalse(RunCalculator.crossedMilestone(60f, 55f, 50f))
    }

    // ---------- Tổ hợp: chậm + cooldown ----------

    @Test
    fun slowAndCooldown_announcesOnlyWhenBothConditionsHold() {
        val target = 6.0f
        val current = 7.2f
        val lastAnnounce: Long? = null

        val shouldAnnounce = RunCalculator.isSlowPace(current, target) &&
            RunCalculator.isCooldownElapsed(500_000L, lastAnnounce)
        assertTrue(shouldAnnounce)

        val shouldNotAnnounce = RunCalculator.isSlowPace(current, target) &&
            RunCalculator.isCooldownElapsed(500_000L, 400_000L)
        assertFalse(shouldNotAnnounce)
    }
}
