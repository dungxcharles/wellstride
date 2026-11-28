# T16 — `data/AiCoachProvider.kt` (OCP #2)

> **PLAN.md:** 3.2 · **Ngày 3 / Sáng** · **Phụ thuộc:** T15 · **Kiểm chứng:** [`test/unit/T16AiCoachProviderTest.kt`](../test/unit/T16AiCoachProviderTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

3 hiện thực sau 1 interface: Gemini (online), Rule (offline), và Decorator bọc fallback — để đổi sang backend proxy về sau mà không sửa `RunViewModel`.

## Đọc trước

- [`PLAN.md`](../PLAN.md) §1.2 (OCP #2)
- [`plan/t15-coach-feedback-api.md`](t15-coach-feedback-api.md)

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.data

data class CoachInput(
    val distanceMeters: Float,
    val durationSeconds: Long,
    val averagePaceMinPerKm: Float?,
    val calories: Int,
    val goalType: com.example.wellstride.domain.GoalType,
    val goalTarget: Float,
    val isGoalMet: Boolean
)

interface AiCoachProvider {
    suspend fun evaluate(input: CoachInput): CoachFeedback
}

class GeminiCoachProvider(private val api: GeminiApiService) : AiCoachProvider

class OfflineRuleCoachProvider : AiCoachProvider

class SafeAiCoachProvider(
    private val primary: AiCoachProvider,
    private val fallback: AiCoachProvider
) : AiCoachProvider
```

## Quy tắc `OfflineRuleCoachProvider` (chính xác, phải khớp test)

| Trường | Công thức |
| :--- | :--- |
| `score` | `6 + (if (isGoalMet) 2 else 0) + (if (averagePaceMinPerKm != null && averagePaceMinPerKm <= 6.5f) 1 else 0)`, clamp `1..10` |
| `nextGoalType` | `= input.goalType` |
| `nextGoalValue` | `isGoalMet` → `goalTarget * 1.10f`; ngược lại → `goalTarget`. Làm tròn 1 chữ số thập phân |
| `summary` | `"Bạn đã hoàn thành X km trong Y phút."` (dùng `Locale.US`) |
| `strength` | `isGoalMet` → `"Hoàn thành mục tiêu đề ra"`; ngược lại → `"Đã duy trì vận động liên tục"` |
| `improvement` | `averagePaceMinPerKm == null` → `"Cần thêm dữ liệu GPS để đánh giá nhịp chạy"`; ngược lại → `"Giữ nhịp đều hơn ở nửa sau buổi chạy"` |
| `recoveryTip` | `calories >= 300` → `"Bù nước và giãn cơ đùi sau"`; ngược lại → `"Đi bộ thả lỏng 5 phút"` |

## Quy tắc `SafeAiCoachProvider`

```kotlin
override suspend fun evaluate(input: CoachInput): CoachFeedback =
    runCatching { primary.evaluate(input) }.getOrElse { fallback.evaluate(input) }
```

Bắt **mọi** `Throwable`: lỗi mạng, timeout, `SocketTimeoutException`, lỗi parse (`null` từ `CoachFeedbackParser` → `primary` phải ném để rơi vào fallback).

## Việc phải làm

- [ ] `AiCoachProvider.kt` chứa cả 3 class + `CoachInput` (1 file, đúng như cây file PLAN.md §2)
- [ ] `GeminiCoachProvider`:
  - [ ] Đóng gói `CoachInput` thành chuỗi JSON gọn (chỉ 7 trường số liệu buổi chạy, **không** bọc `systemInstruction`/`generationConfig` — phần envelope thuộc `RetrofitGeminiApiService` ở T15)
  - [ ] Gọi `api.generateFeedback(inputJson)`, truyền kết quả vào `CoachFeedbackParser.parse(...)`; `null` → `throw IllegalStateException("parse failed")` để `SafeAiCoachProvider` bắt và rơi về fallback
- [ ] `OfflineRuleCoachProvider`: đúng bảng trên, không random, không đọc thời gian hệ thống *(ghi chú nghiệp vụ: ở MVP giữ thống nhất công thức `goalTarget * 1.10f` khi `isGoalMet` theo bảng trên để khớp test; khi bảo vệ nếu giảng viên hỏi riêng trường hợp `PACE`, giải thích có thể mở rộng giảm 5% pace)*
- [ ] `SafeAiCoachProvider`: đúng 1 dòng `runCatching` như trên

## Edge case bắt buộc

- `OfflineRuleCoachProvider` với `goalTarget = 0f` → `nextGoalValue = 0f`, không `NaN`.
- `SafeAiCoachProvider` khi `primary` ném `OutOfMemoryError` → vẫn fallback (dùng `runCatching` bắt `Throwable`).
- `GeminiCoachProvider` không được ném khi `input.distanceMeters == 0f` (đã bị chặn ở ViewModel, nhưng vẫn phải chịu được).

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T16AiCoachProviderTest*"` → PASS toàn bộ
- [ ] Test dùng fake `AiCoachProvider` — **không** gọi mạng
- [ ] `OfflineRuleCoachProvider` cho cùng `CoachInput` 2 lần → cùng `CoachFeedback` (deterministic)

## Ghi chú cho Planner

Đây là task "khoe OCP" chính khi bảo vệ. Planner sẽ hỏi: "thêm provider mới thì sửa file nào?" — đáp án đúng là **không sửa file nào**, chỉ thêm class + đổi dây ở `AppContainer`.
