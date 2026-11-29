# T06 — `domain/RunCalculator.kt` (hàm thuần, primitive)

> **PLAN.md:** 1.6 · **Ngày 1 / Chiều** · **Phụ thuộc:** T01 · **Kiểm chứng:** [`test/unit/T06RunCalculatorTest.kt`](../test/unit/T06RunCalculatorTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Toàn bộ toán học của app nằm trong 1 object hàm thuần, **không** nhận `android.location.Location` → JUnit4 chạy thẳng trên JVM, không cần Robolectric.

## Đọc trước

- [`Spec.md`](../Spec.md) §7.1 (lọc GPS, chống double-count), §7.2 (MET)
- [`test/unit/T06RunCalculatorTest.kt`](../test/unit/T06RunCalculatorTest.kt)

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.domain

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
const val PACE_EPSILON = 0.005f   // thêm ở T14: xem "Đính chính" cuối file
    const val QUIET_START_HOUR = 22
    const val QUIET_END_HOUR = 7

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double
    fun isPointAcceptable(accuracyMeters: Float, deltaMeters: Double, deltaMillis: Long): Boolean
    fun hasRecentStep(nowMillis: Long, lastStepMillis: Long?, stepDetectorAvailable: Boolean): Boolean
    fun shouldEnterFallbackMode(nowMillis: Long, lastValidGpsMillis: Long?): Boolean
    fun gpsDeltaMetersOrZero(
        isRecoveringFromFallback: Boolean,
        accuracyMeters: Float,
        deltaMeters: Double,
        deltaMillis: Long,
        hasRecentStep: Boolean
    ): Double
    fun fallbackDeltaMeters(stepDelta: Int, gpsDistanceMeters: Double, sessionSteps: Int): Double
    fun strideLengthMeters(gpsDistanceMeters: Double, sessionSteps: Int): Double
    fun currentPaceMinPerKm(windowMeters: Double, windowMillis: Long): Float?
    fun averagePaceMinPerKm(distanceMeters: Float, durationSeconds: Long): Float?
    fun metForSpeed(speedKmh: Double): Double
    fun caloriesForMinutes(met: Double, weightKg: Float, minutes: Double): Double
    fun isSlowPace(currentPace: Float?, targetPace: Float?): Boolean
    fun isCooldownElapsed(
        nowMillis: Long,
        lastAnnounceMillis: Long?,
        cooldownMillis: Long = COOLDOWN_SECONDS * 1_000L
    ): Boolean
    fun crossedMilestone(previousPercent: Float, currentPercent: Float, milestone: Float): Boolean
    fun isQuietHour(hourOfDay: Int, isDemoBypassQuietHours: Boolean = false): Boolean
    fun isReminderDue(
        nowMillis: Long,
        lastRunMillis: Long?,
        lastNotifiedMillis: Long?,
        hourOfDay: Int,
        isDemoBypassQuietHours: Boolean = false
    ): Boolean
}
```

## Quy tắc tính (chính xác)

| Hàm | Quy tắc |
| :--- | :--- |
| `haversineMeters` | Bán kính Trái Đất `6_371_000.0` m. Cùng 1 điểm → `0.0` |
| `isPointAcceptable` | `false` nếu `accuracyMeters > 20f`; `false` nếu `deltaMillis > 0 && deltaMeters / (deltaMillis/1000.0) > 8.0`; còn lại `true` |
| `hasRecentStep` | Nếu `!stepDetectorAvailable` → `true` (hạ cấp lọc GPS thuần); ngược lại `lastStepMillis != null && (nowMillis - lastStepMillis) in 0..STEP_GATE_WINDOW_MILLIS` |
| `shouldEnterFallbackMode` | `lastValidGpsMillis != null && nowMillis - lastValidGpsMillis > GPS_TIMEOUT_MILLIS` |
| `gpsDeltaMetersOrZero` | `0.0` nếu `isRecoveringFromFallback` (chống double-counting!) hoặc `!hasRecentStep` (chống GPS drift) hoặc `!isPointAcceptable(...)`; ngược lại `deltaMeters.coerceAtLeast(0.0)` |
| `fallbackDeltaMeters` | `stepDelta <= 0` → `0.0`; ngược lại `stepDelta * strideLengthMeters(gpsDistanceMeters, sessionSteps)` |
| `strideLengthMeters` | `sessionSteps <= 0` hoặc `gpsDistanceMeters <= 0` → `0.9`; ngược lại `clamp(gps/steps, 0.6, 1.5)` |
| `currentPaceMinPerKm` | `windowMeters < 5.0` hoặc `windowMillis <= 0` → `null`; ngược lại `(windowMillis/60000.0) / (windowMeters/1000.0)` |
| `averagePaceMinPerKm` | `distanceMeters < 10f` hoặc `durationSeconds <= 0` → `null`; ngược lại `(durationSeconds/60f) / (distanceMeters/1000f)` |
| `metForSpeed` | `<4.0`→`2.5`; `<6.0`→`3.8`; `<8.0`→`6.0`; `<10.0`→`8.8`; `<11.5`→`10.2`; `else`→`11.5` |
| `caloriesForMinutes` | `met * 3.5 * weightKg / 200.0 * minutes` |
| `isSlowPace` | cả 2 khác `null`, `targetPace > 0`, `currentPace > targetPace * 1.15f` |
| `isCooldownElapsed` | `lastAnnounceMillis == null` → `true`; ngược lại `now - last >= cooldownMillis` (mặc định `180_000L`) |
| `crossedMilestone` | `previousPercent < milestone && currentPercent >= milestone` |
| `isQuietHour` | `!bypass && (hour >= 22 hoặc hour < 7)` |
| `isReminderDue` | `lastRunMillis == null` → `false`; `isQuietHour` → `false`; `now - lastRun < 3 ngày` → `false`; `lastNotified != null && now - lastNotified < 3 ngày` → `false`; còn lại `true` |

## Edge case bắt buộc

- **Không** trả `Float.POSITIVE_INFINITY` hay `NaN` ở bất kỳ hàm nào — trả `null` thay thế.
- `1 ngày = 86_400_000L` ms, khai báo thành hằng số nội bộ.
- `isReminderDue` là **hàm thuần**: không đọc `System.currentTimeMillis()`, không đọc `SharedPreferences`. Mọi đầu vào truyền qua tham số.
- `isQuietHour(22)` → `true`, `isQuietHour(7)` → `false`, `isQuietHour(21)` → `false`.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T06RunCalculatorTest*"` → PASS toàn bộ
- [ ] Không import `android.*` trong file
- [ ] Mỗi hằng số có tên, không magic number trong thân hàm

## Ghi chú cho Planner

`RunCalculator` gánh cả logic reminder và coaching để `ReminderWorker` + `TrackingService` chỉ còn là vỏ mỏng — đây là điểm khiến test JVM phủ được gần hết giá trị nghiệp vụ.


---

## Đính chính (Planner, sau T14)

`isSlowPace` dùng `currentPace > targetPace * SLOW_TOLERANCE` là **sai ở biên**: `6.0f * 1.15f = 6.8999996` (float) trong khi `6.9f = 6.9000001`, nên `isSlowPace(6.9f, 6.0f)` trả `true` dù đúng bằng ngưỡng. Đặc tả gốc không có test nào phủ `isSlowPace` nên lỗi lọt qua T06.

Đã sửa ở T14: thêm `PACE_EPSILON = 0.005f` và dùng `currentPace > targetPace * SLOW_TOLERANCE + PACE_EPSILON`. Hợp đồng T06 vì vậy có **19** hằng số public (không phải 18).
