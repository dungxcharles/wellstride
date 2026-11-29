# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-29 · **Phiên:** 12 (Agent Thực thi) · **Task đang mở:** **T09**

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
Ngày 2  [███░░░░░░░░░░░░░░░░░]  1/6   task
Ngày 3  [████████░░░░░░░░░░░░]  3/8   task
Tổng    [███████████░░░░░░░░░]  12/22 task   ·   140/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 → T10 → T11 → T12 → T13 → T17 | 🟨 bắt đầu |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 10 (Agent Thực thi) — đã làm gì

**T18 — `service/ReminderWorker.kt` (4 điều kiện) → DONE. Hết Đợt D (3/3).** Bằng chứng: [`evident.md`](evident.md) mục `[T18]` + `[T18-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `CoroutineWorker`, `doWork()` bọc `runCatching` (không bao giờ ném), kiểm `POST_NOTIFICATIONS` trước khi notify, ghi `lastNotifiedMillis` **sau** khi notify, `buildPeriodicRequest()` (24 h, `setInitialDelay` tới 17:30 bằng `Calendar`), `buildOneTimeDemoRequest()` | `app/src/main/java/com/example/wellstride/service/ReminderWorker.kt` (mới) |
| Nối `enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, buildPeriodicRequest())` sau `container = AppContainer(...)` | `app/src/main/java/com/example/wellstride/WellStrideApp.kt` (sửa — plan cho phép ở T18) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T18ReminderPolicyTest.kt` (mới) |

**Bước 0 đáng ghi lại:** copy test rồi chạy **trước khi viết code** → 15/15 PASS ngay, vì `RunCalculator.isReminderDue()`/`isQuietHour()` đã có từ T06. **Không phải sửa `RunCalculator.kt`.**

---

## 3. Phiên 11 (Agent Thực thi) — đã làm gì

**T08 — `service/TrackingService.kt` (Foreground Service) → DONE, kèm 1 BLOCKER thuộc T07.** Bằng chứng: [`evident.md`](evident.md) mục `[T08]`.

| Việc | File |
| :--- | :--- |
| `Service` + `serviceScope(SupervisorJob + Dispatchers.Default)`; `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)` **dòng đầu** `onStartCommand`; 6 action; tự `collect` `holder.state` để `stopSelf()`; phân nhánh `TrackPoint` bằng `isGpsPoint`; `gpsDeltaMetersOrZero(isRecoveringFromFallback = true)`; đồng hồ `SystemClock.elapsedRealtime()`; `PACE_WINDOW_MILLIS`; `FINISHED` **không** ghi DB | `app/src/main/java/com/example/wellstride/service/TrackingService.kt` (mới — **file duy nhất**) |

Đã kiểm trên `iCTSV_API34`: `isForeground=true foregroundId=1001 types=00000008` (0x8 = location) · đồng hồ `00:01 → 00:07` khi chạy, **đứng yên** `00:07 → 00:07` khi PAUSE, `00:08` khi RESUME · DISCARD → `ServiceRecord: 0`, DB `.tables` rỗng (chưa ghi gì) · `FATAL EXCEPTION` = 0 · toàn suite **124/124** · `git status` chỉ 1 file mới.

Tự sửa 2 bug khi verify: notification không tick (ticker bỏ guard `isTrackingActive`) và DISCARD không dừng service khi flow GPS đã đóng (thêm cờ `sessionActive`).

**BLOCKER:** `LocationSource.kt` (T07) gọi `requestLocationUpdates(request, callback, null)` → play-services-location `21.4.0` ném `NullPointerException: invalid null looper`, bị `runCatching` nuốt → không có GPS/step → quãng đường luôn `0.00 km`. T08 **không được phép** sửa file này nên đã dừng. Fix: truyền `Looper.getMainLooper()`.

---

## 4. Phiên 12 (Agent Thực thi) — đã làm gì

**T14 — `service/VoiceCoach.kt` (TTS tiếng Việt + cooldown) → DONE. Hết Đợt E (2/2).** Bằng chứng: [`evident.md`](evident.md) mục `[T14]`.

