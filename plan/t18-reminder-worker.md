# T18 — `service/ReminderWorker.kt` (4 điều kiện)

> **PLAN.md:** 3.4 · **Ngày 3 / Chiều** · **Phụ thuộc:** T03, T05, T06 · **Kiểm chứng:** [`test/unit/T18ReminderPolicyTest.kt`](../test/unit/T18ReminderPolicyTest.kt)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Nhắc nhở tối đa 1 lần / 3 ngày, không nhắc người mới cài, không nhắc ban đêm — và **toàn bộ điều kiện là hàm thuần** trong `RunCalculator.isReminderDue(...)` (đã có ở T06).

## Đọc trước

- [`Spec.md`](../Spec.md) §5.4
- [`plan/t06-run-calculator.md`](t06-run-calculator.md) — `isReminderDue`, `isQuietHour`
- [`plan/t05-persistence.md`](t05-persistence.md) — `UserPrefs.lastNotifiedMillis`

## Hợp đồng API

```kotlin
package com.example.wellstride.service

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result

    companion object {
        const val UNIQUE_NAME = "wellstride_reminder"
        const val CHANNEL_ID = "wellstride_reminder"
        const val KEY_DEMO_BYPASS_QUIET = "demoBypassQuietHours"
        const val KEY_FAKE_LAST_RUN_MILLIS = "fakeLastRunMillis"
        fun buildPeriodicRequest(): PeriodicWorkRequest
        fun buildOneTimeDemoRequest(fakeLastRunMillis: Long? = null): OneTimeWorkRequest   // dùng cho T19
    }
}
```

## Việc phải làm

- [ ] `doWork()`:
  - [ ] Lấy `container = (applicationContext as WellStrideApp).container` (`runRepository`, `userPrefs`)
  - [ ] Đọc `isDemoBypassQuietHours = inputData.getBoolean(KEY_DEMO_BYPASS_QUIET, false)`
  - [ ] Đọc `fakeLastRun = inputData.getLong(KEY_FAKE_LAST_RUN_MILLIS, -1L).takeIf { it > 0L }`
  - [ ] `lastRunMillis = fakeLastRun ?: container.runRepository.getLatest()?.dateMillis` *(dùng `fakeLastRun` khi Demo để thông báo vẫn nổ kể cả khi vừa chạy Demo 35s trong ngày!)*
  - [ ] Đọc `lastNotifiedMillis = container.userPrefs.lastNotifiedMillis`
  - [ ] `hourOfDay` lấy từ `Calendar.getInstance().get(Calendar.HOUR_OF_DAY)`
  - [ ] Gọi `RunCalculator.isReminderDue(now, lastRunMillis, lastNotifiedMillis, hourOfDay, isDemoBypassQuietHours)`
  - [ ] Nếu `false` → `Result.success()`
  - [ ] Nếu `true`: trên API 33+ kiểm tra `ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED` (nếu bị từ chối → bỏ qua và trả `Result.success()`, **không** cập nhật `lastNotifiedMillis`); nếu được cấp → hiện notification channel `wellstride_reminder`, rồi lưu ngay `container.userPrefs.lastNotifiedMillis = now`
- [ ] `buildPeriodicRequest()`: `PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)` + `setInitialDelay` căn tới 17:30 gần nhất
- [ ] `buildOneTimeDemoRequest(fakeLastRunMillis: Long? = null)`: `OneTimeWorkRequestBuilder<ReminderWorker>` + `setInputData(workDataOf(KEY_DEMO_BYPASS_QUIET to true, KEY_FAKE_LAST_RUN_MILLIS to (fakeLastRunMillis ?: (System.currentTimeMillis() - 4L * 86_400_000L))))`
- [ ] **Nối vào `WellStrideApp.onCreate()`** (từ T03): gọi `WorkManager.getInstance(this).enqueueUniquePeriodicWork(ReminderWorker.UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, ReminderWorker.buildPeriodicRequest())`

## Edge case bắt buộc

- `lastRunMillis == null` → **không** nhắc (người mới cài). Điều kiện này nằm trong `isReminderDue`, không viết lại ở Worker.
- Cập nhật `lastNotifiedMillis` **sau** khi notification gửi thành công (và đã qua kiểm tra quyền `POST_NOTIFICATIONS`), không cập nhật trước.
- Bấm nút Demo "Giả lập 3 ngày" lần thứ 2 ngay sau lần 1 sẽ **không** bắn lại thông báo vì `lastNotifiedMillis` vừa được cập nhật (chứng minh chống spam!).
- Không dùng `setExactAndAllowWhileIdle` (không có quyền `SCHEDULE_EXACT_ALARM`).
- Sai số do Doze là chấp nhận được — ghi rõ trong KDoc, không cố "sửa" bằng alarm.
- Worker không được ném exception: bọc toàn bộ trong `runCatching`, trả `Result.success()` khi lỗi đọc DB.

## Definition of Done

- [ ] `./gradlew testDebugUnitTest --tests "*T18ReminderPolicyTest*"` → PASS toàn bộ
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] `adb shell dumpsys jobscheduler | grep wellstride` thấy job đã đăng ký (chỉ chứng minh **có job**, không in ra unique work name)
- [ ] Unique work name đúng: `adb shell "run-as com.example.wellstride sqlite3 no_backup/androidx.work.workdb \'SELECT name FROM WorkName;\'"` → `wellstride_reminder` (WorkManager lưu DB ở `no_backup/`, **không** phải `databases/`)
- [ ] Lịch đúng: `SELECT state, interval_duration, initial_delay FROM WorkSpec;` → `interval_duration = 86400000` (24 h)

## Ghi chú cho Planner

Test phủ `isReminderDue` (6 tổ hợp), **không** phủ `doWork()` — hàm đó chỉ là 20 dòng glue.
