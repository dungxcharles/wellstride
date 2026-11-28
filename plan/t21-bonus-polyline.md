# T21 — *(Bonus)* Xem lại Polyline ở Lịch sử

> **PLAN.md:** 3.7 · **Ngày 3 / Tối** · **Phụ thuộc:** T05, T09, T13 · **Kiểm chứng:** [`test/verify/T21-bonus-polyline.md`](../test/verify/T21-bonus-polyline.md)
> **Trạng thái:** ⏭️ TÙY CHỌN — cắt trước tiên nếu thiếu thời gian

## Mục tiêu

Chứng minh OCP #4 có tác dụng thật: cột `routePoints` đã có sẵn từ T05, chỉ cần lưu và hiển thị — **không migrate DB, không sửa UI cũ**.

## Đọc trước

- [`plan/t05-persistence.md`](t05-persistence.md) — cột `routePoints: String? = null`
- [`plan/t13-history-screen.md`](t13-history-screen.md) — nơi thêm hộp thoại chi tiết

## Việc phải làm

- [ ] Khi `Finish`, serialize `routePoints` thành `"lat,lng;lat,lng;..."` và lưu vào cột
  - [ ] Giới hạn 2000 điểm đầu (chống phình DB), ghi rõ trong KDoc
- [ ] Trong hộp thoại chi tiết buổi chạy ở `HistoryScreen`: nếu `routePoints != null` → hiện `MapView` nhỏ (cao 200dp) vẽ `Polyline`
- [ ] `onDetach()` cho `MapView` trong hộp thoại (giống T12)

## Edge case bắt buộc

- `routePoints == null` (buổi chạy cũ) → ẩn bản đồ, không crash.
- Chuỗi hỏng → bọc `runCatching`, ẩn bản đồ.
- Không thêm dependency mới.
- Không đổi schema DB (cột đã tồn tại) — nếu bạn thấy cần đổi, bạn đang làm sai.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest` vẫn PASS (không hồi quy)
- [ ] Mở chi tiết một buổi chạy mới → thấy tuyến đường
- [ ] Kiểm chứng tay theo [`test/verify/T21-bonus-polyline.md`](../test/verify/T21-bonus-polyline.md)

## Ghi chú cho Planner

Task này tồn tại để trả lời câu hỏi "OCP của em có thật hay chỉ nói?". Nếu cắt, Planner sẽ hỏi miệng và chấp nhận câu trả lời lý thuyết.
