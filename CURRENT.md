# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-28 · **Phiên:** 10 (Agent Thực thi) · **Task đang mở:** **T08**

**Ràng buộc thiết kế đã chốt** (Planner, worker **không** được đổi lại):

1. `TrackingStateHolder` là **class**, không phải `object` — `publish(update)` luôn giữ nguyên `runState` hiện tại và `goal = update.goal ?: current.goal`.
2. `UserPrefs` là **interface** — để `RunViewModel` test được trên JVM không cần Robolectric.
3. `RunViewModel` **không** giữ `Context`; `MainActivity` gửi `ContextCompat.startForegroundService` cho `ACTION_START`/`ACTION_START_DEMO`, còn `TrackingService` tự quan sát `holder.state` để đồng bộ `PAUSED`/`FINISHED`/`IDLE` và tự dừng.
4. `ui`/`history`/`weekSummary` dùng `SharingStarted.Eagerly` — để test đọc được `.value`.
5. Toàn bộ logic quyết định (pace, MET, step-gate 4s, GPS fallback chống double-counting, reminder, coach, milestone) nằm trong `RunCalculator` dạng hàm thuần.
6. `CoachFeedbackParser.parse` trả `null` thay vì ném (validate tường minh đủ 7 trường, không tin null-safety của Gson); `RetrofitGeminiApiService` tự bọc envelope Gemini bằng `RequestBody`/`ResponseBody`.
7. `DemoSimulationSource.script()` là hàm thuần — test không phải chờ 35 giây; Demo dùng `DEMO_GOAL = DistanceGoal(0.1f)`, `fakeLastRunMillis` cho nút giả lập 3 ngày.
8. KSP bắt buộc dùng bản **KSP2 `2.3.6+`** tương thích AGP `9.5.2` built-in Kotlin; `.gitignore` chặn cả `secrets.properties` và `.idea/`.
9. **Hợp đồng Intent của `TrackingService`** (chốt ở T08, T09/T11 phải dùng đúng): `ACTION_START` mang `EXTRA_GOAL_TYPE = "extraGoalType"` (`GoalType.name`) + `EXTRA_GOAL_VALUE = "extraGoalValue"` (`Float`); service tự map sang `RunGoal` bằng hàm private, **không** thêm factory vào `domain/RunGoal.kt`. `ACTION_START_DEMO` không cần extra (goal cố định `DistanceGoal(0.1f)`).

---

## 1. Tiến độ

