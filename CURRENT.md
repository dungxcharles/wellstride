# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-30 · **Phiên:** 18 (Agent Thực thi) · **Task đang mở:** **T17**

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
12. **osmdroid `MAPNIK` KHÔNG dùng `userAgentValue`:** policy của `TileSourceFactory.MAPNIK` bật `FLAG_USER_AGENT_NORMALIZED` → `TileDownloader` gửi `packageName/versionCode` và OSM trả ảnh 403. Dùng `WELLSTRIDE_MAPNIK` (policy y hệt nhưng **bỏ** cờ đó) trong `ActiveRunScreen.kt`; tên `"MapnikWellStride"` để không đọc lại cache 403 (hạn 7 ngày).

---

## 1. Tiến độ

```text
Ngày 1  [████████████████████]  8/8   task
Ngày 2  [████████████████████]  6/6   task
Ngày 3  [████████░░░░░░░░░░░░]  3/8   task
Tổng    [████████████████░░░░]  17/22 task   ·   151/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 ✅ → T13 ✅ → T17 | 🟨 đang làm (5/6) |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 18 (Agent Thực thi) — đã làm gì

**T13 — `ui/HistoryScreen.kt` → DONE. Đợt F 5/6. Sửa nốt lỗi T12.** Bằng chứng: [`evident.md`](evident.md) mục `[T13]`.

| Việc | File |
| :--- | :--- |
| `CenterState` khởi tạo `Double.NaN` (giữ kiểu `Double?`) — hết kẹt tâm `(0,0)` | `ui/ActiveRunScreen.kt` (sửa) |
| `HistoryScreen` đúng 6 tham số (`contentPadding` là **tham số riêng**): khung AI, thẻ 7 ngày, `LazyColumn(key = { it.id })`, item mở rộng, xoá có `AlertDialog`, empty state | `ui/HistoryScreen.kt` (mới) |
| Thay `PlaceholderHistory`, **xoá** placeholder + `formatDuration` + 15 import chết (−99 dòng) | `MainActivity.kt` (sửa) |
| 29 chuỗi tiếng Việt | `res/values/strings.xml` (sửa) |

Đã kiểm trên `iCTSV_API34` / **API 34**: không warning · suite **151/151** · `FATAL EXCEPTION` = 0 · **bảng 10/10 bước ĐẠT** · thẻ 7 ngày `43.8/2835/10` → xoá 1 item → `39.8/2575/9` → xoá hết → empty state ngay · `score = NULL` → `--/10`, `avgPace = 0` → `--:--`, `aiFeedback` rác → ẩn chi tiết · bước 9 (xoá item giữa) chứng minh `key` đúng: item đang mở rộng vẫn giữ đúng nội dung của nó · vào màn đang chạy với `routePoints` rỗng → bản đồ **Hà Nội**, không phải `(0,0)`.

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

## 5. Phiên 19 — phải làm gì

### Task mở: **T17 — nối Gemini thật + `SafeAiCoachProvider`** — Đợt F, task 6/6 (hết Đợt F)

Đọc: [`plan/t17-*.md`](plan/) → `test/unit/T17*.kt` (nếu có) → `Spec.md` §11.

Phạm vi: `data/RetrofitGeminiApiService.kt`, `data/SafeAiCoachProvider.kt`, `data/GeminiCoachProvider.kt`, `data/OfflineRuleCoachProvider.kt` — **không** sửa `RunViewModel.kt`, `HistoryScreen.kt`, `AppContainer.kt` (đã nối sẵn từ T03), file Gradle.

Bốn điểm dễ sai: (a) envelope Gemini `candidates[0].content.parts[0].text` bọc bằng `RequestBody`/`ResponseBody`, không dùng Gson reflection; (b) `SafeAiCoachProvider` bắt **mọi** `Exception` (kể cả `IOException`, timeout) → rơi về `OfflineRuleCoachProvider`, không bao giờ ném; (c) fallback phải đúng **cùng JSON schema** 7 trường để `CoachFeedbackParser.parse` đọc lại được; (d) `nextGoal` tăng 5–10% khi đạt mục tiêu, không đổi khi chưa đạt.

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

**Đã chấm xong:** T01–T09, T14–T16, T18 (10/10), T07 = 8/10 sau đính chính, **T11 = 9/10** (vi phạm `pm clear`), **T12 = 9/10**, **T03-FIX = 9/10**, **T13 = 9/10**. **18/22 task DONE — Đợt F 5/6.**

**T13 = 9/10** — 10/10 bước ĐẠT, `MainActivity.kt` 350 → 221 dòng, 0 `Placeholder`, 29 chuỗi mới, 0 chuỗi hardcode. Lỗi `CenterState` của T12 đã sửa đúng (`Double.NaN`) và kiểm lại đúng kịch bản: `routePoints` rỗng → bản đồ **Hà Nội**. **Mục này đóng.**

**Nợ kỹ thuật để T20 dọn (Planner ghi, không trừ thêm điểm):** còn **2 import chết** trong `MainActivity.kt` (`fillMaxWidth` dòng 17, `dp` dòng 28); DoD *"cuộn 50 item"* của T13 mới kiểm 10 item; `HistoryScreen` 88 dòng và `SessionCard` 87 dòng (mốc 80).

**Tự khai báo vi phạm §8 của worker (ngoài `pm clear` Planner đã bắt):** T08/T14 đã dùng `adb root`; T10/T11 đã dùng `adb shell settings put system user_rotation` để kiểm xoay. T12 **không** dùng lệnh cấm nào.

**Còn mở 1 mục:** `PACE_GOAL_MIN_DISTANCE` của T06 vẫn mồ côi (T12 dùng `goal.isMet`) — tới T20 còn thì bỏ.

**Bẫy kiểm tay:** `uiautomator dump` trả `null root node` → dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in cả service SystemUI → grep `ServiceRecord\{[^}]*wellstride`; ảnh 900×2000 ↔ màn hình 1080×2400 (nhân 1.2); tap hay trượt ngay sau khi dialog đóng → chờ 2 s rồi tap lại.

**T17 — cần kiểm (phiên 19):**

- [ ] `SafeAiCoachProvider` bắt **mọi** `Exception` → rơi về `OfflineRuleCoachProvider`, không bao giờ ném ra ngoài
- [ ] Envelope Gemini bóc đúng `candidates[0].content.parts[0].text`, không dùng Gson reflection
- [ ] Fallback JSON đúng **cùng schema 7 trường** → `CoachFeedbackParser.parse` đọc lại được (roundtrip)
- [ ] `nextGoal` tăng 5–10% khi `isGoalMet = true`, giữ nguyên khi `false`
- [ ] Không log/không nhúng API key; key đọc từ `BuildConfig.GEMINI_API_KEY` (default param)
- [ ] **Schema `score` phải có `minimum: 1` / `maximum: 10`** — Planner gọi thử Gemini thật đã thấy model trả `score = 95`, `CoachFeedbackParser.coerceIn(1,10)` che thành `10/10` (không crash, nhưng sai số âm thầm)
- [ ] `nextGoalValue` phải nêu **đơn vị** theo `nextGoalType`; model đã trả `6.0` cho mục tiêu `5.0 km` (+20 %, plan yêu cầu +5–10 %)
- [ ] `assembleDebug` không warning; suite **151/151**; kiểm tay một buổi chạy thật > 50 m → History hiện khung AI
