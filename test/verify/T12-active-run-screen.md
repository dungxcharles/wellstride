# Verify T12 — `ActiveRunScreen` (osmdroid + lưới thông số)

> Task: [`plan/t12-active-run-screen.md`](../../plan/t12-active-run-screen.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- T07, T09, T10 xong
- Máy có mạng (để tải tile OpenStreetMap)

## Các bước

```bash
./gradlew :app:installDebug
adb shell pm grant com.example.wellstride android.permission.ACCESS_FINE_LOCATION

# Emulator: bơm vị trí để thấy bản đồ
adb emu geo fix 105.8542 21.0285

adb shell am start -n com.example.wellstride/.MainActivity
```

## Ma trận kiểm tay

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Vào `ActiveRunScreen` | Bản đồ hiện **tile thật**, không phải lưới xám |
| 2 | Bơm 5 vị trí liên tiếp bằng `adb emu geo fix` | Có `Polyline` nối các điểm |
| 3 | Đứng yên 10 giây | `Current Pace` và `Average Pace` hiện `--:--` |
| 4 | Di chuyển | Pace hiện dạng `m:ss`, không có `Infinity`/`NaN` |
| 5 | Mục tiêu `DISTANCE` | Có `LinearProgressIndicator` tăng dần |
| 6 | Mục tiêu `PACE` | Không có thanh %, có nhãn xanh "Đạt nhịp" hoặc cam "Chậm hơn N giây/km" |
| 7 | Bấm `Pause` | Nút đổi thành `Resume`, đồng hồ đứng |
| 8 | Bấm `Finish` | Có dialog/hành vi đúng, không thoát app |
| 9 | Bấm `Discard` | Có `AlertDialog` xác nhận |
| 10 | Bấm Back hệ thống | Hiện dialog xác nhận, **không** thoát app |
| 11 | Rời màn hình rồi vào lại 10 lần | Không crash, bộ nhớ không tăng bất thường |

## Kiểm tra `onDetach` (quan trọng nhất)

```bash
# Mở/đóng ActiveRunScreen 10 lần rồi đo bộ nhớ
adb shell dumpsys meminfo com.example.wellstride | grep -i "TOTAL PSS"
```

So sánh trước và sau 10 lần. Tăng quá ~30 MB → thiếu `mapView.onDetach()`.

## Bằng chứng cần ghi vào `evident.md`

Bảng 11 dòng + 2 số đo `TOTAL PSS` trước/sau.

## Fail nếu

- Bản đồ là lưới xám (thiếu `userAgentValue` — lỗi thuộc T03)
- Có `Infinity`/`NaN` hiện trên UI
- Back thoát app đột ngột
- Bộ nhớ tăng tuyến tính theo số lần mở/đóng (leak `MapView`)
