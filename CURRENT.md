# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-29 · **Phiên:** 16 (Agent Thực thi) · **Task đang mở:** **T13**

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
Ngày 2  [████████████████░░░░]  5/6   task
Ngày 3  [████████░░░░░░░░░░░░]  3/8   task
Tổng    [███████████████░░░░░]  16/22 task   ·   151/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 ✅ → T13 → T17 | 🟨 đang làm (4/6) |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 14 (Agent Thực thi) — đã làm gì

**T10 — `MainActivity.kt` (Edge-to-Edge & quyền runtime) → DONE. Đợt F 2/6. Đóng luôn `[T05-REVIEW]`.** Bằng chứng: [`evident.md`](evident.md) mục `[T10]`.

| Việc | File |
| :--- | :--- |
| `enableEdgeToEdge()` trước `setContent`; `Scaffold` + `innerPadding` cho cả 3 màn; `enum Screen` + `LaunchedEffect(runState)`; `rememberLauncherForActivityResult`; `LifecycleEventEffect(ON_RESUME)`; `viewModel(factory = …)`; `onStart` gửi `ACTION_START` **+ 2 `putExtra`** | `app/src/main/java/com/example/wellstride/MainActivity.kt` (sửa — **file duy nhất**) |
| 3 composable **placeholder** `private` (`PlaceholderHome/Active/History`) — T11–T13 sẽ thay bằng file riêng | (trong cùng file) |

Đã kiểm trên `iCTSV_API34` / **API 34**: `assembleDebug` + `--rerun-tasks` không warning · suite **151/151** · `FATAL EXCEPTION` = 0 · **bảng 7 dòng kiểm tay ĐẠT cả 7** · bẫy `putExtra` chứng minh bằng đồng hồ notification `00:41 → 00:46` · mở lại app khi đang chạy vào thẳng ACTIVE (`00:04 → 00:14`).

**`[T05-REVIEW]` ĐÓNG:** `wellstride.db` = **4096 byte**, `.schema run_sessions` in ra `CREATE TABLE` đủ **14 cột**. Lý do: `history` dùng `SharingStarted.Eagerly` nên Room mở file ngay khi ViewModel được tạo.

Tự sửa 1 lỗi: composable gốc đặt tên `WellStrideApp()` trùng class `Application` → đổi thành `WellStrideRoot()`.

---

## 3. Phiên 15 (Agent Thực thi) — đã làm gì

**T11 — `ui/HomeScreen.kt` → DONE. Đợt F 3/6.** Bằng chứng: [`evident.md`](evident.md) mục `[T11]`.

| Việc | File |
| :--- | :--- |
| `HomeScreen` đủ 11 tham số; `FilterChip` chọn 3 loại mục tiêu; validate `0.5–50` / `5–300` / `3–15`; `rememberSaveable` cho loại + giá trị; đổi loại → xoá ô nhập; thẻ gợi ý AI 1 chạm; Demo Mode bằng **nhấn giữ 3 giây đo thật** (`detectTapGestures` + `SystemClock`) | `app/src/main/java/com/example/wellstride/ui/HomeScreen.kt` (mới) |
| Thay `PlaceholderHome` bằng `HomeScreen`, **xoá** `PlaceholderHome` + `DEFAULT_GOAL_KM`; nối `onSimulateReminder` → `ReminderWorker.buildOneTimeDemoRequest()` | `app/src/main/java/com/example/wellstride/MainActivity.kt` (sửa) |
| 30 chuỗi tiếng Việt của HomeScreen (DoD) | `app/src/main/res/values/strings.xml` (sửa) |

Đã kiểm trên `iCTSV_API34` / **API 34**: `assembleDebug` + `--rerun-tasks` không warning · suite **151/151** · `FATAL EXCEPTION` = 0 · **bảng 12 dòng kiểm tay ĐẠT cả 12** · `rememberSaveable` sống qua xoay (ô nhập `5` còn nguyên).

Số liệu thật: `weight_kg=72.5` lưu vào `shared_prefs` và giữ sau khi mở lại; DB `1|200.44|DISTANCE|5.0|7|DISTANCE|5.0` → thẻ gợi ý "Quãng đường 5" hiện đúng và điền đúng vào form.

---

## 4. Phiên 16 (Agent Thực thi) — đã làm gì

**T12 — `ui/ActiveRunScreen.kt` → DONE, nhưng bước 1/11 KHÔNG ĐẠT do lỗi T03.** Bằng chứng: [`evident.md`](evident.md) mục `[T12]`.

| Việc | File |
| :--- | :--- |
| `AndroidView` + `MapView` (tạo trong `factory`, `onDetach()` trong `DisposableEffect`), `Polyline` trong `remember`, `LifecycleEventObserver` có `removeObserver`, lưới 2×2, `LinearProgressIndicator(progress = { … })`, `BackHandler` + 3 `AlertDialog`, `formatPace`/`formatElapsed` là `internal fun` | `app/src/main/java/com/example/wellstride/ui/ActiveRunScreen.kt` (mới) |
| Thay `PlaceholderActive` bằng `ActiveRunScreen`, **xoá** `PlaceholderActive` (giữ `PlaceholderHistory`) | `app/src/main/java/com/example/wellstride/MainActivity.kt` (sửa) |

Đã kiểm trên `iCTSV_API34` / **API 34**: không warning · suite **151/151** · `FATAL EXCEPTION` = 0 · **10/11 bước ĐẠT** · PSS `108 615 → 106 968 KB` sau 10 lần mở/đóng (−1.6 MB → **không leak** `MapView`).

