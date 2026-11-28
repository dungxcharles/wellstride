# T20 — Toàn bộ Unit Test xanh

> **PLAN.md:** 3.6 · **Ngày 3 / Chiều** · **Phụ thuộc:** T04–T19 · **Kiểm chứng:** [`test/verify/T20-test-suite-green.md`](../test/verify/T20-test-suite-green.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Chạy `./gradlew testDebugUnitTest` một lần, **tất cả** test trong `app/src/test/` xanh, không `@Ignore`, không sửa test.

## Đọc trước

- [`test/README.md`](../test/README.md) — bảng mapping đầy đủ
- [`plan/t06-run-calculator.md`](t06-run-calculator.md) — nơi tập trung logic nghiệp vụ

## Việc phải làm

- [ ] Copy **đủ 9 file** từ `test/unit/` sang `app/src/test/java/com/example/wellstride/`:

| File | Task | Phủ gì |
| :--- | :-- | :--- |
| `T04RunGoalTest.kt` | T04 | 3 loại mục tiêu, chia 0, `statusText` |
| `T06RunCalculatorTest.kt` | T06 | Haversine, lọc GPS, stride, pace, MET, milestone |
| `T07TrackingStateHolderTest.kt` | T07 | 4 trạng thái, chuyển sai = no-op |
| `T09RunViewModelTest.kt` | T09 | finish/discard/delete, chống lưu 2 lần |
| `T14CoachPolicyTest.kt` | T14 | cooldown, ngưỡng chậm, milestone |
| `T15CoachFeedbackJsonTest.kt` | T15 | parse JSON, clamp score, JSON hỏng |
| `T16AiCoachProviderTest.kt` | T16 | rule provider, decorator fallback |
| `T18ReminderPolicyTest.kt` | T18 | 4 điều kiện reminder |
| `T19DemoSimulationSourceTest.kt` | T19 | kịch bản 35 điểm |

- [ ] Xoá `ExampleUnitTest.kt` (test mặc định `2 + 2 = 4`, không còn giá trị)
- [ ] Chạy `./gradlew testDebugUnitTest`
- [ ] Nếu fail: **sửa code production**, không sửa test. Ghi rõ nguyên nhân vào `evident.md`.

## Edge case bắt buộc

- Test phải chạy được **offline** (không gọi mạng, không cần emulator).
- Không dùng `Thread.sleep` trong test.
- Không phụ thuộc thứ tự chạy test (mỗi test tự dựng fixture).
- Nếu một test fail vì hợp đồng API trong plan **không khả thi** → dừng, báo Planner (AGENT.md §7).

## Definition of Done

- [ ] `./gradlew testDebugUnitTest` → `BUILD SUCCESSFUL`, **0 failed**
- [ ] `app/build/reports/tests/testDebugUnitTest/index.html` mở được, số test khớp bảng trên
- [ ] `grep -rn "@Ignore" app/src/test/` → không có kết quả
- [ ] `./gradlew :app:assembleDebug` vẫn BUILD SUCCESSFUL

## Ghi chú cho Planner

Planner sẽ chạy lại lệnh này độc lập và đối chiếu số test. Báo cáo khống sẽ bị phát hiện ngay.
