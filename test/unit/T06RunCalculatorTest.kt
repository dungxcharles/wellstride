package com.example.wellstride

import com.example.wellstride.domain.RunCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T06 — RunCalculator: Haversine, lọc GPS, stride, pace, MET, milestone, reminder.
 * Toàn bộ là hàm thuần nên chạy thẳng trên JVM.
 */
class T06RunCalculatorTest {

    private val oneDayMillis = 86_400_000L

    // ---------- Haversine ----------

    @Test
    fun haversine_samePoint_isZero() {
        assertEquals(0.0, RunCalculator.haversineMeters(21.0285, 105.8542, 21.0285, 105.8542), 0.001)
    }

    @Test
    fun haversine_oneDegreeLatitude_isAbout111km() {
        val meters = RunCalculator.haversineMeters(0.0, 0.0, 1.0, 0.0)
        assertEquals(111_194.9, meters, 50.0)
    }

    @Test
    fun haversine_isSymmetric() {
        val a = RunCalculator.haversineMeters(21.0285, 105.8542, 21.0300, 105.8560)
        val b = RunCalculator.haversineMeters(21.0300, 105.8560, 21.0285, 105.8542)
        assertEquals(a, b, 0.001)
    }

    // ---------- Lọc điểm GPS ----------

    @Test
    fun point_isRejectedWhenAccuracyTooPoor() {
        assertFalse(RunCalculator.isPointAcceptable(25f, 5.0, 2_000L))
    }

    @Test
    fun point_isAcceptedWhenAccuracyAndSpeedAreFine() {
        assertTrue(RunCalculator.isPointAcceptable(10f, 5.0, 2_000L))
    }

    @Test
    fun point_isRejectedWhenVelocitySpike() {
        // 20 m trong 1 giây = 20 m/s > 8 m/s
        assertFalse(RunCalculator.isPointAcceptable(10f, 20.0, 1_000L))
    }

    @Test
    fun point_isAcceptedWhenDeltaTimeIsZero() {
        // Không có mốc thời gian trước đó thì không thể tính vận tốc -> chấp nhận
        assertTrue(RunCalculator.isPointAcceptable(10f, 500.0, 0L))
    }

    // ---------- Stride length ----------

    @Test
    fun stride_isGpsDistanceOverSteps() {
        assertEquals(0.9, RunCalculator.strideLengthMeters(900.0, 1_000), 0.001)
    }

    @Test
    fun stride_isClampedToMinimum() {
        assertEquals(0.6, RunCalculator.strideLengthMeters(100.0, 1_000), 0.001)
    }

    @Test
    fun stride_isClampedToMaximum() {
        assertEquals(1.5, RunCalculator.strideLengthMeters(2_000.0, 1_000), 0.001)
    }

    @Test
    fun stride_fallsBackWhenNoSteps() {
        assertEquals(0.9, RunCalculator.strideLengthMeters(900.0, 0), 0.001)
    }

    // ---------- Step-gate 4s, GPS Fallback & Chống Double-Counting ----------

    @Test
    fun stepGate_acceptsStepWithinFourSeconds() {
        assertTrue(RunCalculator.hasRecentStep(nowMillis = 10_000L, lastStepMillis = 6_000L, stepDetectorAvailable = true))
    }

    @Test
    fun stepGate_rejectsWhenStepTooOld() {
        assertFalse(RunCalculator.hasRecentStep(nowMillis = 10_000L, lastStepMillis = 5_999L, stepDetectorAvailable = true))
    }

    @Test
    fun stepGate_rejectsWhenNoStepYet() {
        assertFalse(RunCalculator.hasRecentStep(nowMillis = 10_000L, lastStepMillis = null, stepDetectorAvailable = true))
    }

    @Test
    fun stepGate_allowsWhenDetectorUnavailable() {
        assertTrue(RunCalculator.hasRecentStep(nowMillis = 10_000L, lastStepMillis = null, stepDetectorAvailable = false))
    }

