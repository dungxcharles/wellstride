# Verify T13 — `HistoryScreen`

> Task: [`plan/t13-history-screen.md`](../../plan/t13-history-screen.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- T09, T10 xong (T17 xong thì mới test được phần AI)

## Các bước

```bash
./gradlew :app:installDebug

# 1. Trạng thái rỗng
adb shell pm clear com.example.wellstride
adb shell am start -n com.example.wellstride/.MainActivity
# -> vào màn History

# 2. Tạo vài bản ghi bằng Demo Mode (T19) hoặc chạy thật
```

## Ma trận kiểm tay

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | DB rỗng, mở History | Hiện thông điệp động viên, **không** hiện thẻ 7 ngày rỗng |
| 2 | Có 3 buổi chạy | Thẻ 7 ngày hiện đúng tổng km, tổng kcal, số buổi = 3 |
| 3 | Cuộn danh sách | Mượt, không giật |
| 4 | Bấm vào 1 item | Mở rộng hiện `summary`, `strength`, `improvement`, `recoveryTip` |
| 5 | Buổi chạy có `score = null` | Hiện `--/10`, không crash |
| 6 | Buổi chạy có `avgPace = 0` | Hiện `--:--` |
| 7 | Bấm Xoá → xác nhận | Item biến mất ngay, thẻ 7 ngày cập nhật lại |
| 8 | Xoá item cuối cùng | Chuyển về empty state ngay |
| 9 | Xoá item ở giữa danh sách 10 item | Các item còn lại không bị nhảy vị trí |
| 10 | `aiFeedback` bị sửa thành chuỗi rác trong DB | Ẩn phần chi tiết, không crash |

## Kiểm tra dòng 9 bằng ADB (tuỳ chọn)

```bash
# Đếm item trước/sau khi xoá để chắc LazyColumn dùng key
adb shell run-as com.example.wellstride \
  sqlite3 databases/wellstride.db "SELECT COUNT(*) FROM run_sessions;"
```

## Bằng chứng cần ghi vào `evident.md`

Bảng 10 dòng với kết quả Đạt/Không.

## Fail nếu

- Thẻ 7 ngày hiện khi DB rỗng
- Xoá item làm nhảy vị trí các item khác (thiếu `key = { it.id }`)
- Crash khi `aiFeedback` hỏng
- Xoá item cuối mà vẫn còn hiện danh sách rỗng
