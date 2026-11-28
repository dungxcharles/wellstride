# Verify T11 — `HomeScreen`

> Task: [`plan/t11-home-screen.md`](../../plan/t11-home-screen.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- T09, T10 xong

## Các bước

```bash
./gradlew :app:installDebug
adb shell am start -n com.example.wellstride/.MainActivity

# Xoá dữ liệu app để test trạng thái DB rỗng
adb shell pm clear com.example.wellstride
adb shell am start -n com.example.wellstride/.MainActivity
```

## Ma trận kiểm tay

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Mở app lần đầu (DB rỗng) | **Không** có thẻ "Gợi ý buổi chạy tới" |
| 2 | Bấm nút cân nặng | Đổi được, mặc định `60 kg` |
| 3 | Đổi cân nặng → tắt app → mở lại | Vẫn giữ giá trị mới |
| 4 | Chọn `DISTANCE`, nhập `0.2` | Nút Start bị disable + hiện lỗi (min 0.5) |
| 5 | Chọn `DISTANCE`, nhập `5` | Nút Start bật |
| 6 | Chuyển sang `TIME` | Ô nhập bị xoá trắng (không giữ `5`) |
| 7 | Chọn `TIME`, nhập `400` | Nút Start bị disable (max 300) |
| 8 | Nhập chữ vào ô số | Không gõ được chữ |
| 9 | Nhấn giữ logo 3 giây | `ModalBottomSheet` Demo Mode mở ra |
| 10 | Nhấn nhanh logo | Không mở Demo Mode |
| 11 | Bấm Start | Chuyển sang `ActiveRunScreen`, service chạy |
| 12 | Sau khi có 1 buổi chạy có `nextGoal`, về Home | Thẻ gợi ý hiện ra, bấm 1 lần điền đúng vào form |

## Bằng chứng cần ghi vào `evident.md`

Bảng 12 dòng với kết quả Đạt/Không. Riêng dòng 1 và 12 là quan trọng nhất.

## Fail nếu

- Thẻ gợi ý hiện khung trống khi DB rỗng
- Đổi loại mục tiêu mà giữ nguyên số đã nhập
- Demo Mode mở được bằng cách khác ngoài long-press
- Bàn phím cho phép nhập chữ
