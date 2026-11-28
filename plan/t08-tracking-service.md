# T08 — `service/TrackingService.kt` (Foreground Service)

> **PLAN.md:** 1.8 · **Ngày 1 / Tối** · **Phụ thuộc:** T03, T05, T06, T07 · **Kiểm chứng:** [`test/verify/T08-tracking-service.md`](../test/verify/T08-tracking-service.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Foreground service chạy nền khi khoá màn hình, điều khiển được bằng Intent action và tự đồng bộ với `TrackingStateHolder`, chạy đủ bộ lọc GPS + Fallback chống double-counting, không crash khi quyền bị thu hồi giữa chừng.

## Đọc trước

- [`Spec.md`](../Spec.md) §4, §7.1, §7.2, §8.2
- [`plan/t06-run-calculator.md`](t06-run-calculator.md) — các hàm thuần tính GPS/Fallback/Pace/Calo
- [`plan/t07-location-source.md`](t07-location-source.md) — `TrackingStateHolder`, `LocationSource`, `TrackPoint`

## Hợp đồng API

```kotlin
package com.example.wellstride.service

class TrackingService : Service() {
    companion object {
        const val ACTION_START = "com.example.wellstride.START"
        const val ACTION_PAUSE = "com.example.wellstride.PAUSE"
        const val ACTION_RESUME = "com.example.wellstride.RESUME"
        const val ACTION_FINISH = "com.example.wellstride.FINISH"
        const val ACTION_DISCARD = "com.example.wellstride.DISCARD"
        const val ACTION_START_DEMO = "com.example.wellstride.START_DEMO"
        const val EXTRA_GOAL_TYPE = "extraGoalType"    // String = GoalType.name
        const val EXTRA_GOAL_VALUE = "extraGoalValue"  // Float
        const val NOTIF_ID = 1001
        const val CHANNEL_ID = "wellstride_tracking"
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy()
}
```

## Việc phải làm

- [ ] Lấy `container = (application as WellStrideApp).container` (`trackingStateHolder`, `userPrefs`)
- [ ] `onStartCommand`: gọi `ServiceCompat.startForeground(this, NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)` **trước** mọi việc nặng, trong 5 giây đầu
- [ ] Trả về `START_NOT_STICKY`
- [ ] Quản lý vòng đời đồng bộ giữa **Intent** và **`TrackingStateHolder`** (tránh race condition với `RunViewModel`):
  - [ ] Dùng cờ/Job nội bộ `trackingJob: Job?` (`isTrackingActive = trackingJob?.isActive == true`) để chặn `ACTION_START` / `ACTION_START_DEMO` lặp lại khi service đang chạy — **không** dựa vào `holder.state == RUNNING` để bỏ qua (vì `MainActivity`/`ViewModel` có thể đã gọi `holder.start(goal)` ngay trước khi gửi Intent!)
  - [ ] Lắng nghe `holder.state` trong `serviceScope`:
    - Khi `runState` chuyển sang `FINISHED` hoặc `IDLE` (do UI gọi `viewModel.finishRun()` / `discardRun()` hoặc Intent `ACTION_FINISH`/`ACTION_DISCARD`) → huỷ `trackingJob` + đồng hồ, gọi `stopForeground(STOP_FOREGROUND_REMOVE)` và `stopSelf()`
    - Khi `runState` chuyển `PAUSED` ↔ `RUNNING` → cập nhật nút `Pause` / `Resume` trên Notification
  - [ ] `when (intent?.action)` xử lý đủ 6 action (`ACTION_START`, `ACTION_PAUSE`, `ACTION_RESUME`, `ACTION_FINISH`, `ACTION_DISCARD`, `ACTION_START_DEMO`)
- [ ] **Hợp đồng Intent extra (Planner chốt — T09/T11 phải dùng đúng tên này):**
  - `ACTION_START` mang `EXTRA_GOAL_TYPE` (`GoalType.name`, ví dụ `"DISTANCE"`) + `EXTRA_GOAL_VALUE` (`Float`).
    Service map sang `RunGoal` bằng một hàm `private fun goalFromIntent(intent): RunGoal?`
    (`DISTANCE -> DistanceGoal`, `TIME -> TimeGoal`, `PACE -> PaceGoal`), thiếu/sai → `null` → bỏ qua, không crash.
    **Không thêm factory vào `domain/RunGoal.kt`** (file của T04) — chỉ service cần.
  - Service gọi `holder.start(goal)` sau khi có goal: nếu `holder` đã `RUNNING` thì `start()` là no-op nên an toàn
    cho cả trường hợp `RunViewModel` đã gọi trước.
  - `ACTION_START_DEMO` **không** cần extra — goal demo cố định `DistanceGoal(0.1f)` (T19 nối `DemoSimulationSource`).
- [ ] Vòng lặp tiêu thụ `LocationSource.track()` (bỏ qua toàn bộ khi `runState != RUNNING`):
  - [ ] Xác định `stepDetectorAvailable`: có cảm biến `Sensor.TYPE_STEP_DETECTOR` **và** (API < 29 hoặc đã được cấp `ACTIVITY_RECOGNITION`)
  - [ ] **Khi nhận sự kiện bước chân (`!point.isGpsPoint`):** cập nhật `lastStepMillis = point.timestampMillis`, cộng `steps += point.stepDelta`; nếu `RunCalculator.shouldEnterFallbackMode(point.timestampMillis, lastValidGpsMillis)` → đặt `isInFallbackMode = true`, cộng `delta = RunCalculator.fallbackDeltaMeters(point.stepDelta, gpsDistanceMeters, steps)` vào `distanceMeters`, đẩy `(timestamp, delta)` vào cửa sổ trượt 10s và cộng calo
  - [ ] **Khi nhận điểm GPS (`point.isGpsPoint`):**
    - Nếu `point.stepDelta > 0` (vd từ `DemoSimulationSource`) → cập nhật `lastStepMillis = point.timestampMillis`, cộng `steps += point.stepDelta`
    - Nếu là điểm GPS hợp lệ đầu tiên (`lastValidGps == null` và `accuracy <= MAX_ACCURACY_METERS`) → lưu mốc `lastValidGps`, thêm vào `routePoints`, chưa cộng khoảng cách
    - Nếu đang ở `isInFallbackMode` và `accuracy <= MAX_ACCURACY_METERS` → gọi `RunCalculator.gpsDeltaMetersOrZero(isRecoveringFromFallback = true, ...)` (trả `0.0` — **chống double-counting**!), chỉ cập nhật `lastValidGps`, đặt `isInFallbackMode = false`, thêm vào `routePoints`
    - Ngược lại → tính `deltaMeters = RunCalculator.haversineMeters(...)`, kiểm tra `hasRecentStep = RunCalculator.hasRecentStep(ts, lastStepMillis, stepDetectorAvailable)` và `accepted = RunCalculator.gpsDeltaMetersOrZero(false, accuracy, deltaMeters, deltaMillis, hasRecentStep)`; nếu `accepted > 0` thì cộng `gpsDistanceMeters`, `distanceMeters`, đẩy vào cửa sổ trượt 10s, thêm `GeoPoint(lat, lon)` vào `routePoints`, cập nhật `lastValidGps`
  - [ ] **Cửa sổ trượt 10 giây & Pace/Calo:** lọc danh sách `(timestamp, delta)` giữ lại các mục trong `PACE_WINDOW_MILLIS = 10_000L`, tính `currentPaceMinPerKm` và `averagePaceMinPerKm` qua `RunCalculator`; tính `calories` tích lũy qua `RunCalculator.metForSpeed(speedKmh)` + `RunCalculator.caloriesForMinutes(met, userPrefs.weightKg, deltaMinutes)`
  - [ ] Gọi `TrackingStateHolder.publish(...)`
- [ ] Đồng hồ 1 giây/lần: tính `durationSeconds` bằng `SystemClock.elapsedRealtime()` (tích lũy chỉ trong lúc `RUNNING`, dừng hẳn khi `PAUSED`), **không** dùng `System.currentTimeMillis()`
- [ ] Notification: hiện thời gian & quãng đường, `PendingIntent` mở `MainActivity` + action `Pause`/`Resume`
- [ ] `onDestroy`: huỷ `serviceScope`, `stopForeground(STOP_FOREGROUND_REMOVE)`

## Edge case bắt buộc

- Bọc `startForeground` và đăng ký location trong `try-catch (SecurityException)` → nếu quyền bị thu hồi, `discard()` và `stopSelf()`, **không** crash.
- Khi `FINISHED`: dừng thu thập và tự `stopSelf()`, **không** tự lưu DB (việc lưu thuộc `RunViewModel` — xem T09).
- Không giữ reference tới `Activity`.
- `ACTION_START_DEMO` chưa cần chạy kịch bản 35s ở task này (T19 nối `DemoSimulationSource`), nhưng phải có nhánh `when` rõ ràng.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] Kiểm chứng tay theo [`test/verify/T08-tracking-service.md`](../test/verify/T08-tracking-service.md)
- [ ] Checkpoint Ngày 1 trong [`PLAN.md`](../PLAN.md) đạt

## Ghi chú cho Planner

Đây là task rủi ro nhất Ngày 1. Nếu tắc, ưu tiên: `startForeground` đúng → PAUSE đứng đồng hồ → DISCARD không ghi DB → chống double-counting khi GPS phục hồi.
