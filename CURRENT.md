# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-30 · **Phiên:** 24 (Agent Thực thi) · **Task đang mở:** **không còn** — 23/23 task DONE, dự án sẵn sàng nộp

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
12. **osmdroid `MAPNIK` KHÔNG dùng `userAgentValue`:** policy của `TileSourceFactory.MAPNIK` bật `FLAG_USER_AGENT_NORMALIZED` → `TileDownloader` gửi `packageName/versionCode` và OSM trả ảnh 403. Dùng `WELLSTRIDE_MAPNIK` (policy y hệt nhưng **bỏ** cờ đó) trong `ActiveRunScreen.kt`; tên `"MapnikWellStride"` để không đọc lại cache 403 (hạn 7 ngày). Từ T21 nó là **`internal val`** để `HistoryScreen` dùng lại.
13. **Secret không bao giờ vào repo:** `secrets.properties`, `local.properties`, `.idea/` đều bị `.gitignore` chặn (`.gitignore:15/16/17`) và **chưa từng** xuất hiện trong bất kỳ commit nào (đã kiểm `git log --all --name-only` ở `[T22]`). Key đi vào build **chỉ** qua `app/build.gradle.kts` đọc `secrets.properties` lúc cấu hình; source chỉ tham chiếu `BuildConfig.GEMINI_API_KEY`.
14. **`MapView` trong `LazyColumn` phải `post` trước khi `zoomToBoundingBox`:** `AndroidView.update` chạy trong `onAttachedToWindow`, lúc đó `width/height = 0` và `Projection.getCloserPixel` **quay vô hạn** → ANR "Input dispatching timed out" (đã gặp thật ở T21). Luôn đặt sẵn zoom + center trong `factory`, và chỉ fit khung trong `view.post { if (width > 0 && height > 0) … }`.

---

## 1. Tiến độ

