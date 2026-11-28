# T09 — `ui/RunViewModel.kt`

> **PLAN.md:** 2.1 · **Ngày 2 / Sáng** · **Phụ thuộc:** T05, T07, T15, T16 · **Kiểm chứng:** [`test/unit/T09RunViewModelTest.kt`](../test/unit/T09RunViewModelTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Một ViewModel duy nhất điều phối 3 màn hình, quan sát `TrackingStateHolder`, ghi Room, gọi AI — và **test được trên JVM** nhờ 3 phụ thuộc đều là interface.

## Đọc trước

- [`plan/t05-persistence.md`](t05-persistence.md), [`plan/t07-location-source.md`](t07-location-source.md), [`plan/t15-coach-feedback-api.md`](t15-coach-feedback-api.md), [`plan/t16-ai-coach-provider.md`](t16-ai-coach-provider.md)
- [`test/unit/T09RunViewModelTest.kt`](../test/unit/T09RunViewModelTest.kt)

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.ui

data class RunUiState(
    val tracking: com.example.wellstride.service.TrackingState = com.example.wellstride.service.TrackingState(),
    val weightKg: Float = 60f,
    val aiLoading: Boolean = false,
    val aiFeedback: com.example.wellstride.data.CoachFeedback? = null,
    val lastSavedId: Int? = null,
    val suggestDiscard: Boolean = false
)

class RunViewModel(
    private val repository: com.example.wellstride.data.RunRepository,
    private val coach: com.example.wellstride.data.AiCoachProvider,
    private val prefs: com.example.wellstride.data.UserPrefs,
    private val holder: com.example.wellstride.service.TrackingStateHolder
) : ViewModel() {
    val ui: StateFlow<RunUiState>
    val history: StateFlow<List<com.example.wellstride.data.RunSession>>
    val weekSummary: StateFlow<com.example.wellstride.data.WeekSummary>

    fun startRun(goal: com.example.wellstride.domain.RunGoal, isDemo: Boolean = false)
    fun pauseRun()
    fun resumeRun()
    fun finishRun()
    fun discardRun()
    fun deleteRun(id: Int)
    fun updateWeight(kg: Float)
}
```

## Quy tắc hành vi (chính xác)

| Tình huống | Kết quả |
| :--- | :--- |
| Khởi tạo `RunViewModel` | `ui.weightKg` đọc từ `prefs.weightKg` |
| `startRun(goal, isDemo)` | reset `lastSavedId = null`, `aiFeedback = null`, `aiLoading = false`, `suggestDiscard = false`, `isSaving = false`, rồi gọi `holder.start(goal)` |
| `finishRun()` khi `distanceMeters < 50f` | gọi `holder.finish()`, đặt `ui.suggestDiscard = true`, **không** ghi DB, **không** gọi AI, state vẫn `FINISHED` |
| `finishRun()` khi `distanceMeters >= 50f` | chặn gọi lặp đồng bộ bằng `isSaving \|\| lastSavedId != null` → gọi `holder.finish()` → ghi Room ngay (không chờ AI) → `lastSavedId` có giá trị → `aiLoading = true` → gọi `coach.evaluate(...)` → serialize bằng `CoachFeedbackParser.fallbackJson(feedback)` + `update(session)` với `score`/`aiFeedback`/`nextGoal*` → `aiLoading = false`, `isSaving = false` |
| `coach.evaluate` ném exception | `aiLoading = false`, `isSaving = false`, `aiFeedback = null`, giữ nguyên bản ghi đã lưu trong DB, **không** crash |
| `updateWeight(kg)` | ghi vào `prefs.weightKg`, cập nhật `ui.weightKg` |
| `deleteRun(id)` | `repository.delete(id)` (làm `history` và `weekSummary` tự cập nhật ngay) |
| `discardRun()` | `holder.discard()`, reset `lastSavedId = null`, `aiFeedback = null`, `aiLoading = false`, `suggestDiscard = false`, `isSaving = false` |

## Việc phải làm

- [ ] Constructor đúng 4 tham số, đúng thứ tự như trên
- [ ] `ui` = `combine(holder.state, internalState)` → `stateIn(viewModelScope, SharingStarted.Eagerly, RunUiState(weightKg = prefs.weightKg))`
- [ ] `history` = `repository.observeRuns().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())`
- [ ] `weekSummary` = dẫn xuất từ `history` (lọc các phiên trong `7×24 giờ` gần nhất, tính `totalKm`, `totalCalories`, `sessionCount`) → `stateIn(viewModelScope, SharingStarted.Eagerly, WeekSummary(0f, 0, 0))` để `HistoryScreen` cập nhật ngay khi xoá buổi chạy

> **Quyết định của Planner:**
> 1. Dùng `SharingStarted.Eagerly` (không phải `WhileSubscribed`) để test JVM đọc được `ui.value` mà không cần collector.
> 2. ViewModel **không** giữ `Context`. Việc gửi `ContextCompat.startForegroundService(...)` cho `ACTION_START` / `ACTION_START_DEMO` thuộc về `MainActivity` (T10). ViewModel chỉ gọi `holder.*`, còn `TrackingService` (T08) tự quan sát `holder.state` để đồng bộ `PAUSED`/`FINISHED`/`IDLE` và tự dừng. Nhờ vậy test JVM hoàn toàn không cần `Context`.

## Edge case bắt buộc

- `finishRun()` gọi 2 lần liên tiếp → chỉ lưu **một** bản ghi (chặn đồng bộ bằng cờ `isSaving` kết hợp `lastSavedId != null`, tránh double-insert khi `repository.insert` đang suspend trên IO).
- Chạy buổi thứ 2 trong cùng phiên mở app: `startRun()` **bắt buộc** reset `lastSavedId = null`, `aiFeedback = null`, `suggestDiscard = false`, `isSaving = false` để buổi thứ 2 lưu bình thường.
- `discardRun()` **bắt buộc** reset `suggestDiscard = false` để hộp thoại gợi ý huỷ không bị kẹt.
- `finishRun()` phải dùng `viewModelScope.launch` và không block main thread.
- `avgPace` lưu vào DB lấy từ `RunCalculator.averagePaceMinPerKm(...)`, `null` → lưu `0f`.
- `targetType` lưu bằng `goal.type.name` (`"DISTANCE"` / `"TIME"` / `"PACE"`).

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T09RunViewModelTest*"` → PASS toàn bộ
- [ ] Không import `android.content.Context` trong `RunViewModel.kt`
- [ ] Không có `GlobalScope`, không `runBlocking`

## Ghi chú cho Planner

Test dùng `kotlinx-coroutines-test` (`runTest`, `Dispatchers.setMain`). Nhờ T15/T16 đã xong ở Đợt B, `T09RunViewModelTest` biên dịch và chạy thẳng không cần stub.
