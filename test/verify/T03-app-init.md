# Verify T03 — `WellStrideApp` + `AppContainer`

> Task: [`plan/t03-app-init.md`](../../plan/t03-app-init.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- T02, T05, T07, T16 đã xong (manifest đã trỏ `.WellStrideApp`, đủ 4 class thật cho `AppContainer`)
- Đã tạo `WellStrideApp.kt` và `AppContainer.kt`

## Các bước

```bash
# 1. Build + cài
./gradlew :app:assembleDebug
./gradlew :app:installDebug

# 2. Mở app, kiểm tra không crash
adb shell am start -n com.example.wellstride/.MainActivity
sleep 3
adb logcat -d | grep -i "FATAL EXCEPTION" | tail -5

# 3. Hai NotificationChannel phải tồn tại
adb shell dumpsys notification --noredact | grep -i wellstride

# 4. osmdroid User-Agent đã set (mở ActiveRunScreen ở T12 sẽ thấy bản đồ;
#    ở bước này chỉ cần xác nhận không có log "user agent" của osmdroid)
adb logcat -d | grep -i osmdroid | tail -5
```

> *Ghi chú:* Việc đăng ký `PeriodicWorkRequest` của `ReminderWorker` và kiểm `dumpsys jobscheduler` thực hiện ở **T18** ngay phiên tiếp theo.

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 2 | Không có `FATAL EXCEPTION` |
| 3 | Thấy `wellstride_tracking` và `wellstride_reminder` |
| 4 | Không có cảnh báo thiếu user agent |

## Bằng chứng cần ghi vào `evident.md`

Output bước 2 (không FATAL) và bước 3 (2 channel).

## Fail nếu

- App crash lúc khởi động
- Chỉ có 1 channel hoặc không có channel nào
- `AppContainer` giữ `Activity` context (kiểm bằng đọc code: phải thấy `applicationContext`) hoặc vẫn còn stub thay vì 4 hiện thực thật
