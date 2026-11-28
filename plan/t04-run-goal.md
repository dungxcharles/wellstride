# T04 — `domain/RunGoal.kt` (OCP #3)

> **PLAN.md:** 1.4 · **Ngày 1 / Chiều** · **Phụ thuộc:** T01 · **Kiểm chứng:** [`test/unit/T04RunGoalTest.kt`](../test/unit/T04RunGoalTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Đóng gói 3 loại mục tiêu vào `sealed interface RunGoal` để thêm loại mới (CalorieGoal, StepGoal) về sau mà **không sửa** UI/ViewModel.

## Đọc trước

- [`Spec.md`](../Spec.md) §5.2 (bảng tiến độ & `isGoalMet`)
- [`test/unit/T04RunGoalTest.kt`](../test/unit/T04RunGoalTest.kt) — test là đặc tả chi tiết nhất

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.domain

enum class GoalType { DISTANCE, TIME, PACE }

sealed interface RunGoal {
    val type: GoalType
    val targetValue: Float
    fun progressPercent(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Float
    fun isMet(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): Boolean
    fun statusText(distanceMeters: Float, durationSeconds: Long, avgPaceMinPerKm: Float?): String
}

data class DistanceGoal(override val targetValue: Float) : RunGoal
data class TimeGoal(override val targetValue: Float) : RunGoal
data class PaceGoal(override val targetValue: Float) : RunGoal
```

## Quy tắc tính (chính xác)

| Loại | `progressPercent` | `isMet` |
| :--- | :--- | :--- |
| `DistanceGoal` | `min(100f, (distanceMeters / 1000f) / target * 100f)` | `distanceMeters / 1000f >= target` |
| `TimeGoal` | `min(100f, (durationSeconds / 60f) / target * 100f)` | `durationSeconds / 60f >= target` |
| `PaceGoal` | luôn `0f` (UI dùng `statusText`) | `distanceMeters >= 100f && avgPace != null && avgPace <= target` |

`statusText`:

- `DistanceGoal`: đạt → `"Đạt mục tiêu"`, chưa → `"Còn lại %.1f km"` (dùng `Locale.US`, với phần còn lại `max(0f, targetValue - distanceMeters / 1000f)`)
- `TimeGoal`: đạt → `"Đạt mục tiêu"`, chưa → `"Còn lại %d phút"` (với `max(0, ceil((targetValue - durationSeconds / 60f)).toInt())` hoặc `(targetValue - durationSeconds / 60f).roundToInt().coerceAtLeast(0)`)
- `PaceGoal`: `avgPace == null || targetValue <= 0f` → `"--:--"`; `avgPace <= targetValue` → `"Đạt nhịp"`; ngược lại (`avgPace > targetValue`) → `"Chậm hơn %d giây/km"` với `delta = ((avgPace - targetValue) * 60).roundToInt()`

## Edge case bắt buộc

- `targetValue <= 0f` → `progressPercent` = `0f`, `isMet` = `false` cho **cả 3 loại** (chống chia 0).
- `progressPercent` không bao giờ âm, không bao giờ > 100.
- `PaceGoal` với `distanceMeters < 100f` → `isMet = false` dù `avgPace` tốt; nhưng `statusText` vẫn phải dựa trên `avgPace <= targetValue` để **không bao giờ in số giây âm** (vd `"Chậm hơn -30 giây/km"`).
- Không dùng `android.location.Location`, không dùng `Context`.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T04RunGoalTest*"` → PASS toàn bộ
- [ ] Không có `when` nào bị non-exhaustive
- [ ] File < 120 dòng, không magic number

## Ghi chú cho Planner

`sealed interface` + `data class` cùng file là chủ đích: người mới đọc 1 file hiểu hết 3 loại mục tiêu.
