# T13 — `ui/HistoryScreen.kt`

> **PLAN.md:** 2.5 · **Ngày 2 / Chiều** · **Phụ thuộc:** T05, T09, T10, T15 · **Kiểm chứng:** [`test/verify/T13-history-screen.md`](../test/verify/T13-history-screen.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Màn hình tổng kết: khung đánh giá AI (khi vừa hoàn thành buổi chạy), thẻ 7 ngày, danh sách buổi chạy có điểm AI, mở rộng chi tiết, xoá được phiên.

## Đọc trước

- [`Spec.md`](../Spec.md) §5.3
- [`plan/t05-persistence.md`](t05-persistence.md) — `WeekSummary`, `RunSession`
- [`plan/t15-coach-feedback-api.md`](t15-coach-feedback-api.md) — `CoachFeedbackParser`

## Hợp đồng API

```kotlin
package com.example.wellstride.ui

@Composable
fun HistoryScreen(
    ui: RunUiState,
    history: List<RunSession>,
    weekSummary: WeekSummary,
    onDelete: (Int) -> Unit,
    onNavigateHome: () -> Unit,
    contentPadding: PaddingValues = PaddingValues()
)
```

## Việc phải làm

- [ ] Thanh đầu / nút quay lại `Home` (`onNavigateHome`)
- [ ] **Khung Summary AI gần nhất** (hiển thị trên cùng khi `ui.aiLoading` hoặc `ui.aiFeedback != null`, nối trọn vẹn ở T17):
  - [ ] Khi `ui.aiLoading == true` → hiển thị `CircularProgressIndicator` + nhãn đang phân tích AI (chỉ số buổi chạy vừa lưu vẫn hiển thị ngay trong danh sách)
  - [ ] Khi `ui.aiFeedback != null` → hiển thị điểm `/10`, `summary`, `strength`, `improvement`, `recoveryTip`
- [ ] **Empty state**: khi `history.isEmpty() && !ui.aiLoading` → hiện thông điệp động viên chạy buổi đầu tiên (icon + 1 câu), **không** hiện thẻ 7 ngày rỗng
- [ ] Thẻ tổng kết 7 ngày: Tổng `km` (1 chữ số thập phân), Tổng `kcal`, Số buổi chạy (lấy từ `weekSummary`, tự cập nhật ngay khi xoá)
- [ ] `LazyColumn` (áp `contentPadding`, dùng `key = { it.id }`) mỗi item: ngày (`dd/MM/yyyy HH:mm`), `km`, thời gian, pace, badge `Đạt`/`Chưa đạt`, điểm AI `/10`
- [ ] Bấm vào item → mở rộng hiện `summary`, `strength`, `improvement`, `recoveryTip` (parse từ `aiFeedback` JSON bằng `CoachFeedbackParser.parse(session.aiFeedback)`)
- [ ] Nút **Xoá phiên chạy** trên mỗi item, có `AlertDialog` xác nhận

## Edge case bắt buộc

- `score == null` → hiện `--/10`, không crash.
- `aiFeedback` không parse được (chuỗi rỗng/hỏng) → ẩn phần chi tiết, **không** crash. Bọc `runCatching`.
- `avgPace == 0f` → hiện `--:--`.
- `nextGoalType`/`nextGoalValue` null → item vẫn hiện bình thường.
- Xoá item cuối cùng → chuyển về empty state ngay, không cần reload.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] Kiểm chứng tay theo [`test/verify/T13-history-screen.md`](../test/verify/T13-history-screen.md)
- [ ] Cuộn 50 item không giật (dùng `key` trong `LazyColumn`)

## Ghi chú cho Planner

`key = { it.id }` trong `LazyColumn` là bắt buộc để xoá item không bị nhảy vị trí.
