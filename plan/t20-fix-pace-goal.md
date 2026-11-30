# T20-FIX — `PACE`: `nextGoal` phải khó hơn, không dễ hơn

> **PLAN.md:** 3.7 (sửa lỗi phát hiện ở T17/T20) · **Ngày 3 / Tối** · **Phụ thuộc:** T17, T20 · **Kiểm chứng:** [`test/unit/T20NextGoalPolicyTest.kt`](../test/unit/T20NextGoalPolicyTest.kt) + kiểm tay
> **Trạng thái:** ⬜ TODO

## Vì sao có task này

`withSaneNextGoal` (T17) và `OfflineRuleCoachProvider.nextGoalValue` đều nhân mục tiêu với **1,05–1,10** khi đạt. Đúng cho `DISTANCE` (km) và `TIME` (phút) — số lớn hơn là khó hơn.

**Sai cho `PACE`:** `targetValue` là **phút/km**, nên nhân lên là **chậm hơn** — tức mục tiêu buổi sau **dễ hơn** buổi vừa đạt. Ví dụ: đạt 5,0 phút/km → gợi ý 5,5 phút/km.

Worker T20 đã phát hiện và **dừng lại báo Planner** thay vì tự sửa (đúng luật). Planner xác nhận đây là lỗi thật và tách thành task này.

## Việc phải làm

- [ ] `ui/RunViewModel.kt` — `withSaneNextGoal`: khi `nextGoalType == GoalType.PACE` thì kẹp vào khoảng **`[target * 0.95, target * 0.90]`** (nhanh hơn 5–10 %), không phải `[1.05, 1.10]`. Chú ý thứ tự tham số của `coerceIn(min, max)` — với PACE thì **min là 0,90·target**, max là **0,95·target**.
- [ ] `data/AiCoachProvider.kt` — `OfflineRuleCoachProvider.nextGoalValue`: `PACE` dùng `NEXT_GOAL_MULTIPLIER_PACE = 0.95f` thay cho `1.10f`.
- [ ] `data/GeminiApiService.kt` — `DESC_NEXT_GOAL_VALUE`: thêm câu nói rõ **PACE thì phải NHỎ hơn** (nhanh hơn), các loại khác thì lớn hơn.
- [ ] Thêm 2 test vào `app/src/test/.../T20NextGoalPolicyTest.kt`:
  - `paceGoalMet_suggestionIsFaster` — mục tiêu `PaceGoal(5f)`, chạy đạt, coach trả `5.5f` ⇒ lưu **4.75** (kẹp về 0,95·5).
  - `paceGoalNotMet_keepsOldTarget` — chưa đạt ⇒ giữ **5.0**.

## Edge case bắt buộc

- `DISTANCE`/`TIME` **không được đổi hành vi** — 4 test cũ của `T20NextGoalPolicyTest` phải vẫn xanh nguyên.
- `nextGoalType != input.goalType` → vẫn giữ nguyên giá trị model trả (không kẹp), như hiện tại.
- `PaceGoal` có `MIN_PACE_DISTANCE_METERS` riêng; không đụng vào.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL, không warning
- [ ] `./gradlew :app:testDebugUnitTest` → **166 + 2 = 168** test, 0 fail. **Không sửa test cũ nào.**
- [ ] Kiểm tay trên `emulator-5554`: chọn mục tiêu `PACE 5.0`, chạy đạt, `Finish` → thẻ "Gợi ý buổi chạy tới" hiện **nhịp nhỏ hơn 5.0** (nhanh hơn), không phải 5.5
- [ ] `git status` chỉ có `RunViewModel.kt`, `AiCoachProvider.kt`, `GeminiApiService.kt`, `T20NextGoalPolicyTest.kt` (+ `CURRENT.md`, `evident.md`)

## Ghi chú cho Planner

Đây là task **nhỏ** (~10 dòng + 2 test). Nếu worker sửa quá 4 file nguồn thì đã lan phạm vi. Planner kiểm bằng `git diff --stat`: `AiCoachProvider.kt` phải là 1 hằng số mới + 1 dòng `if`.