    @Test
    fun fallback_entersAfterTenSecondsWithoutGps() {
        assertTrue(RunCalculator.shouldEnterFallbackMode(nowMillis = 25_000L, lastValidGpsMillis = 10_000L))
    }

    @Test
    fun fallback_doesNotEnterWithinTenSeconds() {
        assertFalse(RunCalculator.shouldEnterFallbackMode(nowMillis = 20_000L, lastValidGpsMillis = 10_000L))
        assertFalse(RunCalculator.shouldEnterFallbackMode(nowMillis = 20_000L, lastValidGpsMillis = null))
    }

    @Test
    fun gpsDelta_isZeroWhenRecoveringFromFallback_preventsDoubleCounting() {
        val delta = RunCalculator.gpsDeltaMetersOrZero(
            isRecoveringFromFallback = true,
            accuracyMeters = 5f,
            deltaMeters = 50.0,
            deltaMillis = 15_000L,
            hasRecentStep = true
        )
        assertEquals(0.0, delta, 0.001)
    }

    @Test
    fun gpsDelta_isZeroWhenStandingStillWithoutRecentStep() {
        val delta = RunCalculator.gpsDeltaMetersOrZero(
            isRecoveringFromFallback = false,
            accuracyMeters = 5f,
            deltaMeters = 4.0,
            deltaMillis = 2_000L,
            hasRecentStep = false
        )
        assertEquals(0.0, delta, 0.001)
    }

    @Test
    fun fallbackDelta_usesClampedStrideLength() {
        assertEquals(18.0, RunCalculator.fallbackDeltaMeters(stepDelta = 20, gpsDistanceMeters = 900.0, sessionSteps = 1_000), 0.001)
        assertEquals(0.0, RunCalculator.fallbackDeltaMeters(stepDelta = 0, gpsDistanceMeters = 900.0, sessionSteps = 1_000), 0.001)
    }

    @Test
    fun scenario_gpsLost15sThenRecovered_doesNotDoubleCount() {
        var totalMeters = 100.0
        val lastValidGps = 10_000L
        val outageNow = 25_000L // mất GPS 15 giây

        assertTrue(RunCalculator.shouldEnterFallbackMode(outageNow, lastValidGps))
        // Cộng 20 bước trong lúc mất sóng với sải chân mặc định 0.9 m = 18 m
        totalMeters += RunCalculator.fallbackDeltaMeters(stepDelta = 20, gpsDistanceMeters = 0.0, sessionSteps = 0)
        assertEquals(118.0, totalMeters, 0.001)

        // GPS phục hồi nhảy 40 m -> tuyệt đối không cộng thêm
        totalMeters += RunCalculator.gpsDeltaMetersOrZero(
            isRecoveringFromFallback = true,
            accuracyMeters = 6f,
            deltaMeters = 40.0,
            deltaMillis = 15_000L,
            hasRecentStep = true
        )
        assertEquals(118.0, totalMeters, 0.001)
    }

    // ---------- Pace ----------

    @Test
    fun currentPace_100mIn60s_is10minPerKm() {
        assertEquals(10f, RunCalculator.currentPaceMinPerKm(100.0, 60_000L)!!, 0.01f)
    }

    @Test
    fun currentPace_isNullWhenWindowTooShort() {
        assertNull(RunCalculator.currentPaceMinPerKm(2.0, 60_000L))
    }

    @Test
    fun currentPace_isNullWhenWindowTimeIsZero() {
        assertNull(RunCalculator.currentPaceMinPerKm(100.0, 0L))
    }

    @Test
    fun averagePace_1kmIn10min_is10minPerKm() {
        assertEquals(10f, RunCalculator.averagePaceMinPerKm(1_000f, 600L)!!, 0.01f)
    }

    @Test
    fun averagePace_isNullWhenDistanceTooShort() {
        assertNull(RunCalculator.averagePaceMinPerKm(5f, 600L))
    }