| Việc | File |
| :--- | :--- |
| `TextToSpeech` bất đồng bộ (cờ `isInitialized`), `Locale.forLanguageTag("vi-VN")`, `isLanguageAvailable`, `speak()` QUEUE_FLUSH, `shutdown()`; thiếu giọng VI hoặc chưa init → `onBanner(text)` | `app/src/main/java/com/example/wellstride/service/VoiceCoach.kt` (mới) |
| `evaluateCoach()` + `targetPaceFor()` + `announce()`; `private var coachBanner` đưa vào `TrackingState(...)` (chống bị xoá mỗi giây); `isDemoMode` cho `8L` / `10_000L` | `app/src/main/java/com/example/wellstride/service/TrackingService.kt` (sửa — plan cho phép) |
| Thêm `PACE_EPSILON = 0.005f` vào `isSlowPace` (sửa lỗi biên float của T06, **Planner đã cho phép trong phiên**) | `app/src/main/java/com/example/wellstride/domain/RunCalculator.kt` (sửa 1 dòng) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T14CoachPolicyTest.kt` (mới) |

Đã kiểm trên `iCTSV_API34`: **16/16 T14**, toàn suite **140/140**, `assembleDebug` + `compileDebugKotlin --rerun-tasks` không warning, `diff` test rỗng. Máy ảo **có** TTS tiếng Việt (`isLanguageAvailable=1`) → log engine thật `Synthesis request for locale vie-VNM`; chạy chậm 56 giây chỉ phát **1 lần** (cooldown 180 s đúng); `FATAL EXCEPTION` = 0.

**Bước 0 lệch dự kiến:** plan dự kiến 16/16 xanh ngay, thực tế 15/16 vì `isSlowPace(6.9f, 6.0f)` trả `true` (float `6.0f * 1.15f` = `6.8999996…` < `6.9f`). T06 không có test nào cho `isSlowPace` nên lọt. Planner đã cho phép sửa 1 dòng.

**Chưa kiểm được:** nhánh **banner** (máy ảo có TTS VI nên không tự kích hoạt), banner hiện trên UI (chờ T11), mốc 50%/80% và mỗi 1 km trên máy thật, Demo Mode `8L`/`10_000L` (chờ T19).

---

## 5. Phiên 13 — phải làm gì

### Task mở: **T09 — `ui/RunViewModel.kt`** — task đầu Đợt F

Đọc theo thứ tự: [`plan/t09-run-viewmodel.md`](plan/t09-run-viewmodel.md) → [`test/unit/T09RunViewModelTest.kt`](test/unit/T09RunViewModelTest.kt) → plan của T05/T07/T15/T16 (4 phụ thuộc đều đã DONE).

Phạm vi: tạo `app/src/main/java/com/example/wellstride/ui/RunViewModel.kt` (thư mục mới) chứa `RunUiState` + `RunViewModel`. **Không** sửa `RunCalculator.kt`, `TrackingStateHolder.kt`, `LocationSource.kt`, `RunRepository.kt`, `UserPrefs.kt`, `AiCoachProvider.kt`, file Gradle, hay nội dung test.

Lưu ý ràng buộc #2 và #3 ở đầu file: `RunViewModel` **không** giữ `Context` (nên test được trên JVM không cần Robolectric) — `MainActivity` mới là nơi gọi `ContextCompat.startForegroundService`; `ui`/`history`/`weekSummary` dùng `SharingStarted.Eagerly` để test đọc được `.value`. Đây cũng là task **đóng mục `[T05-REVIEW]` còn mở**: `databases/wellstride.db` mới là file 0 byte vì chưa có query nào — query đầu tiên sẽ lộ schema sai nếu có.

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

**Đã chấm xong:** T01, T02, T03, T04, T05, T06, T08, T14, T15, T16, T18 (10/10), **T07 = 8/10 sau đính chính**. Bằng chứng ở [`evident.md`](evident.md) mục `[T01-REVIEW]` … `[T14-REVIEW]` + `[T07-CORRECTION]` + `[T06-CORRECTION]`. **12/22 task DONE — hết Đợt E.**

**Đã làm rõ việc sửa `RunCalculator.kt` ở T14:** người **dùng** đã cho phép sửa `PACE_EPSILON = 0.005f` (Planner kết luận sai lúc đầu, đã đính chính trong `[T14-REVIEW]`). Hợp đồng T06 nay là **19** hằng số public; `plan/t06-run-calculator.md` đã cập nhật. Luật mới ở `AGENT.md` §8: xin phép ai thì ghi đúng người đó, kèm nguyên văn.

**✅ 2 HOTFIX đã xong và Planner đã kiểm lại** (xem `evident.md` mục `[HOTFIX-01-REVIEW]`):
1. `LocationSource.kt` — `Looper.getMainLooper()` thay `null`. **GPS đã chạy end-to-end**: 7 lần `adb emu geo fix` → notification `0.06 km`. Log `invalid null looper` đã hết.
2. `ReminderWorker.NOTIFICATION_ID` → `1002` (TrackingService giữ `1001`).
   *Bẫy khi kiểm tay:* phải gửi `DISCARD` trước khi `START` lại, nếu không service cũ còn ở `PAUSED` và quãng đường đứng ở `0.00 km`. Máy ảo boot lại thì phải `adb root`, nếu không `am start-foreground-service` bị `Permission Denial ... not exported from uid`.

**Mục `[T05-REVIEW]` vẫn mở:** `databases/wellstride.db` = 0 byte, Room chưa tạo schema vì chưa có query — kiểm ở T09.

**T09 — cần kiểm (phiên 13):**

- [ ] `RunUiState` đúng 6 trường + default; `RunViewModel(repository, coach, prefs, holder)` đúng thứ tự tham số, `: ViewModel()`
- [ ] `ui`/`history`/`weekSummary` là `StateFlow` dùng `SharingStarted.Eagerly` (test đọc được `.value`)
- [ ] **Không** giữ `Context` ở bất kỳ đâu trong ViewModel (ràng buộc #2/#3) — test JVM phải chạy được không cần Robolectric
- [ ] `startRun(goal, isDemo = false)`, `pauseRun()`, `resumeRun()`, `finishRun()`, `discardRun()`, `deleteRun(id)`, `updateWeight(kg)` đủ mặt
- [ ] `finishRun()` ghi Room **đúng 1 lần** rồi mới gọi AI; `suggestDiscard` bật khi quãng đường < `MIN_DISTANCE_FOR_DISCARD`
- [ ] `./gradlew testDebugUnitTest --tests "*T09RunViewModelTest*"` PASS; toàn suite **140 + N** xanh; `assembleDebug` BUILD SUCCESSFUL không warning
- [ ] Query đầu tiên chạy thật trên máy ảo → **đóng mục `[T05-REVIEW]`**: `databases/wellstride.db` phải có bảng `run_sessions` 14 cột