```text
Ngày 1  [███████░░░░░░░░░░░░░]  7/8   task
Ngày 2  [░░░░░░░░░░░░░░░░░░░░]  0/6   task
Ngày 3  [███░░░░░░░░░░░░░░░░░]  3/8   task
Tổng    [██████████░░░░░░░░░░]  10/22 task   ·   124/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 → T14 | 🟨 đang làm (0/2) |
| F | T09 → T10 → T11 → T12 → T13 → T17 | ⬜ |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 8 (Agent Thực thi) — đã làm gì

**T02 — AndroidManifest: quyền, Application, Service → DONE (Planner chấm 10/10).** Bằng chứng: [`evident.md`](evident.md) mục `[T02]` + `[T02-REVIEW]`. Task **không có unit test JVM** — kiểm bằng manifest merger.

| Việc | File |
| :--- | :--- |
| Thêm 8 `<uses-permission>` (trước `<application>`), `android:name=".WellStrideApp"`, `<service android:name=".service.TrackingService" android:foregroundServiceType="location" android:exported="false" />` | `app/src/main/AndroidManifest.xml` (sửa — **file duy nhất**) |

Merged manifest có **11** quyền (8 của mình + `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` của WorkManager + `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` của AndroidX) — bình thường, **không** đếm tổng trên merged; đếm 8 trên file nguồn.

---

## 3. Phiên 9 (Agent Thực thi) — đã làm gì

**T03 — `WellStrideApp` + `AppContainer` → DONE (Planner chấm 10/10). Lần đầu app cài và mở không crash.** Bằng chứng: [`evident.md`](evident.md) mục `[T03]` + `[T03-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `class WellStrideApp : Application()`, `lateinit var container` + `private set`; `onCreate()`: osmdroid `load()` **rồi mới** `userAgentValue`, 2 `NotificationChannel` (bọc `SDK_INT >= O`), cuối cùng tạo container | `app/src/main/java/com/example/wellstride/WellStrideApp.kt` (mới) |
| Manual DI giữ `applicationContext`, nối 4 hiện thực thật: `TrackingStateHolder()`, `LocalRunRepository(AppDatabase.getInstance(...).runDao())`, `SharedPrefsUserPrefs(...)`, `SafeAiCoachProvider(GeminiCoachProvider(RetrofitGeminiApiService()), OfflineRuleCoachProvider())` | `app/src/main/java/com/example/wellstride/AppContainer.kt` (mới) |

---

## 4. Phiên 10 (Agent Thực thi) — đã làm gì

**T18 — `service/ReminderWorker.kt` (4 điều kiện) → DONE. Hết Đợt D (3/3).** Bằng chứng: [`evident.md`](evident.md) mục `[T18]`.

| Việc | File |
| :--- | :--- |
| `CoroutineWorker`, `doWork()` bọc `runCatching` (không bao giờ ném), kiểm `POST_NOTIFICATIONS` trước khi notify, ghi `lastNotifiedMillis` **sau** khi notify, `buildPeriodicRequest()` (24 h, `setInitialDelay` tới 17:30 bằng `Calendar`), `buildOneTimeDemoRequest()` | `app/src/main/java/com/example/wellstride/service/ReminderWorker.kt` (mới) |
| Nối `enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, buildPeriodicRequest())` sau `container = AppContainer(...)` | `app/src/main/java/com/example/wellstride/WellStrideApp.kt` (sửa — plan cho phép ở T18) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T18ReminderPolicyTest.kt` (mới) |

**Bước 0 đáng ghi lại:** copy test rồi chạy **trước khi viết code** → 15/15 PASS ngay, vì `RunCalculator.isReminderDue()`/`isQuietHour()` đã có từ T06. **Không phải sửa `RunCalculator.kt`.**

Đã kiểm: **15/15 T18 PASS**, toàn suite **124/124**, `:app:assembleDebug` + `:app:compileDebugKotlin --rerun-tasks` BUILD SUCCESSFUL không warning, `installDebug` + `am start` không có `FATAL EXCEPTION` (pid 8264), job đã đăng ký (`dumpsys jobscheduler` thấy `SystemJobService` của WorkManager; `WorkName` trong `no_backup/androidx.work.workdb` = `wellstride_reminder`, `interval_duration = 86_400_000`, `initial_delay = 3_914_942` ms ≈ 65 phút → đúng 17:30 khi máy ảo 16:25).

---

## 5. Phiên 11 — phải làm gì

### Task mở: **T08 — `TrackingService` (Foreground Service, 4 trạng thái)**

Đọc theo thứ tự: [`plan/t08-tracking-service.md`](plan/t08-tracking-service.md) → [`test/verify/T08-tracking-service.md`](test/verify/T08-tracking-service.md) (task **kiểm tay**).

Lưu ý phạm vi: T08 tạo `app/src/main/java/com/example/wellstride/service/TrackingService.kt`. **Không** sửa file Gradle, **không** thêm dependency, **không** sửa nội dung test, **không** đụng `RunCalculator.kt`/`TrackingStateHolder.kt`/`LocationSource.kt` hay file của T04/T05/T06/T07/T15/T16.

Ràng buộc #3 ở đầu file: service **tự quan sát** `holder.state` để đồng bộ `PAUSED`/`FINISHED`/`IDLE` và tự dừng — `RunViewModel` không giữ `Context`. Nhớ phân nhánh `TrackPoint` bằng `isGpsPoint` (**không** lọc bằng `accuracyMeters`, vì step event dùng `Float.MAX_VALUE` làm sentinel) và dùng `RunCalculator.gpsDeltaMetersOrZero(...)` để chống double-counting.

### Sau T08

`T14` (TTS Coach) — hết Đợt E.

---

## 6. Cách cập nhật file này (worker làm cuối mỗi phiên)

1. Sửa dòng **Task đang mở** ở đầu file.
2. Cập nhật thanh tiến độ §1 (`█` cho mỗi task xong) và trạng thái đợt.
3. Thay mục **"Phiên N — đã làm gì"**: giữ **tối đa 3 phiên gần nhất**, phiên cũ hơn thì xoá khỏi đây (đã có trong `evident.md`).
4. Cập nhật mục **"Phiên N+1 — phải làm gì"** thành task kế tiếp.
5. **§7 chỉ giữ checklist của task đang mở.** Task đã xong thì **xoá** checklist khỏi §7 — nội dung kiểm chứng đã nằm trong mục DoD của `plan/tXX` và trong `evident.md`. Chỉ giữ **một** dòng "chờ Planner chấm" cho task vừa làm, và **thay** dòng đó mỗi phiên chứ không cộng dồn.
*(Worker **không** sửa `plan/README.md` — Planner cập nhật bảng trạng thái sau khi chấm.)*

**Giới hạn độ dài:** nếu `CURRENT.md` vượt **150 dòng**, bạn đang ghi sai chỗ — chuyển chi tiết sang `evident.md`.

---

## 7. Việc Planner cần kiểm ở phiên tới

**Đã chấm xong:** T01, T02, T03, T04, T05, T06, T07, T15, T16, T18 — đều 10/10. Bằng chứng ở [`evident.md`](evident.md) mục `[T01-REVIEW]` … `[T18-REVIEW]`. Không còn task nào chờ chấm. **10/22 task DONE — hết Đợt D.**

**T08 — cần kiểm (phiên 11):**

- [ ] `TrackingService` là `LifecycleService`/`Service` chạy foreground với `foregroundServiceType="location"` (manifest đã khai từ T02), tự quan sát `holder.state` để đồng bộ `PAUSED`/`FINISHED`/`IDLE` và tự dừng (ràng buộc #3)
- [ ] Phân nhánh `TrackPoint` bằng `isGpsPoint`, **không** lọc bằng `accuracyMeters` (step event dùng `Float.MAX_VALUE`)
- [ ] `./gradlew :app:assembleDebug` BUILD SUCCESSFUL; `adb shell dumpsys activity services com.example.wellstride` thấy `isForeground=true`, `foregroundServiceType=location`
- [ ] Cài + Start/Stop thật trên máy ảo: không `FATAL EXCEPTION`, đồng hồ và quãng đường vẫn cập nhật
- [ ] `T04`/`T06`/`T07`/`T15`/`T16`/`T18` (124 test) vẫn xanh