    @Test
    fun averagePace_isNullWhenDurationIsZero() {
        assertNull(RunCalculator.averagePaceMinPerKm(1_000f, 0L))
    }

    @Test
    fun averagePace_neverReturnsInfinityOrNaN() {
        val result = RunCalculator.averagePaceMinPerKm(0f, 0L)
        assertNull(result)
    }

    // ---------- MET ----------

    @Test
    fun met_tableHasNoGaps() {
        assertEquals(2.5, RunCalculator.metForSpeed(3.0), 0.001)
        assertEquals(3.8, RunCalculator.metForSpeed(5.0), 0.001)
        assertEquals(6.0, RunCalculator.metForSpeed(7.0), 0.001)
        assertEquals(8.8, RunCalculator.metForSpeed(9.0), 0.001)
        assertEquals(10.2, RunCalculator.metForSpeed(11.0), 0.001)
        assertEquals(11.5, RunCalculator.metForSpeed(12.0), 0.001)
    }

    @Test
    fun met_boundariesGoToUpperBucket() {
        assertEquals(3.8, RunCalculator.metForSpeed(4.0), 0.001)
        assertEquals(6.0, RunCalculator.metForSpeed(6.0), 0.001)
        assertEquals(8.8, RunCalculator.metForSpeed(8.0), 0.001)
        assertEquals(10.2, RunCalculator.metForSpeed(10.0), 0.001)
        assertEquals(11.5, RunCalculator.metForSpeed(11.5), 0.001)
    }

    @Test
    fun calories_isMetFormula() {
        // 10 MET, 60 kg, 10 phút -> 10 * 3.5 * 60 / 200 * 10 = 105 kcal
        assertEquals(105.0, RunCalculator.caloriesForMinutes(10.0, 60f, 10.0), 0.01)
    }

    // ---------- Milestone ----------

    @Test
    fun milestone_crossedFromBelow() {
        assertTrue(RunCalculator.crossedMilestone(49f, 50f, 50f))
    }

    @Test
    fun milestone_notCrossedWhenAlreadyAbove() {
        assertFalse(RunCalculator.crossedMilestone(50f, 60f, 50f))
    }

    @Test
    fun milestone_notCrossedWhenGoingDown() {
        assertFalse(RunCalculator.crossedMilestone(80f, 79f, 80f))
    }

    // ---------- Reminder ----------

    @Test
    fun reminder_isFalseWhenNoRunEver() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = 10 * oneDayMillis,
                lastRunMillis = null,
                lastNotifiedMillis = null,
                hourOfDay = 17
            )
        )
    }

    @Test
    fun reminder_isTrueAfterThreeDays() {
        assertTrue(
            RunCalculator.isReminderDue(
                nowMillis = 10 * oneDayMillis,
                lastRunMillis = 7 * oneDayMillis,
                lastNotifiedMillis = null,
                hourOfDay = 17
            )
        )
    }

    @Test
    fun reminder_isFalseWhenRanRecently() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = 10 * oneDayMillis,
                lastRunMillis = 9 * oneDayMillis,
                lastNotifiedMillis = null,
                hourOfDay = 17
            )
        )
    }

    @Test
    fun reminder_isFalseWhenAlreadyNotifiedRecently() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = 10 * oneDayMillis,
                lastRunMillis = 5 * oneDayMillis,
                lastNotifiedMillis = 9 * oneDayMillis,
                hourOfDay = 17
            )
        )
    }

    @Test
    fun reminder_isFalseDuringQuietHours() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = 10 * oneDayMillis,
                lastRunMillis = 5 * oneDayMillis,
                lastNotifiedMillis = null,
                hourOfDay = 23
            )
        )
    }

    @Test
    fun reminder_demoBypassAllowsQuietHours() {
        assertTrue(
            RunCalculator.isReminderDue(
                nowMillis = 10 * oneDayMillis,
                lastRunMillis = 5 * oneDayMillis,
                lastNotifiedMillis = null,
                hourOfDay = 23,
                isDemoBypassQuietHours = true
            )
        )
    }
}