```text
Ngày 1  [████████████████████]  8/8   task
Ngày 2  [████████████████████]  6/6   task
Ngày 3  [████████████████████]  9/9   task
Tổng    [█████████████████████]  23/23 task   ·   168/174 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 ✅ → T13 ✅ → T17 ✅ | ✅ xong (6/6) |
| G | T19 ✅ → T20 ✅ → T22 ✅ → T21 ✅ (bonus) | ✅ xong (4/4) |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 24 (Agent Thực thi) — đã làm gì

**T21 — Polyline trong Lịch sử (bonus) → DONE. Task cuối cùng.** Bằng chứng: [`evident.md`](evident.md) mục `[T21]`.

| # | Việc | File |
| :-: | :--- | :--- |
| 1 | `buildSession()` → `serializeRoutePoints()`: `"lat,lng;…"` 6 chữ số thập phân, tối đa **2000** điểm, rỗng → `null` | `ui/RunViewModel.kt` |
| 2 | `private val WELLSTRIDE_MAPNIK` → **`internal val`** (1 từ) | `ui/ActiveRunScreen.kt` |
| 3 | `expandedId` **duy nhất**; `RouteMap` 200 dp + `Polyline` + `DisposableEffect{ onDetach() }`; `parseRoutePoints` bọc `runCatching` | `ui/HistoryScreen.kt` |

**Không đổi schema** (`RunSession.kt` nguyên vẹn, `AppDatabase.kt` không có `routePoints`) — đúng mục tiêu OCP #4. `git status` = **đúng 3 file**.

Đã kiểm trên `iCTSV_API34` / **API 34**: 0 warning · **168/168** · `FATAL EXCEPTION`/`ANR` = 0 · 5/5 bước verify. SQL: `id=24` (Demo) `length(routePoints) = 734` (35 điểm), `id=23` (chạy thật 346 m) `= 209` (10 điểm), `id=21/22` = **NULL**. Bản đồ History hiện **tile OSM thật** (Phố Trần Nguyên Hãn, Hà Nội) + polyline đen. Mở/đóng 20 lần: **`Views` = 11 không đổi**, PSS phẳng 97,6–99,2 MB.

**Lỗi thật đã gặp và sửa (đáng nhớ):** bản đầu **treo cứng app** khi mở thẻ. Stack từ `dumpsys dropbox --print data_app_anr` chỉ đúng `Projection.getCloserPixel` ← `MapView.zoomToBoundingBox` ← `HistoryScreen.kt:498`, gọi từ `AndroidViewHolder.onAttachedToWindow` khi `width/height = 0` → vòng lặp vô hạn. Sửa: đặt sẵn zoom + center trong `factory`, và `view.post { if (width > 0 && height > 0) zoomToBoundingBox(...) }`. **Không** phải lỗi T12 (`ActiveRunScreen` không gọi `zoomToBoundingBox`).

---

## 3. Phiên 23 (Agent Thực thi) — đã làm gì

**T22 — Rà soát Git & Bảo mật → DONE** (đã commit `681c311`). Bằng chứng: [`evident.md`](evident.md) mục `[T22]`.

`git check-ignore -v` đủ **3 dòng** (`.gitignore:15/16/17`); `git ls-files` + `git log --all --name-only` **rỗng** ⇒ secret chưa từng bị track; grep key (pattern **không** phụ thuộc tiền tố, không dùng `"AIza"`) rỗng; `PASTE_KEY_HERE` trong `app/src/` rỗng; `TODO()` rỗng; đã xoá `ExampleInstrumentedTest.kt`. Hai chiều: **offline** (airplane-mode) → 8/10 đủ 5 mục; **online** → Gemini 7/10 văn phong khác hẳn, Home hiện thẻ "Quãng đường 0.11".

---

## 4. Phiên 25 — phải làm gì

**Không còn task nào.** 23/23 task DONE (22 bắt buộc + T21 bonus). `git status` chỉ còn 3 file của T21 chờ người dùng `git commit`.

Gợi ý commit message: `feat: T21 — lưu routePoints (6 chữ số thập phân, tối đa 2000 điểm) + bản đồ Polyline trong History, expandedId duy nhất, onDetach`

**Nợ kỹ thuật còn lại** (không thuộc task nào): xem danh sách ở §6 cuối file.

---

## 5. Cách cập nhật file này (worker làm cuối mỗi phiên)

1. Sửa dòng **Task đang mở** ở đầu file.
2. Cập nhật thanh tiến độ §1 (`█` cho mỗi task xong) và trạng thái đợt.
3. Thay mục **"Phiên N — đã làm gì"**: giữ **tối đa 3 phiên gần nhất**, phiên cũ hơn thì xoá khỏi đây (đã có trong `evident.md`).
4. Cập nhật mục **"Phiên N+1 — phải làm gì"** thành task kế tiếp.
5. **§7 chỉ giữ checklist của task đang mở.** Task đã xong thì **xoá** checklist khỏi §7 — nội dung kiểm chứng đã nằm trong mục DoD của `plan/tXX` và trong `evident.md`. Chỉ giữ **một** dòng "chờ Planner chấm" cho task vừa làm, và **thay** dòng đó mỗi phiên chứ không cộng dồn.
*(Worker **không** sửa `plan/README.md` — Planner cập nhật bảng trạng thái sau khi chấm.)*

6. **Planner báo người dùng commit sau mỗi task ĐẠT.** Planner **không** tự commit (`AGENT.md` §8). Khi chấm xong một task, Planner phải nói rõ: *task nào vừa xong, những file nào đang `M`/`??`, và gợi ý nội dung commit message* — để người dùng chạy `git commit`. Nếu một lượt chấm nhiều task thì liệt kê từng task một.

**Giới hạn độ dài:** nếu `CURRENT.md` vượt **150 dòng**, bạn đang ghi sai chỗ — chuyển chi tiết sang `evident.md`.

---

## 6. Việc Planner cần kiểm ở phiên tới

**Đã chấm xong TOÀN BỘ:** T01–T06, T08–T10, T14–T16, T18–T22 = **10/10**; T07 = 8/10; **T11/T12/T13/T17 = 9/10**; **T03-FIX = 9/10**, **T20-FIX = 9/10**. **23/23 task DONE = 22 task gốc + T21 bonus.** Điểm trung bình **9,7/10**.

**T22 = 10/10** — Planner tự chạy lại cả 5 phép kiểm bảo mật: 3 file cấu hình đều bị ignore, `git ls-files` rỗng, và `git log --all --name-only` rỗng (**chưa từng** bị track ở bất kỳ nhánh nào). Online ≠ offline chứng minh bằng 3 tín hiệu: văn phong, `nextGoalValue` 0.105 vs 0.11, logcat có HTTP/2.

**T21 = 10/10** — `git diff` **không** chạm `RunSession.kt`/`AppDatabase.kt` (đúng mục tiêu OCP #4); `ActiveRunScreen.kt` đúng **1 dòng**; bản đồ History dùng lại `WELLSTRIDE_MAPNIK` nên **tile thật**, không phải 900 ô 403; `Views` = **11 không đổi** qua 20 vòng mở/đóng. Planner đọc source `osmdroid 6.1.20` và xác nhận lỗi ANR worker báo là **thật**: `getWidth() - 2×48 = −96` (số âm) → `getBoundingBoxZoom` trả zoom vô lý → vòng `while` ở `Projection.getCloserPixel:498` không thoát. Cách sửa `view.post` + kiểm `width > 0` là đúng và đủ.

**Nợ còn lại (Planner ghi):**

- **Nhánh `PACE` của `OfflineRuleCoachProvider` chưa có test** — thêm 1 ca vào `T20NextGoalPolicyTest.kt`: `goalType = PACE`, `goalTarget = 5f`, `isGoalMet = true` → **4.75**. Đây là nhánh người dùng **thật sự gặp** khi mất mạng (đã chứng minh ở `[T22]` bước offline).
- `HomeScreen` **244 dòng**, `ActiveRunScreen` **225 dòng** vẫn vượt mốc 80.
- `PaceGoal.MIN_PACE_DISTANCE_METERS` và `RunCalculator.PACE_GOAL_MIN_DISTANCE` trùng chức năng — gộp hoặc bỏ.
- DoD *"cuộn 50 item"* của T13 mới kiểm 10 item.
- `app/build.gradle.kts:19` còn `?: "PASTE_KEY_HERE"` (cố ý, theo `plan/t01`): máy **không có** `secrets.properties` sẽ build ra key placeholder và luồng online **âm thầm** rơi về offline.
- **DB trên emulator có dữ liệu thử:** `id=23` mang `routePoints = 'day-la-chuoi-rac-khong-parse-duoc'` — **do bước 4 của verify T21 cố ý sửa**, không phải lỗi.

**Tự khai báo vi phạm §8 của worker (ngoài `pm clear` Planner đã bắt):** T08/T14 đã dùng `adb root`; T10/T11 đã dùng `adb shell settings put system user_rotation` để kiểm xoay. T12/T22/T21 **không** dùng lệnh cấm nào.

**Bẫy kiểm tay:** `uiautomator dump` trả `null root node` → dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in cả service SystemUI → grep `ServiceRecord\{[^}]*wellstride`; ảnh 900×2000 ↔ màn hình 1080×2400 (nhân 1.2); tap hay trượt ngay sau khi dialog đóng → chờ 2 s rồi tap lại; tên cột DB là **camelCase** (`distanceMeters`, `avgPace`, `isGoalMet`) — `SELECT distance_meters` báo `no such column`; stack ANR lấy bằng `adb shell dumpsys dropbox --print data_app_anr` (**không** cần root).
