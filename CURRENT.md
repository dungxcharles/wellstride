# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-28 · **Phiên:** 11 (Agent Thực thi) · **Task đang mở:** **T14**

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
10. **`RealGpsSource` phải truyền `Looper` thật** (không `null`) cho `requestLocationUpdates(...)` — play-services-location `21.4.0` ném `NullPointerException: invalid null looper`. **Đã sửa ở `[HOTFIX-01]`** (`Looper.getMainLooper()`); GPS đã chạy thật, quãng đường `0.00 → 0.26 km`. Khi verify bằng `adb emu geo fix`, bước nhảy phải **≤ ~24 m / 3 s** (ngưỡng `MAX_SPEED_MPS = 8.0`), nếu không `isPointAcceptable` loại sạch điểm.
11. **Notification ID tách riêng:** `TrackingService.NOTIF_ID = 1001`, `ReminderWorker.NOTIFICATION_ID = 1002` (đã sửa ở `[HOTFIX-01]`) — đừng dùng lại cùng một ID.

---

## 1. Tiến độ

```text
Ngày 1  [████████████████████]  8/8   task
Ngày 2  [░░░░░░░░░░░░░░░░░░░░]  0/6   task
Ngày 3  [████████░░░░░░░░░░░░]  3/8   task
Tổng    [██████████░░░░░░░░░░]  11/22 task   ·   124/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 | 🟨 đang làm (1/2) |
| F | T09 → T10 → T11 → T12 → T13 → T17 | ⬜ |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 9 (Agent Thực thi) — đã làm gì

**T03 — `WellStrideApp` + `AppContainer` → DONE (Planner chấm 10/10). Lần đầu app cài và mở không crash.** Bằng chứng: [`evident.md`](evident.md) mục `[T03]` + `[T03-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `class WellStrideApp : Application()`, `lateinit var container` + `private set`; `onCreate()`: osmdroid `load()` **rồi mới** `userAgentValue`, 2 `NotificationChannel` (bọc `SDK_INT >= O`), cuối cùng tạo container | `app/src/main/java/com/example/wellstride/WellStrideApp.kt` (mới) |
| Manual DI giữ `applicationContext`, nối 4 hiện thực thật: `TrackingStateHolder()`, `LocalRunRepository(AppDatabase.getInstance(...).runDao())`, `SharedPrefsUserPrefs(...)`, `SafeAiCoachProvider(GeminiCoachProvider(RetrofitGeminiApiService()), OfflineRuleCoachProvider())` | `app/src/main/java/com/example/wellstride/AppContainer.kt` (mới) |

---

## 3. Phiên 10 (Agent Thực thi) — đã làm gì

**T18 — `service/ReminderWorker.kt` (4 điều kiện) → DONE. Hết Đợt D (3/3).** Bằng chứng: [`evident.md`](evident.md) mục `[T18]` + `[T18-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `CoroutineWorker`, `doWork()` bọc `runCatching` (không bao giờ ném), kiểm `POST_NOTIFICATIONS` trước khi notify, ghi `lastNotifiedMillis` **sau** khi notify, `buildPeriodicRequest()` (24 h, `setInitialDelay` tới 17:30 bằng `Calendar`), `buildOneTimeDemoRequest()` | `app/src/main/java/com/example/wellstride/service/ReminderWorker.kt` (mới) |
| Nối `enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, buildPeriodicRequest())` sau `container = AppContainer(...)` | `app/src/main/java/com/example/wellstride/WellStrideApp.kt` (sửa — plan cho phép ở T18) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T18ReminderPolicyTest.kt` (mới) |

**Bước 0 đáng ghi lại:** copy test rồi chạy **trước khi viết code** → 15/15 PASS ngay, vì `RunCalculator.isReminderDue()`/`isQuietHour()` đã có từ T06. **Không phải sửa `RunCalculator.kt`.**

---

## 4. Phiên 11 (Agent Thực thi) — đã làm gì

**T08 — `service/TrackingService.kt` (Foreground Service) → DONE, kèm 1 BLOCKER thuộc T07.** Bằng chứng: [`evident.md`](evident.md) mục `[T08]`.

| Việc | File |
| :--- | :--- |
| `Service` + `serviceScope(SupervisorJob + Dispatchers.Default)`; `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)` **dòng đầu** `onStartCommand`; 6 action; tự `collect` `holder.state` để `stopSelf()`; phân nhánh `TrackPoint` bằng `isGpsPoint`; `gpsDeltaMetersOrZero(isRecoveringFromFallback = true)`; đồng hồ `SystemClock.elapsedRealtime()`; `PACE_WINDOW_MILLIS`; `FINISHED` **không** ghi DB | `app/src/main/java/com/example/wellstride/service/TrackingService.kt` (mới — **file duy nhất**) |

Đã kiểm trên `iCTSV_API34`: `isForeground=true foregroundId=1001 types=00000008` (0x8 = location) · đồng hồ `00:01 → 00:07` khi chạy, **đứng yên** `00:07 → 00:07` khi PAUSE, `00:08` khi RESUME · DISCARD → `ServiceRecord: 0`, DB `.tables` rỗng (chưa ghi gì) · `FATAL EXCEPTION` = 0 · toàn suite **124/124** · `git status` chỉ 1 file mới.

