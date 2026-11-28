# T19 — `DemoSimulationSource` + Menu Demo ẩn

> **PLAN.md:** 3.5 · **Ngày 3 / Chiều** · **Phụ thuộc:** T07, T08, T09, T11, T14, T18 · **Kiểm chứng:** [`test/unit/T19DemoSimulationSourceTest.kt`](../test/unit/T19DemoSimulationSourceTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Hai nút demo phục vụ vấn đáp: chạy mô phỏng 35 giây có TTS + Gemini thật, và giả lập 3 ngày chưa chạy để thấy thông báo (chạy ổn định kể cả ngay sau buổi Demo 35 giây).

## Đọc trước

- [`Spec.md`](../Spec.md) §8.3
- [`plan/t07-location-source.md`](t07-location-source.md) — `LocationSource`, `TrackPoint`
- [`plan/t14-tts-coach.md`](t14-tts-coach.md) — tham số coach riêng cho Demo Mode
- [`plan/t18-reminder-worker.md`](t18-reminder-worker.md) — `buildOneTimeDemoRequest()`

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.service

class DemoSimulationSource(
    private val intervalMillis: Long = 1000L
) : LocationSource {
    override fun track(): Flow<TrackPoint>

    companion object {
        const val TOTAL_POINTS = 35
        const val SLOW_SEGMENT_END = 10          // 10 khoảng bước đầu (0->1 .. 9->10) chạy chậm
        const val DEMO_SLOW_DURATION_SECONDS = 8L
        const val DEMO_COOLDOWN_MILLIS = 10_000L
        const val DEMO_TARGET_PACE_MIN_PER_KM = 6.0f
        val DEMO_GOAL = com.example.wellstride.domain.DistanceGoal(0.1f)  // 100 m -> vượt 50%, 80%, 100%
        fun script(startMillis: Long = 0L): List<TrackPoint>
    }
}
```

## Kịch bản `script()` (chính xác, phải khớp test)

| Đoạn | Khoảng chuyển điểm (`i-1 → i`) | Tốc độ | Mục đích |
| :--- | :--- | :--- | :--- |
| Giây 0–10 | `i in 1..10` (10 bước: `0→1` đến `9→10`) | chậm, `~8 km/h` (`≈ 2.22 m/s`, pace `≈ 7.5 phút/km`) | kích hoạt TTS nhắc tăng tốc với ngưỡng demo 8 giây (`7.5 > 6.0 * 1.15 = 6.9`) |
| Giây 11–34 | `i in 11..34` (24 bước: `10→11` đến `33→34`) | nhanh, `~13 km/h` (`≈ 3.61 m/s`, pace `≈ 4.6 phút/km`) | chạm mốc 50% (50 m) → 80% (80 m) → 100% về đích |

- **Lưu ý chỉ số cho khớp `T19DemoSimulationSourceTest`:** test tính trung bình đoạn chậm trên `stepMeters(0..9)` (tức từ `script[0]→script[1]` tới `script[9]→script[10]`) và đoạn nhanh trên `stepMeters(10..33)`. Do đó bước `9→10` (`i = 10`) phải dùng tốc độ chậm (`2.22 m/s`), và từ `10→11` (`i = 11`) trở đi dùng tốc độ nhanh (`3.61 m/s`).
- Mỗi điểm: `stepDelta = 1`, `accuracyMeters = 5f`, `isGpsPoint = true`
- Toạ độ: đi theo một **đường gần thẳng** (hơi cong nhẹ) về hướng đông bắc, xuất phát `(21.0285, 105.8542)`. Tổng quãng đường `≈ 2.22×10 + 3.61×24 ≈ 108.8 m` (`>= 100 m`).
- `timestampMillis = startMillis + index * 1000L`

## Việc phải làm

- [ ] `DemoSimulationSource`: `track()` phát `script()` với `delay(intervalMillis)` giữa các điểm
- [ ] `TrackingService` nhánh `ACTION_START_DEMO`:
  - [ ] Nếu `isTrackingActive` đang true → no-op
  - [ ] Nếu `holder.state.value.goal == null` → gọi `holder.start(DemoSimulationSource.DEMO_GOAL)`
  - [ ] Dùng `DemoSimulationSource()` thay `RealGpsSource`, truyền `slowDurationSeconds = DEMO_SLOW_DURATION_SECONDS`, `cooldownMillis = DEMO_COOLDOWN_MILLIS`, và `demoTargetPace = DEMO_TARGET_PACE_MIN_PER_KM` (`6.0f`) cho bộ TTS Coach (nhờ đó giây 8–10 chắc chắn phát nhắc chậm, và giây ~22–32 vẫn phát được câu động viên mốc 50%/80%)
  - [ ] Sau khi phát xong 35 điểm, cập nhật `coachBanner = "Hoàn thành mô phỏng 35 giây! Bấm Kết thúc để xem đánh giá AI."` để người trình bày bấm `Finish` đi qua đúng luồng chuẩn của `RunViewModel`
- [ ] `MainActivity` + `HomeScreen` (`ModalBottomSheet` Demo Mode):
  - [ ] **"Chạy mô phỏng 35 giây"** → `viewModel.startRun(DemoSimulationSource.DEMO_GOAL, isDemo = true)` + `ContextCompat.startForegroundService(Intent(ACTION_START_DEMO))` + chuyển `Screen.ACTIVE`
  - [ ] **"Giả lập 3 ngày chưa chạy"** → `WorkManager.getInstance(context).enqueue(ReminderWorker.buildOneTimeDemoRequest())` (truyền sẵn `fakeLastRunMillis = now - 4 ngày` và `demoBypassQuietHours = true` qua `InputData`, xem T18 — hoạt động ổn định ngay cả sau khi vừa chạy Demo 35 giây!)
- [ ] Sau demo, người dùng xoá phiên bằng nút Xoá ở History (đã có ở T13)

## Edge case bắt buộc

- Demo **không** được ghi cờ gì đặc biệt vào DB ở MVP (dùng nút Xoá thủ công). Nếu bạn thêm cột `isDemo`, phải báo Planner — đó là thay đổi schema ngoài hợp đồng T05.
- `script()` là **hàm thuần**: không `delay`, không đọc thời gian hệ thống → test gọi trực tiếp.
- `ACTION_START_DEMO` khi service đang có `isTrackingActive == true` → no-op.
- Bấm nút "Giả lập 3 ngày" lần thứ 2 liên tiếp → **không** spam thông báo (do `lastNotifiedMillis` đã cập nhật ở lần 1).

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T19DemoSimulationSourceTest*"` → PASS toàn bộ
- [ ] Demo 35 giây chạy trọn: bản đồ vẽ đường → nghe TTS → có đánh giá AI → Home hiện thẻ gợi ý
- [ ] Nút "Giả lập 3 ngày" → thông báo bật lên trong ≤ 30 giây

## Ghi chú cho Planner

`script()` thuần là điểm mấu chốt: nó cho phép test toàn bộ kịch bản demo trên JVM mà không cần chờ 35 giây thật.
