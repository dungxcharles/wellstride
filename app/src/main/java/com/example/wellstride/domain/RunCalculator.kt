package com.example.wellstride.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Toàn bộ toán học của app: lọc GPS, chống double-counting, sải chân, pace, MET,
 * milestone, reminder. Hàm thuần, chỉ kiểu nguyên thủy — JUnit4 chạy thẳng trên JVM.
 */
object RunCalculator {

    const val MAX_ACCURACY_METERS = 20f
    const val MAX_SPEED_MPS = 8.0
    const val GPS_TIMEOUT_MILLIS = 10_000L
    const val STEP_GATE_WINDOW_MILLIS = 4_000L
    const val DEFAULT_STRIDE_METERS = 0.9
    const val MIN_STRIDE_METERS = 0.6
    const val MAX_STRIDE_METERS = 1.5
    const val PACE_WINDOW_MILLIS = 10_000L
    const val MIN_WINDOW_METERS = 5.0
    const val MIN_DISTANCE_FOR_PACE = 10f
    const val MIN_DISTANCE_FOR_DISCARD = 50f
    const val PACE_GOAL_MIN_DISTANCE = 100f
    const val REMINDER_GAP_DAYS = 3
    const val COOLDOWN_SECONDS = 180L
    const val SLOW_DURATION_SECONDS = 30L
    const val SLOW_TOLERANCE = 1.15f

    /**
     * Dung sai khi so pace với ngưỡng chậm. `6.0f * 1.15f` trong float là
     * `6.8999996…` nên `6.9f` (đúng bằng ngưỡng trên giấy) vẫn bị coi là lớn hơn.
     * Cộng epsilon để "bằng đúng ngưỡng" không bị tính là chậm.
     */
    const val PACE_EPSILON = 0.005f
    const val QUIET_START_HOUR = 22
    const val QUIET_END_HOUR = 7

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val MILLIS_PER_SECOND = 1_000.0
    private const val MILLIS_PER_SECOND_LONG = 1_000L
    private const val MILLIS_PER_MINUTE = 60_000.0
    private const val SECONDS_PER_MINUTE = 60f
    private const val METERS_PER_KM = 1_000.0
    private const val METERS_PER_KM_F = 1_000f
    private const val MILLIS_PER_DAY = 86_400_000L
    private const val MET_FORMULA_FACTOR = 3.5
    private const val CALORIES_DIVISOR = 200.0

    private const val SPEED_WALK_MAX_KMH = 4.0
    private const val SPEED_BRISK_MAX_KMH = 6.0
    private const val SPEED_JOG_MAX_KMH = 8.0
    private const val SPEED_RUN_MAX_KMH = 10.0
    private const val SPEED_FAST_MAX_KMH = 11.5

