# Verify T08 — `TrackingService` (Foreground Service)

> Task: [`plan/t08-tracking-service.md`](../../plan/t08-tracking-service.md) · Loại: **kiểm tay** (cần máy thật / emulator có GPS)

## Điều kiện tiên quyết

- T03, T05, T07 xong
- Máy có GPS (hoặc emulator với mock location)

## Các bước

```bash
./gradlew :app:installDebug

# 1. Cấp quyền trước để không bị hộp thoại chặn
adb shell pm grant com.example.wellstride android.permission.ACCESS_FINE_LOCATION
adb shell pm grant com.example.wellstride android.permission.ACTIVITY_RECOGNITION
adb shell pm grant com.example.wellstride android.permission.POST_NOTIFICATIONS

# 2. Bật mock location trên emulator (nếu dùng emulator)
#    Extended controls -> Location -> set lat/lng, hoặc:
adb emu geo fix 105.8542 21.0285

# 3. Mở app, bấm Start
adb shell am start -n com.example.wellstride/.MainActivity
sleep 2
adb logcat -d | grep -i "TrackingService\|FATAL" | tail -20

# 4. Service phải đang chạy ở chế độ foreground
adb shell dumpsys activity services com.example.wellstride | grep -i "isForeground\|foregroundServiceType"

# 5. Khoá màn hình 60 giây rồi mở lại
adb shell input keyevent KEYCODE_POWER
sleep 60
adb shell input keyevent KEYCODE_POWER
```

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 3 | Không `FATAL EXCEPTION`; thấy log service khởi động |
| 4 | `isForeground=true`, `foregroundServiceType=location` |
| 5 | Đồng hồ vẫn tăng, quãng đường vẫn cộng |

## Kiểm tra tay trên UI (checkpoint Ngày 1)

> **Chỉ áp dụng từ T11** (khi `ActiveRunScreen` có nút Start/Pause/Resume/Finish/Discard).
> Ở T08 **chưa có UI**, nên phần này ghi `CHƯA KIỂM ĐƯỢC — chờ T11`, KHÔNG đánh `Không đạt`.
> Thay vào đó, T08 kiểm service bằng adb:

```bash
# Cấp quyền (không cần UI)
adb shell pm grant com.example.wellstride android.permission.ACCESS_FINE_LOCATION
adb shell pm grant com.example.wellstride android.permission.ACTIVITY_RECOGNITION
adb shell pm grant com.example.wellstride android.permission.POST_NOTIFICATIONS

# Start foreground service trực tiếp bằng adb (không cần bấm nút)
adb shell am start-foreground-service -n com.example.wellstride/.service.TrackingService \
  -a com.example.wellstride.START \
  --es extraGoalType DISTANCE --ef extraGoalValue 1.0

# Service phải ở foreground, đúng loại location
adb shell dumpsys activity services com.example.wellstride | grep -iE "isForeground|foregroundServiceType"

# Không crash
adb logcat -d | grep -i "FATAL EXCEPTION"
```

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Bấm Start | Notification "Đang chạy" hiện ra |
| 2 | Bấm `PAUSED` rồi đi bộ 20 bước | Đồng hồ đứng yên, số bước không tăng |
| 3 | Bấm `RESUME` | Đồng hồ chạy tiếp từ chỗ dừng |
| 4 | Bấm `DISCARD` | Về `IDLE`, **không** có bản ghi mới trong DB |
| 5 | Bấm `FINISH` | Có bản ghi mới trong DB |
| 6 | Từ notification bấm `Pause` | Service chuyển `PAUSED` |

## Bằng chứng cần ghi vào `evident.md`

Output bước 4, và bảng 6 dòng ở trên với cột kết quả (Đạt/Không) + tên máy + API level.

## Fail nếu

- `MissingForegroundServiceTypeException`
- Service chết khi khoá màn hình
- `PAUSED` vẫn cộng bước hoặc cộng quãng đường
- `DISCARD` vẫn ghi DB
