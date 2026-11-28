# T03 — `WellStrideApp` + `AppContainer`

> **PLAN.md:** 1.3 · **Ngày 1** · **Phụ thuộc:** T02, T05, T07, T16 · **Kiểm chứng:** [`test/verify/T03-app-init.md`](../test/verify/T03-app-init.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Khởi tạo osmdroid User-Agent + 2 `NotificationChannel` khi app bật, và dựng `AppContainer` nối **4 thành phần thật** (không cần stub vì T05, T07, T16 đã xong ở đợt trước).

## Đọc trước

- [`PLAN.md`](../PLAN.md) §1.2 (bảng 4 điểm mở rộng OCP)
- [`plan/t05-persistence.md`](t05-persistence.md), [`plan/t07-location-source.md`](t07-location-source.md), [`plan/t16-ai-coach-provider.md`](t16-ai-coach-provider.md)

## Hợp đồng API

```kotlin
package com.example.wellstride

class WellStrideApp : Application() {
    lateinit var container: AppContainer
        private set
    override fun onCreate()
}

class AppContainer(context: Context) {
    val trackingStateHolder: com.example.wellstride.service.TrackingStateHolder
    val runRepository: com.example.wellstride.data.RunRepository
    val userPrefs: com.example.wellstride.data.UserPrefs
    val aiCoachProvider: com.example.wellstride.data.AiCoachProvider
}
```

> **Quyết định của Planner:** `TrackingStateHolder` là **class** (không phải `object`) để test khởi tạo được instance sạch. Tính "singleton" đạt được bằng việc `AppContainer` chỉ tạo **một** instance. Không đổi về `object`.

## Việc phải làm

- [ ] `WellStrideApp.onCreate()`:
  - [ ] `Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))`
  - [ ] `Configuration.getInstance().userAgentValue = packageName`
  - [ ] Tạo channel `wellstride_tracking` — `IMPORTANCE_LOW`, tên `"Đang chạy"` (bọc `if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)`)
  - [ ] Tạo channel `wellstride_reminder` — `IMPORTANCE_DEFAULT`, tên `"Nhắc nhở tập luyện"`
  - [ ] `container = AppContainer(applicationContext)`
  - *(Lưu ý: đăng ký `PeriodicWorkRequest` cho `ReminderWorker` với `ExistingPeriodicWorkPolicy.KEEP` sẽ được nối vào `WellStrideApp.onCreate()` ngay ở **T18** — không tạo stub `ReminderWorker` ở đây.)*
- [ ] `AppContainer(context: Context)` (lưu `appContext = context.applicationContext`):
  - [ ] `trackingStateHolder = TrackingStateHolder()`
  - [ ] `runRepository = LocalRunRepository(AppDatabase.getInstance(appContext).runDao())`
  - [ ] `userPrefs = SharedPrefsUserPrefs(appContext)`
  - [ ] `aiCoachProvider = SafeAiCoachProvider(GeminiCoachProvider(RetrofitGeminiApiService()), OfflineRuleCoachProvider())`

## Edge case bắt buộc

- `userAgentValue` phải set **trước** lần đầu `MapView` được inflate, nếu không osmdroid trả về lưới xám.
- `NotificationChannel` chỉ gọi khi `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O` (vì `minSdk = 24`).
- `AppContainer` không được giữ `Activity` context — chỉ `context.applicationContext`.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → `BUILD SUCCESSFUL`
- [ ] App cài lên máy mở không crash (`WellStrideApp` đã hoạt động với manifest từ T02)
- [ ] `adb shell dumpsys notification --noredact | grep wellstride` thấy 2 channel (`wellstride_tracking`, `wellstride_reminder`)
- [ ] `AppContainer` nối đủ 4 hiện thực thật (không còn stub)

## Ghi chú cho Planner

Nhờ xếp T05, T07, T16 chạy trước T03 trong đợt B–C, `AppContainer` nối thẳng vào các class thật, không còn rủi ro stub dư thừa hay lệch chữ ký. Việc enqueue `ReminderWorker` nằm ở T18 ngay phiên tiếp theo.
