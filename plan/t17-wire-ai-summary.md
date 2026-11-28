# T17 — Nối AI vào ViewModel & màn hình Tổng kết

> **PLAN.md:** 3.3 · **Ngày 3 / Sáng** · **Phụ thuộc:** T09, T13, T16 · **Kiểm chứng:** [`test/verify/T17-wire-ai-summary.md`](../test/verify/T17-wire-ai-summary.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Hoàn thiện luồng đầu-cuối sau khi bấm `Finish`: lưu thông số **ngay**, chuyển sang `HistoryScreen` hiện chỉ số **ngay**, khung Summary AI hiện `CircularProgressIndicator`, rồi cập nhật điểm/nhận xét/gợi ý 1 chạm ở Home — không bao giờ chặn UI, kể cả khi tắt mạng.

## Đọc trước

- [`plan/t09-run-viewmodel.md`](t09-run-viewmodel.md) — `finishRun()`
- [`plan/t13-history-screen.md`](t13-history-screen.md) — khung Summary AI trên `HistoryScreen`
- [`plan/t16-ai-coach-provider.md`](t16-ai-coach-provider.md) — `SafeAiCoachProvider`

## Việc phải làm

- [ ] Rà soát & hoàn thiện `RunViewModel.finishRun()` đúng thứ tự 6 bước:
  1. Nếu `isSaving || lastSavedId != null` → dừng (chặn double-tap)
  2. `holder.finish()`; nếu `distanceMeters < 50f` → `suggestDiscard = true`, dừng, không lưu
  3. `insert(session)` với `score = null`, `aiFeedback = ""`, `nextGoal* = null` → lấy `id`
  4. `ui.lastSavedId = id`, `ui.aiLoading = true`
  5. `coach.evaluate(CoachInput(...))`
  6. `update(session.copy(score = feedback.score, aiFeedback = CoachFeedbackParser.fallbackJson(feedback), nextGoalType = feedback.nextGoalType.name, nextGoalValue = feedback.nextGoalValue))` và đặt `ui.aiLoading = false`, `ui.aiFeedback = feedback`
- [ ] Bọc bước 5–6 trong `runCatching`; lỗi → `aiLoading = false`, `isSaving = false`, giữ `aiFeedback = null` và giữ nguyên bản ghi đã lưu
- [ ] Kiểm tra kết nối UI trên `MainActivity` + `HistoryScreen` + `HomeScreen`:
  - [ ] Sau `Finish` hợp lệ (`!ui.suggestDiscard`) → tự chuyển sang `Screen.HISTORY`
  - [ ] Chỉ số thực tế hiện ngay (từ `history` trong DB), không chờ AI
  - [ ] Khung nhận xét trên cùng của `HistoryScreen`: hiện `CircularProgressIndicator` khi `ui.aiLoading == true`; khi có `ui.aiFeedback` hiện đủ 5 mục (`score/10`, `summary`, `strength`, `improvement`, `recoveryTip`)
  - [ ] Quay lại `HomeScreen` → thẻ **"Gợi ý buổi chạy tới"** tự hiện theo `latestSession.nextGoalType` / `nextGoalValue` vừa cập nhật

## Edge case bắt buộc

- Người dùng rời màn hình khi `aiLoading == true` → coroutine vẫn chạy trong `viewModelScope`; nếu ViewModel bị clear thì bản ghi vẫn còn trong DB với `score = null` (chấp nhận được, ghi rõ trong `evident.md`).
- Bấm `Finish` 2 lần → chỉ 1 bản ghi (đã chặn bằng `lastSavedId`).
- `aiFeedback` lưu vào DB là **chuỗi JSON** cùng schema với Gemini (dùng `CoachFeedbackParser.fallbackJson`), không lưu text thô.
- Tắt mạng → `SafeAiCoachProvider` trả feedback offline, UI vẫn hiện đủ 5 mục.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] `./gradlew testDebugUnitTest --tests "*T09RunViewModelTest*"` vẫn PASS (không phá T09)
- [ ] Kiểm chứng tay theo [`test/verify/T17-wire-ai-summary.md`](../test/verify/T17-wire-ai-summary.md)
- [ ] Tắt Wi-Fi, chạy Demo → thẻ đánh giá vẫn hiện, không crash

## Ghi chú cho Planner

Điểm dễ sai: gọi AI **trước** khi insert. Planner sẽ kiểm tra thứ tự này trong diff.