    private const val MET_WALK = 2.5
    private const val MET_BRISK = 3.8
    private const val MET_JOG = 6.0
    private const val MET_RUN = 8.8
    private const val MET_FAST = 10.2
    private const val MET_SPRINT = 11.5

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val deltaLatRad = Math.toRadians(lat2 - lat1)
        val deltaLonRad = Math.toRadians(lon2 - lon1)
        val sinHalfLat = sin(deltaLatRad / 2.0)
        val sinHalfLon = sin(deltaLonRad / 2.0)
        val a = sinHalfLat * sinHalfLat +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sinHalfLon * sinHalfLon
        return 2.0 * EARTH_RADIUS_METERS * asin(min(1.0, sqrt(a)))
    }

    /**
     * `deltaMillis == 0` nghĩa là chưa có mốc thời gian trước đó nên không thể
     * tính vận tốc — chấp nhận điểm, tránh chia 0 ra Infinity.
     */
    fun isPointAcceptable(accuracyMeters: Float, deltaMeters: Double, deltaMillis: Long): Boolean {
        if (accuracyMeters > MAX_ACCURACY_METERS) return false
        if (deltaMillis > 0L) {
            val speedMps = deltaMeters / (deltaMillis / MILLIS_PER_SECOND)
            if (speedMps > MAX_SPEED_MPS) return false
        }
        return true
    }

    fun hasRecentStep(nowMillis: Long, lastStepMillis: Long?, stepDetectorAvailable: Boolean): Boolean {
        if (!stepDetectorAvailable) return true
        if (lastStepMillis == null) return false
        return nowMillis - lastStepMillis in 0..STEP_GATE_WINDOW_MILLIS
    }

    fun shouldEnterFallbackMode(nowMillis: Long, lastValidGpsMillis: Long?): Boolean =
        lastValidGpsMillis != null && nowMillis - lastValidGpsMillis > GPS_TIMEOUT_MILLIS

    /**
     * Chống double-counting: delta GPS ngay sau khi phục hồi sóng đã được tính
     * bằng sải chân, cộng thêm nữa là đếm hai lần.
     */
    fun gpsDeltaMetersOrZero(
        isRecoveringFromFallback: Boolean,
        accuracyMeters: Float,
        deltaMeters: Double,
        deltaMillis: Long,
        hasRecentStep: Boolean
    ): Double {
        if (isRecoveringFromFallback) return 0.0
        if (!hasRecentStep) return 0.0
        if (!isPointAcceptable(accuracyMeters, deltaMeters, deltaMillis)) return 0.0
        return deltaMeters.coerceAtLeast(0.0)
    }

    fun fallbackDeltaMeters(stepDelta: Int, gpsDistanceMeters: Double, sessionSteps: Int): Double =
        if (stepDelta <= 0) 0.0 else stepDelta * strideLengthMeters(gpsDistanceMeters, sessionSteps)

    fun strideLengthMeters(gpsDistanceMeters: Double, sessionSteps: Int): Double {
        if (sessionSteps <= 0 || gpsDistanceMeters <= 0.0) return DEFAULT_STRIDE_METERS
        return (gpsDistanceMeters / sessionSteps).coerceIn(MIN_STRIDE_METERS, MAX_STRIDE_METERS)
    }

    fun currentPaceMinPerKm(windowMeters: Double, windowMillis: Long): Float? {
        if (windowMeters < MIN_WINDOW_METERS || windowMillis <= 0L) return null
        val minutes = windowMillis / MILLIS_PER_MINUTE
        val km = windowMeters / METERS_PER_KM
        return (minutes / km).toFloat()
    }

    fun averagePaceMinPerKm(distanceMeters: Float, durationSeconds: Long): Float? {
        if (distanceMeters < MIN_DISTANCE_FOR_PACE || durationSeconds <= 0L) return null
        val minutes = durationSeconds / SECONDS_PER_MINUTE
        val km = distanceMeters / METERS_PER_KM_F
        return minutes / km
    }

    /** Mốc đúng bằng biên rơi vào nhóm TRÊN (dùng `<` thuần, không `<=`). */
    fun metForSpeed(speedKmh: Double): Double = when {
        speedKmh < SPEED_WALK_MAX_KMH -> MET_WALK
        speedKmh < SPEED_BRISK_MAX_KMH -> MET_BRISK
        speedKmh < SPEED_JOG_MAX_KMH -> MET_JOG
        speedKmh < SPEED_RUN_MAX_KMH -> MET_RUN
        speedKmh < SPEED_FAST_MAX_KMH -> MET_FAST
        else -> MET_SPRINT
    }

    fun caloriesForMinutes(met: Double, weightKg: Float, minutes: Double): Double =
        met * MET_FORMULA_FACTOR * weightKg / CALORIES_DIVISOR * minutes

    fun isSlowPace(currentPace: Float?, targetPace: Float?): Boolean {
        if (currentPace == null || targetPace == null) return false
        if (targetPace <= 0f) return false
        return currentPace > targetPace * SLOW_TOLERANCE + PACE_EPSILON
    }

    fun isCooldownElapsed(
        nowMillis: Long,
        lastAnnounceMillis: Long?,
        cooldownMillis: Long = COOLDOWN_SECONDS * MILLIS_PER_SECOND_LONG
    ): Boolean {
        if (lastAnnounceMillis == null) return true
        return nowMillis - lastAnnounceMillis >= cooldownMillis
    }

    fun crossedMilestone(previousPercent: Float, currentPercent: Float, milestone: Float): Boolean =
        previousPercent < milestone && currentPercent >= milestone

    fun isQuietHour(hourOfDay: Int, isDemoBypassQuietHours: Boolean = false): Boolean {
        if (isDemoBypassQuietHours) return false
        return hourOfDay >= QUIET_START_HOUR || hourOfDay < QUIET_END_HOUR
    }

    /** Hàm thuần: mọi mốc thời gian truyền qua tham số, không đọc đồng hồ hệ thống. */
    fun isReminderDue(
        nowMillis: Long,
        lastRunMillis: Long?,
        lastNotifiedMillis: Long?,
        hourOfDay: Int,
        isDemoBypassQuietHours: Boolean = false
    ): Boolean {
        if (lastRunMillis == null) return false
        if (isQuietHour(hourOfDay, isDemoBypassQuietHours)) return false
        val gapMillis = REMINDER_GAP_DAYS * MILLIS_PER_DAY
        if (nowMillis - lastRunMillis < gapMillis) return false
        if (lastNotifiedMillis != null && nowMillis - lastNotifiedMillis < gapMillis) return false
        return true
    }
}