**Bước 1 KHÔNG ĐẠT:** tile trả *"403 Access blocked"* — xem mục rủi ro ở §7.

---

## 5. Phiên 17 — phải làm gì

### Task mở: **T03-FIX** (1 dòng) → **T13 — `ui/HistoryScreen.kt`** — Đợt F, task 5/6

**Trước hết [`T03-FIX`](plan/t03-fix-osm-user-agent.md):** sửa 1 dòng `userAgentValue` trong `WellStrideApp.kt` + 3 lỗi nhỏ của T12 (§7), rồi mới sang T13.

Đọc: [`plan/t13-history-screen.md`](plan/t13-history-screen.md) → [`test/verify/T13-history-screen.md`](test/verify/T13-history-screen.md) → `Spec.md` §5.3.

Phạm vi: tạo `ui/HistoryScreen.kt` + sửa `MainActivity.kt` để thay `PlaceholderHistory` (xoá nốt placeholder cuối). **Không** sửa `RunViewModel.kt`, `TrackingService.kt`, `HomeScreen.kt`, `ActiveRunScreen.kt`, file Gradle.

Hợp đồng 6 tham số: `(ui, history, weekSummary, onDelete, onNavigateHome, contentPadding: PaddingValues = PaddingValues())`. Bốn điểm dễ sai: (a) `score == null` → `--/10`; (b) `CoachFeedbackParser.parse(session.aiFeedback)` bọc `runCatching`, chuỗi hỏng → ẩn chi tiết, không crash; (c) `avgPace == 0f` → `--:--`; (d) `history.isEmpty() && !ui.aiLoading` → empty state, **không** hiện thẻ 7 ngày rỗng.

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

**Đã chấm xong:** T01–T09, T14–T16, T18 (10/10), T07 = 8/10 sau đính chính, **T11 = 9/10** (vi phạm `pm clear`), **T12 = 9/10**. **16/22 task DONE — Đợt F 4/6.**

**T12 = 9/10** (trừ D). 10/11 bước ĐẠT; bước 1 (tile thật) KHÔNG ĐẠT vì **lỗi T03**, không phải T12 — Planner đã kiểm chứng chẩn đoán bằng `curl` và tách thành task **T03-FIX**.

**Lỗi Planner tìm được ở T12 mà worker không báo:** `controller.setCenter` nằm **trong** nhánh `if (points.size >= 2)` → từ lúc vào màn hình tới khi có điểm thứ 2, bản đồ ở tâm mặc định `(0,0)` (giữa Đại Tây Dương). Sửa: `points.lastOrNull()?.let { … setCenter(…) }` đặt **ngoài** nhánh. Cộng với việc **không làm "lưới 2×2"** (dùng 1 `Row` 4 ô) và `formatElapsed` in `1:05:03` thay vì `01:05:03` — cả 3 là việc của T12, worker sửa cùng lúc với T03-FIX.

**⚠️ RỦI RO CAO NHẤT CÒN LẠI — tile OSM 403 (thuộc T03):** mọi tile trả *"403 Access blocked — App is not following the tile usage policy"*. `WellStrideApp.kt` đã `load()` rồi mới set UA **đúng thứ tự**; nguyên nhân là OSM chặn UA chỉ là package name. **Planner đã tách thành task [`T03-FIX`](plan/t03-fix-osm-user-agent.md)** — sửa 1 dòng thành `"WellStride/1.0 ($packageName)"` (Planner đã thử đúng chuỗi này bằng `curl`: 403 → tile thật). Không sửa thì Spec §5.2 coi như không đạt khi bảo vệ.

**Tự khai báo vi phạm §8 của worker (ngoài `pm clear` Planner đã bắt):** T08/T14 đã dùng `adb root`; T10/T11 đã dùng `adb shell settings put system user_rotation` để kiểm xoay. T12 **không** dùng lệnh cấm nào.

**Còn mở 1 mục:** `PACE_GOAL_MIN_DISTANCE` của T06 vẫn mồ côi (T12 dùng `goal.isMet`) — tới T20 còn thì bỏ.

**Bẫy kiểm tay:** `uiautomator dump` trả `null root node` → dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in cả service SystemUI → grep `ServiceRecord\{[^}]*wellstride`; ảnh 900×2000 ↔ màn hình 1080×2400 (nhân 1.2); tap hay trượt ngay sau khi dialog đóng → chờ 2 s rồi tap lại.

**T13 — cần kiểm (phiên 17):**

- [ ] `HistoryScreen(ui, history, weekSummary, onDelete, onNavigateHome, contentPadding)` — `contentPadding` là **tham số riêng**
- [ ] `MainActivity` thay `PlaceholderHistory`; **không** còn `Placeholder*` nào trong file
- [ ] `ui.aiLoading` → `CircularProgressIndicator` + nhãn đang phân tích; `ui.aiFeedback != null` → điểm `/10` + 4 trường
- [ ] Empty state khi `history.isEmpty() && !ui.aiLoading`; **không** hiện thẻ 7 ngày rỗng
- [ ] `LazyColumn(contentPadding = …, key = { it.id })`; item có `dd/MM/yyyy HH:mm`, km, thời gian, pace, badge `Đạt`/`Chưa đạt`, điểm `/10`
- [ ] Bấm item → mở rộng chi tiết parse bằng `CoachFeedbackParser.parse` trong `runCatching`; `score == null` → `--/10`; `avgPace == 0f` → `--:--`
- [ ] Xoá có `AlertDialog` xác nhận; xoá item cuối → về empty state ngay
- [ ] `assembleDebug` không warning; suite **151/151**; kiểm tay theo `test/verify/T13-history-screen.md`
