# T15 — `CoachFeedback` + `GeminiApiService`

> **PLAN.md:** 3.1 · **Ngày 3 / Sáng** · **Phụ thuộc:** T01, T04 · **Kiểm chứng:** [`test/unit/T15CoachFeedbackJsonTest.kt`](../test/unit/T15CoachFeedbackJsonTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Gọi Gemini REST API với Structured Output, parse bằng Gson về `CoachFeedback` — và parse **không được ném exception** khi JSON hỏng.

## Đọc trước

- [`Spec.md`](../Spec.md) §11 (systemInstruction + responseSchema)
- [`plan/t16-ai-coach-provider.md`](t16-ai-coach-provider.md) — nơi `CoachFeedback` được dùng

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.data

data class CoachFeedback(
    val score: Int,
    val summary: String,
    val strength: String,
    val improvement: String,
    val recoveryTip: String,
    val nextGoalType: com.example.wellstride.domain.GoalType,
    val nextGoalValue: Float
)

interface GeminiApiService {
    /**
     * Nhận chuỗi JSON ngắn mô tả buổi chạy (`CoachInput`), tự đóng gói vào
     * payload Gemini REST (`systemInstruction`, `contents`, `generationConfig` + `responseSchema`),
     * gọi API và trả về raw JSON body của Gemini.
     */
    suspend fun generateFeedback(requestJson: String): String
}

class RetrofitGeminiApiService(
    private val apiKey: String = com.example.wellstride.BuildConfig.GEMINI_API_KEY
) : GeminiApiService

object CoachFeedbackParser {
    fun parse(raw: String): CoachFeedback?          // null nếu hỏng
    fun fallbackJson(feedback: CoachFeedback): String
}
```

## Việc phải làm

- [ ] `CoachFeedback.kt`: data class + `CoachFeedbackParser`
  - [ ] `parse(raw)`: nếu JSON có khoá `candidates` → bóc `candidates[0].content.parts[0].text` rồi parse tiếp; nếu không → parse thẳng thành `CoachFeedback`. Bọc `runCatching`, trả `null` khi lỗi
  - [ ] **Quan trọng về Gson + Kotlin:** **không** gọi thẳng `gson.fromJson(str, CoachFeedback::class.java)` vì Gson dùng reflection bỏ qua null-safety của Kotlin (với `"{}"` hoặc thiếu `recoveryTip`, Gson vẫn trả object có field `null` mà không ném lỗi!). Phải parse sang `JsonObject` (`JsonParser.parseString(str).asJsonObject`) và kiểm tra tường minh đủ cả **7 trường bắt buộc** tồn tại, đúng kiểu, không null/blank
  - [ ] `nextGoalType` map từ `String` sang `GoalType` bằng `GoalType.entries.firstOrNull { it.name == s }`, không khớp → `null`
  - [ ] `score` clamp về `1..10` sau khi parse
  - [ ] `fallbackJson(feedback)` trả về **object 7 trường** (không bọc envelope), để `parse` đọc lại được (roundtrip)
- [ ] `GeminiApiService.kt`: interface + Retrofit nội bộ + impl `RetrofitGeminiApiService`
  - [ ] `OkHttpClient` với `connectTimeout`/`readTimeout` = **15 giây**
  - [ ] Base URL `https://generativelanguage.googleapis.com/`
  - [ ] Endpoint `v1beta/models/gemini-3.5-flash-lite:generateContent`
  - [ ] Key truyền qua header `x-goog-api-key` (lấy `BuildConfig.GEMINI_API_KEY`)
  - [ ] **Quan trọng về Retrofit:** interface Retrofit nội bộ nhận `@Body body: RequestBody` (media type `"application/json"`) và trả `ResponseBody` (gọi `.string()`), **không** truyền `String` trực tiếp qua `GsonConverterFactory` (sẽ bị bọc thêm dấu ngoặc kép JSON!)
  - [ ] `RetrofitGeminiApiService.generateFeedback(requestJson)` tự dựng body gồm `systemInstruction` (Spec §11.1), `contents` (chứa `requestJson`), `generationConfig` với `responseMimeType = "application/json"` + `responseSchema` 7 trường (Spec §11.2), `temperature = 0.4`

## Edge case bắt buộc

- **Không** gọi mạng thật trong unit test. Test chỉ gọi `CoachFeedbackParser`.
- `parse` trả `null` (không ném) với: chuỗi rỗng, `"{}"`, JSON thiếu 1 trường bắt buộc, `candidates` rỗng, `nextGoalType = "FOO"`.
- `score = 0` trong JSON → clamp thành `1`. `score = 99` → `10`.
- Không log API key ra Logcat.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T15CoachFeedbackJsonTest*"` → PASS toàn bộ
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] `grep -r "AIza" app/src/` không có kết quả (không hardcode key)

## Ghi chú cho Planner

`parse` trả `null` thay vì ném là hợp đồng quan trọng: `SafeAiCoachProvider` (T16) dựa vào đó để fallback.
