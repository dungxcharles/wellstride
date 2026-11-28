# T07 — `LocationSource` (OCP #1) + `TrackingStateHolder`

> **PLAN.md:** 1.7 · **Ngày 1 / Tối** · **Phụ thuộc:** T04, T06 · **Kiểm chứng:** [`test/unit/T07TrackingStateHolderTest.kt`](../test/unit/T07TrackingStateHolderTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Tách nguồn dữ liệu chạy ra sau interface để sau này thêm treadmill/WearOS mà không sửa `TrackingService`; và tạo state holder 4 trạng thái mà test JVM điều khiển được.

## Đọc trước

- [`Spec.md`](../Spec.md) §4 (vòng đời trạng thái)
- [`plan/t06-run-calculator.md`](t06-run-calculator.md)

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.service

data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val stepDelta: Int = 0,
    val isGpsPoint: Boolean = true
)

interface LocationSource {
    fun track(): Flow<TrackPoint>
}

class RealGpsSource(context: Context) : LocationSource   // FusedLocation + TYPE_STEP_DETECTOR

enum class RunState { IDLE, RUNNING, PAUSED, FINISHED }

data class GeoPoint(val lat: Double, val lon: Double)

data class TrackingState(
    val runState: RunState = RunState.IDLE,
    val goal: com.example.wellstride.domain.RunGoal? = null,
    val distanceMeters: Float = 0f,
    val durationSeconds: Long = 0L,
    val steps: Int = 0,
    val currentPaceMinPerKm: Float? = null,
    val averagePaceMinPerKm: Float? = null,
    val calories: Int = 0,
    val routePoints: List<GeoPoint> = emptyList(),
    val coachBanner: String? = null
)

class TrackingStateHolder {
    val state: StateFlow<TrackingState>
    fun start(goal: com.example.wellstride.domain.RunGoal)
    fun pause()
    fun resume()
    fun finish()
    fun discard()
    fun publish(update: TrackingState)
    fun reset()
}
```

## Bảng chuyển trạng thái (chuyển sai = no-op, state không đổi)

| Lệnh | Trạng thái nguồn hợp lệ | Kết quả |
| :--- | :--- | :--- |
| `start(goal)` | `IDLE`, `FINISHED` | `RUNNING`, reset toàn bộ chỉ số, gán `goal` |
| `pause()` | `RUNNING` | `PAUSED` |
| `resume()` | `PAUSED` | `RUNNING` |
| `finish()` | `RUNNING`, `PAUSED` | `FINISHED` |
| `discard()` | `RUNNING`, `PAUSED` | `IDLE`, xoá sạch chỉ số và `goal` |
| `reset()` | mọi | `IDLE`, xoá sạch |

## Việc phải làm

- [ ] `LocationSource.kt`: interface + `RealGpsSource` dùng `callbackFlow`
  - [ ] `LocationRequest.Builder(PRIORITY_HIGH_ACCURACY, 2000L)` (2–3 giây): phát `TrackPoint(lat, lon, accuracy, timestamp, stepDelta = 0, isGpsPoint = true)`
  - [ ] `Sensor.TYPE_STEP_DETECTOR`: mỗi lần có bước chân, phát ngay sự kiện `TrackPoint(0.0, 0.0, Float.MAX_VALUE, SystemClock.elapsedRealtime(), stepDelta = 1, isGpsPoint = false)` (để `TrackingService` nhận được bước chân kể cả khi mất GPS > 10 giây nhằm chạy Fallback!)
  - [ ] Ghi chú thời gian: thống nhất dùng `SystemClock.elapsedRealtime()` (hoặc `System.currentTimeMillis()`) cho **cả** GPS lẫn Step event để so sánh khoảng thời gian 4s / 10s không lệch hệ quy chiếu
  - [ ] Nếu thiết bị không có `TYPE_STEP_DETECTOR` hoặc thiếu quyền `ACTIVITY_RECOGNITION` (API 29+) → bỏ qua đăng ký cảm biến bước, chỉ chạy GPS thuần (không crash)
  - [ ] `awaitClose { removeLocationUpdates(...); unregisterListener(...) }`
- [ ] `TrackingStateHolder.kt`: `MutableStateFlow` + `asStateFlow()`, cài đúng bảng chuyển trạng thái
- [ ] `publish(update)` dùng bởi `TrackingService` để ghi chỉ số mới — **bắt buộc** giữ nguyên `runState` hiện tại và giữ `goal` hiện tại nếu `update.goal == null`:
  ```kotlin
  _state.update { current ->
      update.copy(
          runState = current.runState,
          goal = update.goal ?: current.goal
      )
  }
  ```

## Edge case bắt buộc

- `TrackingStateHolder` là **class**, không phải `object` → test tạo instance sạch. (Quyết định của Planner, xem T03.)
- `publish(update)` **tuyệt đối không** cho ghi đè `runState` (ví dụ `update.runState = IDLE` khi đang `RUNNING` vẫn phải giữ `RUNNING`) và **không** xoá `goal` thành `null` khi `update.goal == null` (khớp `T07TrackingStateHolderTest` và `T09RunViewModelTest`).
- `discard()` phải xoá `routePoints` (nếu không, màn hình sau sẽ vẽ lại đường cũ).
- `start()` khi đang `RUNNING` → no-op, **không** reset chỉ số.
- `RealGpsSource` không được ném `SecurityException` ra ngoài `callbackFlow` — bọc `runCatching` và `close()`.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T07TrackingStateHolderTest*"` → PASS toàn bộ
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] File `TrackingStateHolder.kt` < 100 dòng

## Ghi chú cho Planner

`RealGpsSource` không có test JVM (cần thiết bị thật). Test chỉ phủ `TrackingStateHolder` — phần có logic thật.