Tự sửa 2 bug khi verify: notification không tick (ticker bỏ guard `isTrackingActive`) và DISCARD không dừng service khi flow GPS đã đóng (thêm cờ `sessionActive`).

**BLOCKER:** `LocationSource.kt` (T07) gọi `requestLocationUpdates(request, callback, null)` → play-services-location `21.4.0` ném `NullPointerException: invalid null looper`, bị `runCatching` nuốt → không có GPS/step → quãng đường luôn `0.00 km`. T08 **không được phép** sửa file này nên đã dừng. Fix: truyền `Looper.getMainLooper()`.

---

## 5. Phiên 12 — phải làm gì

### Task mở: **T14 — Smart Pacing Coach (TTS tiếng Việt)** — task cuối Đợt E

Đọc theo thứ tự: [`plan/t14-tts-coach.md`](plan/t14-tts-coach.md) → [`test/unit/T14CoachPolicyTest.kt`](test/unit/T14CoachPolicyTest.kt) → [`Spec.md`](Spec.md) §2.2, §5.2.

Phạm vi: tạo `app/src/main/java/com/example/wellstride/service/VoiceCoach.kt` và nối vào `TrackingService.kt` (plan cho phép sửa file của T08). **Không** sửa `RunCalculator.kt`, `TrackingStateHolder.kt`, `LocationSource.kt`, file Gradle, hay nội dung test.

Lưu ý: toàn bộ **quyết định** phát hay không đã có sẵn trong `RunCalculator` từ T06 — `isSlowPace`, `isCooldownElapsed(now, lastAnnounce, cooldownMillis)` (đã có default `cooldownMillis`), `crossedMilestone`. Task này chỉ thêm phần I/O `TextToSpeech`. Dùng `Locale.forLanguageTag("vi-VN")` (không dùng constructor `Locale("vi","VN")` đã deprecated); thiếu gói giọng VI → `isLanguageAvailable = false` và chuyển sang `onBanner(text)`.

### Đã đóng nợ từ T08

**BLOCKER T07 đã sửa xong ở `[HOTFIX-01]`** — `LocationSource.kt` giờ truyền `Looper.getMainLooper()`, GPS chạy thật, quãng đường `0.00 → 0.26 km`, không còn `invalid null looper`. Kèm đó `ReminderWorker.NOTIFICATION_ID` đổi `1001 → 1002` để không ghi đè notification của `TrackingService`. Bằng chứng: `evident.md` mục `[HOTFIX-01]`.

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

**Đã chấm xong:** T01, T02, T03, T04, T05, T06, T15, T16, T18 (10/10), **T07 = 8/10 sau đính chính**, T08 (10/10). Bằng chứng ở [`evident.md`](evident.md) mục `[T01-REVIEW]` … `[T08-REVIEW]` + `[T07-CORRECTION]`. **11/22 task DONE — Đợt E 1/2.**

**✅ 2 HOTFIX đã xong và Planner đã kiểm lại** (xem `evident.md` mục `[HOTFIX-01-REVIEW]`):
1. `LocationSource.kt` — `Looper.getMainLooper()` thay `null`. **GPS đã chạy end-to-end**: 7 lần `adb emu geo fix` → notification `0.06 km`. Log `invalid null looper` đã hết.
2. `ReminderWorker.NOTIFICATION_ID` → `1002` (TrackingService giữ `1001`).
   *Bẫy khi kiểm tay:* phải gửi `DISCARD` trước khi `START` lại, nếu không service cũ còn ở `PAUSED` và quãng đường đứng ở `0.00 km`.

**Mục `[T05-REVIEW]` vẫn mở:** `databases/wellstride.db` = 0 byte, Room chưa tạo schema vì chưa có query — kiểm ở T09.

**T14 — cần kiểm (phiên 12):**

- [ ] `VoiceCoach(context, onBanner)` đúng hợp đồng: `speak(text)`, `shutdown()`, `val isLanguageAvailable: Boolean`
- [ ] `Locale.forLanguageTag("vi-VN")` (không dùng constructor deprecated); thiếu gói giọng VI → `isLanguageAvailable = false` và **mọi** `speak` chuyển sang `onBanner(text)`
- [ ] `speak` dùng `TextToSpeech.QUEUE_FLUSH`; `shutdown()` gọi trong `TrackingService.onDestroy()`
- [ ] `targetPace`: `PaceGoal → targetValue` · `DistanceGoal → 6.5f` (Demo `6.0f`) · `TimeGoal → null` (**không** bịa pace, **không** nhắc chậm)
- [ ] Mọi lần phát đều qua `isCooldownElapsed` (cooldown 180 s; Demo `8L` / `10_000L` qua tham số, **không** sửa hằng số gốc); `currentPace == null` → không nhắc chậm
- [ ] 4 câu nói đúng nguyên văn bảng trong plan
- [ ] `./gradlew testDebugUnitTest --tests "*T14CoachPolicyTest*"` PASS; toàn suite **124 + N** xanh; `assembleDebug` BUILD SUCCESSFUL không warning
