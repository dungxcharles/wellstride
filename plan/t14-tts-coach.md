# T14 — Smart Pacing Coach (TTS tiếng Việt)

> **PLAN.md:** 2.6 · **Ngày 2 / Tối** · **Phụ thuộc:** T06, T08 · **Kiểm chứng:** [`test/unit/T14CoachPolicyTest.kt`](../test/unit/T14CoachPolicyTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Giọng nói nhắc nhịp bằng tiếng Việt, chống spam bằng cooldown, và **quyết định phát hay không là hàm thuần** để test được.

## Đọc trước

- [`Spec.md`](../Spec.md) §2.2, §5.2
- [`plan/t06-run-calculator.md`](t06-run-calculator.md) — `isSlowPace`, `isCooldownElapsed`, `crossedMilestone`

## Hợp đồng API

Toàn bộ **quyết định** nằm trong `RunCalculator` (đã có ở T06). Task này chỉ thêm phần I/O:

```kotlin
package com.example.wellstride.service

class VoiceCoach(
    private val context: Context,
    private val onBanner: (String) -> Unit
) {
    fun speak(text: String)
    fun shutdown()
    val isLanguageAvailable: Boolean
}
```

## Việc phải làm

- [ ] `VoiceCoach` khởi tạo `TextToSpeech(context) { status -> ... }`
- [ ] Dùng `Locale.forLanguageTag("vi-VN")` (tránh deprecation warning của constructor `Locale("vi", "VN")` trên Java 19+/API 36+), gán `tts.language = viLocale` và kiểm tra `isLanguageAvailable(viLocale) >= TextToSpeech.LANG_AVAILABLE`
- [ ] Nếu thiếu gói giọng VI → `isLanguageAvailable = false`, mọi lần `speak` chuyển sang `onBanner(text)` (banner chữ trên `ActiveRunScreen`)
- [ ] `speak` dùng `TextToSpeech.QUEUE_FLUSH`
- [ ] `shutdown()` gọi trong `TrackingService.onDestroy()`
- [ ] Xác định `targetPace` theo loại mục tiêu (thống nhất với `Spec.md` §5.2):
  - `PaceGoal` → `targetPace = goal.targetValue`
  - `DistanceGoal` → `targetPace = 6.5f` ở chế độ chạy thường (pace chuẩn mặc định theo `Spec.md` §5.2), hoặc `6.0f` ở Demo Mode (T19)
  - `TimeGoal` → `targetPace = null` (không nhắc chậm vì mục tiêu chỉ là thời gian)
- [ ] Trong `TrackingService`: mỗi lần có `publish(...)` mới (khi `runState == RUNNING`), kiểm tra:
  1. `isSlowPace(currentPace, targetPace)` liên tục `>= slowDurationSeconds` (`SLOW_DURATION_SECONDS = 30L`, hoặc `8L` trong Demo Mode) **và** `isCooldownElapsed(now, lastAnnounce, cooldownMillis)` → phát câu nhắc tăng tốc
  2. `crossedMilestone(prevPercent, curPercent, 50f)` hoặc `...80f` (chỉ `DISTANCE`/`TIME`) **và** `isCooldownElapsed(now, lastAnnounce, cooldownMillis)` → phát động viên
  3. `PACE`: `crossedMilestone` mỗi 1 km **và** `avgPace <= target` **và** `isCooldownElapsed(now, lastAnnounce, cooldownMillis)` → phát động viên
  4. Mọi lần phát phải qua `isCooldownElapsed` → nếu không qua thì **bỏ**, không xếp hàng

## Nội dung câu nói (chốt, không tự đổi)

| Loại | Câu |
| :--- | :--- |
| Nhắc tăng tốc | `"Pace hiện tại đang chậm hơn mục tiêu một chút, đẩy nhịp chân lên nhé!"` |
| Mốc 50% | `"Bạn đã đi được một nửa chặng đường, cố gắng duy trì nhé!"` |
| Mốc 80% | `"Sắp về đích rồi, giữ vững nhịp độ này!"` |
| Mỗi 1 km đạt nhịp | `"Một cây số đạt nhịp, rất tốt!"` |

## Edge case bắt buộc

- `currentPace == null` (chưa đủ dữ liệu) → **không** nhắc chậm.
- `TimeGoal` (`targetPace == null`) → **không** nhắc chậm. Không tự bịa pace mặc định cho `TimeGoal`.
- Cooldown 180 giây (`COOLDOWN_SECONDS = 180L`) áp cho **mọi** lần phát ở chế độ chạy thật, kể cả mốc 50%/80% (đúng Spec §2.2).
- Trong Demo Mode (T19), truyền qua tham số `slowDurationSeconds = 8L` và `cooldownMillis = 10_000L` — **không** sửa hằng số gốc trong `RunCalculator`.
- `tts.shutdown()` phải gọi đúng 1 lần; gọi 2 lần không crash nhưng ghi log.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T14CoachPolicyTest*"` → PASS toàn bộ
- [ ] Trên máy thật: chạy chậm 30 giây → nghe câu nhắc; 3 phút sau mới nhắc lại
- [ ] Máy không có TTS tiếng Việt → banner chữ hiện thay vì im lặng

## Ghi chú cho Planner

Test chỉ phủ phần quyết định (hàm thuần). Phần `TextToSpeech` kiểm tay — Planner sẽ hỏi trực tiếp khi bảo vệ.
