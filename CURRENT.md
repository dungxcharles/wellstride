# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-29 · **Phiên:** 15 (Agent Thực thi) · **Task đang mở:** **T12**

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
Ngày 2  [█████████████░░░░░░░]  4/6   task
Ngày 3  [████████░░░░░░░░░░░░]  3/8   task
Tổng    [██████████████░░░░░░]  15/22 task   ·   151/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 → T13 → T17 | 🟨 đang làm (3/6) |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 13 (Agent Thực thi) — đã làm gì

**T09 — `ui/RunViewModel.kt` → DONE. Đợt F 1/6.** Bằng chứng: [`evident.md`](evident.md) mục `[T09]`.

| Việc | File |
| :--- | :--- |
| `RunUiState` (6 trường) + `RunViewModel(repository, coach, prefs, holder)`; `ui = combine(holder.state, internalState)`; `history` từ `repository.observeRuns()`; `weekSummary` **dẫn xuất từ `history`** (cửa sổ 7×24 giờ); cả 3 dùng `SharingStarted.Eagerly` | `app/src/main/java/com/example/wellstride/ui/RunViewModel.kt` (mới — **file duy nhất**) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T09RunViewModelTest.kt` (mới) |

Đã kiểm: **11/11 T09**, toàn suite **151/151**, `assembleDebug` + `compileDebugKotlin --rerun-tasks` không warning, `diff` test rỗng, `grep -c "android.content.Context"` = **0**, `grep -cE "GlobalScope|runBlocking"` = **0**, `git status` chỉ 2 file mới. Chạy **đúng lần đầu**, không phải sửa test hay file của task trước.

Hai điểm Planner nên soi: (a) `update` phải dùng `session.copy(id = savedId)`; (b) `routePoints = null` khi lưu, đúng `plan/t05:77`.

---

## 3. Phiên 14 (Agent Thực thi) — đã làm gì

**T10 — `MainActivity.kt` (Edge-to-Edge & quyền runtime) → DONE. Đợt F 2/6. Đóng luôn `[T05-REVIEW]`.** Bằng chứng: [`evident.md`](evident.md) mục `[T10]`.

| Việc | File |
| :--- | :--- |
| `enableEdgeToEdge()` trước `setContent`; `Scaffold` + `innerPadding` cho cả 3 màn; `enum Screen` + `LaunchedEffect(runState)`; `rememberLauncherForActivityResult`; `LifecycleEventEffect(ON_RESUME)`; `viewModel(factory = …)`; `onStart` gửi `ACTION_START` **+ 2 `putExtra`** | `app/src/main/java/com/example/wellstride/MainActivity.kt` (sửa — **file duy nhất**) |
| 3 composable **placeholder** `private` (`PlaceholderHome/Active/History`) — T11–T13 sẽ thay bằng file riêng | (trong cùng file) |

Đã kiểm trên `iCTSV_API34` / **API 34**: `assembleDebug` + `--rerun-tasks` không warning · suite **151/151** · `FATAL EXCEPTION` = 0 · **bảng 7 dòng kiểm tay ĐẠT cả 7** · bẫy `putExtra` chứng minh bằng đồng hồ notification `00:41 → 00:46` · mở lại app khi đang chạy vào thẳng ACTIVE (`00:04 → 00:14`).

**`[T05-REVIEW]` ĐÓNG:** `wellstride.db` = **4096 byte**, `.schema run_sessions` in ra `CREATE TABLE` đủ **14 cột**. Lý do: `history` dùng `SharingStarted.Eagerly` nên Room mở file ngay khi ViewModel được tạo.

Tự sửa 1 lỗi: composable gốc đặt tên `WellStrideApp()` trùng class `Application` → đổi thành `WellStrideRoot()`.

---

## 4. Phiên 15 (Agent Thực thi) — đã làm gì

**T11 — `ui/HomeScreen.kt` → DONE. Đợt F 3/6.** Bằng chứng: [`evident.md`](evident.md) mục `[T11]`.

| Việc | File |
| :--- | :--- |
| `HomeScreen` đủ 11 tham số; `FilterChip` chọn 3 loại mục tiêu; validate `0.5–50` / `5–300` / `3–15`; `rememberSaveable` cho loại + giá trị; đổi loại → xoá ô nhập; thẻ gợi ý AI 1 chạm; Demo Mode bằng **nhấn giữ 3 giây đo thật** (`detectTapGestures` + `SystemClock`) | `app/src/main/java/com/example/wellstride/ui/HomeScreen.kt` (mới) |
| Thay `PlaceholderHome` bằng `HomeScreen`, **xoá** `PlaceholderHome` + `DEFAULT_GOAL_KM`; nối `onSimulateReminder` → `ReminderWorker.buildOneTimeDemoRequest()` | `app/src/main/java/com/example/wellstride/MainActivity.kt` (sửa) |
| 30 chuỗi tiếng Việt của HomeScreen (DoD) | `app/src/main/res/values/strings.xml` (sửa) |

Đã kiểm trên `iCTSV_API34` / **API 34**: `assembleDebug` + `--rerun-tasks` không warning · suite **151/151** · `FATAL EXCEPTION` = 0 · **bảng 12 dòng kiểm tay ĐẠT cả 12** · `rememberSaveable` sống qua xoay (ô nhập `5` còn nguyên).

Số liệu thật: `weight_kg=72.5` lưu vào `shared_prefs` và giữ sau khi mở lại; DB `1|200.44|DISTANCE|5.0|7|DISTANCE|5.0` → thẻ gợi ý "Quãng đường 5" hiện đúng và điền đúng vào form.

---

## 5. Phiên 16 — phải làm gì

### Task mở: **T12 — `ui/ActiveRunScreen.kt`** (bản đồ + lưới thông số) — Đợt F, task 4/6

Đọc theo thứ tự: [`plan/t12-active-run-screen.md`](plan/t12-active-run-screen.md) → [`test/verify/T12-active-run-screen.md`](test/verify/T12-active-run-screen.md) → `Spec.md` §5.2.

Phạm vi: tạo `app/src/main/java/com/example/wellstride/ui/ActiveRunScreen.kt` + sửa `MainActivity.kt` để thay `PlaceholderActive` (xoá nó). **Không** sửa `RunViewModel.kt`, `TrackingService.kt`, `HomeScreen.kt`, file Gradle.

Hợp đồng 7 tham số: `(ui, onPause, onResume, onFinish, onDiscard, onBackRequest, innerPadding: PaddingValues = PaddingValues())` — chú ý `innerPadding` là **tham số riêng**, không nằm trong `modifier`, vì bản đồ phải full-bleed còn lưới thông số mới nhận padding.

Ba điểm dễ sai nhất: (a) `import org.osmdroid.util.GeoPoint as OsmGeoPoint` để không trùng `com.example.wellstride.service.GeoPoint`; (b) `onDispose { mapView.onDetach() }` **bắt buộc**, thiếu là leak — Planner sẽ kiểm riêng; (c) `BackHandler { onBackRequest() }` mở `AlertDialog` xác nhận, **không** để Back thoát app.

**Đợt F còn 2 task sau T12** (T13/T17). `PlaceholderHistory` vẫn nằm trong `MainActivity.kt` cho tới T13.

---

## 6. Cách cập nhật file này (worker làm cuối mỗi phiên)

1. Sửa dòng **Task đang mở** ở đầu file.
2. Cập nhật thanh tiến độ §1 (`█` cho mỗi task xong) và trạng thái đợt.
3. Thay mục **"Phiên N — đã làm gì"**: giữ **tối đa 3 phiên gần nhất**, phiên cũ hơn thì xoá khỏi đây (đã có trong `evident.md`).
4. Cập nhật mục **"Phiên N+1 — phải làm gì"** thành task kế tiếp.
5. **§7 chỉ giữ checklist của task đang mở.** Task đã xong thì **xoá** checklist khỏi §7 — nội dung kiểm chứng đã nằm trong mục DoD của `plan/tXX` và trong `evident.md`. Chỉ giữ **một** dòng "chờ Planner chấm" cho task vừa làm, và **thay** dòng đó mỗi phiên chứ không cộng dồn.
*(Worker **không** sửa `plan/README.md` — Planner cập nhật bảng trạng thái sau khi chấm.)*

6. **Planner báo người dùng commit sau mỗi task ĐẠT.** Planner **không** tự commit (`AGENT.md` §8). Khi chấm xong một task, Planner phải nói rõ: *task nào vừa xong, những file nào đang `M`/`??`, và gợi ý nội dung commit message* — để người dùng chạy `git commit`. Nếu một lượt chấm nhiều task thì liệt kê từng task một.

**Giới hạn độ dài:** nếu `CURRENT.md` vượt **150 dòng**, bạn đang ghi sai chỗ — chuyển chi tiết sang `evident.md`.

---

## 7. Việc Planner cần kiểm ở phiên tới

**Đã chấm xong:** T01–T09, T14–T16, T18 — tất cả **10/10**, riêng **T07 = 8/10 sau đính chính**. Bằng chứng: [`evident.md`](evident.md) mục `[xx-REVIEW]`. **15/22 task DONE — Đợt F 3/6.**

**`[T05-REVIEW]` ĐÃ ĐÓNG ở T10:** `wellstride.db` = 4096 byte, `.schema run_sessions` in ra `CREATE TABLE` đủ **14 cột**. Không cần kiểm lại.

**Luật vừa bị vi phạm ở T11:** worker dùng `adb shell pm clear` (bị cấm ở `AGENT.md` §8). Không hại emulator, nhưng đã trừ 1 điểm. Cách đúng để test DB rỗng: `run-as … sqlite3 databases/wellstride.db "DELETE FROM run_sessions;"`.

**Còn mở 1 mục:** `PACE_GOAL_MIN_DISTANCE` của T06 vẫn chưa ai dùng — nếu tới T20 còn mồ côi thì bỏ hoặc dùng ở T12.

**Bẫy kiểm tay đã gặp (đừng lặp lại):** gửi `DISCARD` trước khi `START` lại; máy ảo boot lại phải `adb root`, không thì `am start-foreground-service` bị `Permission Denial … not exported from uid`; `uiautomator dump` trên `iCTSV_API34` trả `null root node` → phải dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in **cả** service của SystemUI, muốn đếm service của app phải grep `ServiceRecord\{[^}]*wellstride`.

**T11 đã chấm xong (9/10).** Không còn task nào chờ chấm.

**T12 — cần kiểm (phiên 16):**

- [ ] `ActiveRunScreen(ui, onPause, onResume, onFinish, onDiscard, onBackRequest, innerPadding)` — `innerPadding` là **tham số riêng**, không nằm trong `modifier`
- [ ] `MainActivity` thay `PlaceholderActive` bằng `ActiveRunScreen` (xoá placeholder); `PlaceholderHistory` **vẫn giữ** (T13 mới thay)
- [ ] `import org.osmdroid.util.GeoPoint as OsmGeoPoint` — không trùng `service.GeoPoint`; `routePoints` rỗng → **không** vẽ `Polyline`, không crash
- [ ] `onDispose { mapView.onDetach() }` **có mặt** (Planner kiểm riêng — lỗi phổ biến nhất của osmdroid trong Compose); `MapView.onResume/onPause` qua `LifecycleEventObserver`
- [ ] Bản đồ **full-bleed** dưới status bar; chỉ lưới thông số nhận `innerPadding`
- [ ] Định dạng: pace `null` → `--:--`, có giá trị → `m:ss`; Time `hh:mm:ss` nếu ≥ 1 giờ ngược lại `mm:ss`; **không bao giờ** in `Infinity`/`NaN`/`0:00`
- [ ] `PACE` → nhãn `statusText` (xanh `Đạt nhịp` / cam `Chậm hơn N giây/km`); `DISTANCE`/`TIME` → `LinearProgressIndicator` theo `progressPercent`
- [ ] `BackHandler { onBackRequest() }` → `AlertDialog` xác nhận, **không** để Back thoát app; `ui.suggestDiscard == true` → dialog gợi ý Discard
- [ ] `assembleDebug` BUILD SUCCESSFUL không warning; suite **151/151**; kiểm tay theo `test/verify/T12-active-run-screen.md`
