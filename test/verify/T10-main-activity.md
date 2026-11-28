# Verify T10 — `MainActivity`: Edge-to-Edge & Quyền Runtime

> Task: [`plan/t10-main-activity.md`](../../plan/t10-main-activity.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- T03, T09 xong
- Máy/emulator **Android 12+** (để test approximate location) và **Android 13+** (POST_NOTIFICATIONS)

## Các bước

```bash
./gradlew :app:installDebug

# 1. Xoá quyền đã cấp để test lại từ đầu
adb shell pm revoke com.example.wellstride android.permission.ACCESS_FINE_LOCATION
adb shell pm revoke com.example.wellstride android.permission.ACCESS_COARSE_LOCATION
adb shell pm revoke com.example.wellstride android.permission.ACTIVITY_RECOGNITION
adb shell pm revoke com.example.wellstride android.permission.POST_NOTIFICATIONS

# 2. Mở app
adb shell am start -n com.example.wellstride/.MainActivity
```

## Ma trận kiểm tay

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Mở app, quan sát 3 màn hình | Không nội dung nào bị status bar / gesture bar đè |
| 2 | Từ chối Location hoàn toàn | Nút Start bị chặn, có giải thích + nút mở Settings |
| 3 | Chỉ cấp **Approximate location** | Cho chạy, hiện banner "vị trí gần đúng, quãng đường có thể sai lệch" |
| 4 | Từ chối `ACTIVITY_RECOGNITION` | Vẫn chạy được, số bước = 0, không crash |
| 5 | Từ chối `POST_NOTIFICATIONS` | App vẫn chạy, không có thông báo nhắc nhở |
| 6 | Xoay màn hình khi đang ở Home | Không crash, state mục tiêu còn nguyên |
| 7 | Bấm Back ở Home | Thoát app bình thường (không có dialog) |

## Kiểm tra Edge-to-Edge bằng lệnh

```bash
# Chụp màn hình để soát trực quan
adb exec-out screencap -p > /tmp/wellstride-home.png
```

Mở ảnh và kiểm: chữ/nút không nằm dưới thanh trạng thái ở trên, không nằm dưới gesture bar ở dưới.

## Bằng chứng cần ghi vào `evident.md`

Bảng 7 dòng ở trên với kết quả Đạt/Không, kèm tên máy + API level. Nếu có ảnh, ghi đường dẫn.

## Fail nếu

- Bất kỳ màn hình nào bị thanh hệ thống đè nội dung
- Start vẫn bấm được khi chưa có quyền Location
- Xin `ACTIVITY_RECOGNITION` trên API < 29 gây crash
- Dùng `onRequestPermissionsResult` thay vì `rememberLauncherForActivityResult`
