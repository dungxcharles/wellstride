# T10 — `MainActivity`: Edge-to-Edge & Quyền Runtime

> **PLAN.md:** 2.2 · **Ngày 2 / Sáng** · **Phụ thuộc:** T03, T08, T09 · **Kiểm chứng:** [`test/verify/T10-main-activity.md`](../test/verify/T10-main-activity.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Khung điều hướng 3 màn hình, Edge-to-Edge đúng chuẩn `targetSdk 37`, điều phối khởi chạy `TrackingService`, và ma trận xin quyền không chặn oan người dùng.

## Đọc trước

- [`Spec.md`](../Spec.md) §8.1 (ma trận quyền)
- [`plan/t03-app-init.md`](t03-app-init.md) — lấy `AppContainer`
- [`plan/t08-tracking-service.md`](t08-tracking-service.md) — `ACTION_START`, `ACTION_START_DEMO`

## Việc phải làm

- [ ] `enableEdgeToEdge()` trước `setContent`
- [ ] `Scaffold` bọc ngoài, truyền `innerPadding` cho **mọi** màn hình (không màn hình nào tự bỏ qua; riêng `ActiveRunScreen` để bản đồ full-bleed và áp `innerPadding` cho phần lưới thông số)
- [ ] Điều hướng 3 màn hình bằng state đơn giản (`enum class Screen { HOME, ACTIVE, HISTORY }`) — **không** thêm Navigation Compose (không có trong T01):
  - [ ] Dùng `LaunchedEffect` theo dõi `ui.tracking.runState`: nếu app mở lại từ Notification khi đang `RUNNING`/`PAUSED` → chuyển sang `Screen.ACTIVE`; khi `FINISHED` mà `!ui.suggestDiscard` → chuyển sang `Screen.HISTORY` (để thấy ngay kết quả + khung AI Summary); khi `discardRun()` về `IDLE` → quay về `Screen.HOME`
- [ ] Khởi chạy `TrackingService` tập trung tại `MainActivity` (giữ `RunViewModel` và `HomeScreen` sạch `Context`):
  - [ ] Callback `onStart(goal)`: gọi `viewModel.startRun(goal)` rồi `ContextCompat.startForegroundService(this, Intent(this, TrackingService::class.java).setAction(TrackingService.ACTION_START))`, chuyển `Screen.ACTIVE`
  - [ ] Callback `onStartDemo`: khởi chạy Demo (nối đầy đủ với `DemoSimulationSource.DEMO_GOAL` và `ACTION_START_DEMO` ở T19)
  - [ ] Callback `onPause`/`onResume`/`onFinish`/`onDiscard`: gọi thẳng `viewModel.pauseRun()` / `resumeRun()` / `finishRun()` / `discardRun()` (`TrackingService` tự lắng nghe `holder.state` nên tự đồng bộ và tự dừng!)
- [ ] Bộ xin quyền, thứ tự: `ACCESS_FINE_LOCATION` (+ `ACCESS_COARSE_LOCATION`) → `ACTIVITY_RECOGNITION` (API 29+) → `POST_NOTIFICATIONS` (API 33+), cập nhật lại trạng thái quyền trong `ON_RESUME` (khi người dùng quay lại từ App Settings)
- [ ] Ma trận xử lý:

| Trạng thái quyền | Hành vi |
| :--- | :--- |
| Từ chối Location | Truyền `hasLocationPermission = false` xuống `HomeScreen`: chặn nút Start, hiện giải thích + nút mở App Settings (`ACTION_APPLICATION_DETAILS_SETTINGS`) |
| Chỉ có COARSE (Android 12+) | Truyền `isApproximateLocationOnly = true`: cho chạy, hiện banner cảnh báo *"Bạn đang bật vị trí gần đúng, quãng đường có thể sai lệch"* + nút xin nâng lên vị trí chính xác |
| Từ chối `ACTIVITY_RECOGNITION` | Vẫn chạy, hạ cấp lọc GPS thuần (không cộng bước) |
| Từ chối `POST_NOTIFICATIONS` | Vẫn chạy, bỏ qua thông báo nhắc nhở |

- [ ] Lấy `container` qua `(application as WellStrideApp).container` và tạo `RunViewModel` bằng `ViewModelProvider.Factory` (không tạo mới mỗi lần recomposition!)

## Edge case bắt buộc

- `ACTIVITY_RECOGNITION` chỉ xin khi `Build.VERSION.SDK_INT >= 29`.
- `POST_NOTIFICATIONS` chỉ xin khi `Build.VERSION.SDK_INT >= 33`.
- Không xin `ACCESS_BACKGROUND_LOCATION`.
- Dùng `rememberLauncherForActivityResult` (không dùng API `onRequestPermissionsResult` cũ).
- `innerPadding` phải áp cho `LazyColumn` của History, nếu không item cuối bị gesture bar che.
- Xoay màn hình không làm mất `RunViewModel` (phải lấy qua `viewModel(factory = ...)`).

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] Kiểm chứng tay theo [`test/verify/T10-main-activity.md`](../test/verify/T10-main-activity.md)
- [ ] Không màn hình nào bị status bar / gesture bar đè nội dung

## Ghi chú cho Planner

Task này không unit-test được (cần `Activity`). Chấp nhận kiểm chứng tay — ghi rõ trong `evident.md` là đã kiểm tay trên máy nào, API level nào.
