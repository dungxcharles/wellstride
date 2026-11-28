# Verify T21 — *(Bonus)* Xem lại Polyline ở Lịch sử

> Task: [`plan/t21-bonus-polyline.md`](../../plan/t21-bonus-polyline.md) · Loại: **kiểm tay** · **Tùy chọn**

## Điều kiện tiên quyết

- T05, T13 xong
- T12 xong (để có `routePoints` trong state)

## Các bước

```bash
./gradlew testDebugUnitTest    # phải vẫn xanh (không hồi quy)
./gradlew :app:installDebug
```

## Ma trận kiểm tay

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Chạy thật > 200 m rồi `Finish` | Cột `routePoints` có dữ liệu |
| 2 | Vào History, mở chi tiết buổi vừa chạy | Có `MapView` nhỏ vẽ đúng tuyến đường |
| 3 | Mở chi tiết buổi chạy **cũ** (trước khi làm T21) | Ẩn bản đồ, không crash |
| 4 | Sửa `routePoints` thành chuỗi rác trong DB | Ẩn bản đồ, không crash |
| 5 | Mở/đóng dialog 10 lần | Không rò rỉ bộ nhớ (`onDetach` đã gọi) |

## Kiểm tra cột `routePoints`

```bash
adb shell run-as com.example.wellstride \
  sqlite3 databases/wellstride.db \
  "SELECT id, length(routePoints) FROM run_sessions ORDER BY id DESC LIMIT 3;"
```

**Kỳ vọng:** `length` > 0 với buổi chạy mới, `NULL` với buổi cũ.

## Bằng chứng cần ghi vào `evident.md`

Bảng 5 dòng + output truy vấn SQL.

## Fail nếu

- Phải đổi schema DB để làm được (chứng tỏ OCP #4 không hoạt động như thiết kế)
- Crash khi `routePoints` null hoặc hỏng
- Quên `onDetach()` trong dialog

## Nếu cắt task này

Ghi vào `evident.md`: `T21 — SKIPPED (thiếu thời gian)`. Planner sẽ hỏi miệng khi bảo vệ.
