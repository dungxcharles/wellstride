# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-30 · **Phiên:** 24 · **Task đang mở:** **T21** (bonus — Planner đã duyệt làm, sau khi T22 DONE 10/10)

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
13. **Secret không bao giờ vào repo:** `secrets.properties`, `local.properties`, `.idea/` đều bị `.gitignore` chặn (`.gitignore:15/16/17`) và **chưa từng** xuất hiện trong bất kỳ commit nào (đã kiểm `git log --all --name-only` ở `[T22]`). Key đi vào build **chỉ** qua `app/build.gradle.kts` đọc `secrets.properties` lúc cấu hình; source chỉ tham chiếu `BuildConfig.GEMINI_API_KEY`.

---

## 1. Tiến độ

```text
Ngày 1  [████████████████████]  8/8   task
Ngày 2  [████████████████████]  6/6   task
Ngày 3  [████████████████████]  8/8   task
Tổng    [█████████████████████]  22/22 task   ·   168/174 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 ✅ → T13 ✅ → T17 ✅ | ✅ xong (6/6) |
| G | T19 ✅ → T20 ✅ → T22 ✅ → T21 (bonus) | ✅ xong (3/4 + 1 bonus còn lại) |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 23 (Agent Thực thi) — đã làm gì

**T22 — Rà soát Git & Bảo mật trước khi nộp → DONE. Task cuối bắt buộc.** Bằng chứng: [`evident.md`](evident.md) mục `[T22]`.

| # | Kiểm | Kết quả |
| :-: | :--- | :--- |
| 1 | `git status --short` | chỉ ` D …/ExampleInstrumentedTest.kt` — **không** có `secrets.properties` / `local.properties` / `.idea/` |
| 2 | `git check-ignore -v` (3 file) | 3 dòng: `.gitignore:16` secrets · `:15` local.properties · `:17` `.idea/` |
| 3 | `git ls-files` + `git log --all --name-only` | **rỗng** ⇒ chưa từng bị track ⇒ **không** cần `git rm --cached` |
| 4 | grep key (pattern plan, **không** dùng `"AIza"`) + grep riêng `AQ.…` | rỗng cả hai |
| 5 | `PASTE_KEY_HERE` trong `app/src/` · `TODO()` trong `app/src/main/` | rỗng · rỗng |
| 6 | `find app/src -name "Example*Test.kt"` | **FAIL ban đầu** → đã xoá `ExampleInstrumentedTest.kt` → rỗng |
| 7 | `testDebugUnitTest` + `assembleDebug --rerun-tasks` | **168/168**, 0 warning, BUILD SUCCESSFUL |
| 8 | Offline: airplane-mode ON (`ping` = Network unreachable) → Demo 35 s | đánh giá **8/10** đủ 5 mục, JSON 7 trường, không crash |
| 9 | Online: mạng ON (`ping` 0 % loss, DNS OK) → Demo 35 s | Gemini **7/10** văn phong khác hẳn offline; Home hiện thẻ "Quãng đường 0.11" |

Việc ghi duy nhất: xoá `app/src/androidTest/java/com/example/wellstride/ExampleInstrumentedTest.kt` (template, plan yêu cầu). Không sửa `.gitignore`, không sửa code tính năng, **không** `git add`, **không** commit.

---

## 3. Phiên 22 (Agent Thực thi) — đã làm gì

**T20-FIX — `PACE`: nextGoal phải khó hơn, không dễ hơn → DONE.** Bằng chứng: [`evident.md`](evident.md) mục `[T20-FIX]`.

`withSaneNextGoal` kẹp `PACE` vào `[0,90·target, 0,95·target]` (min = 0,90 — đúng thứ tự, vì phút/km **nhỏ hơn = nhanh hơn = khó hơn**); DISTANCE/TIME giữ `[1,05, 1,10]`. Thêm `NEXT_GOAL_MULTIPLIER_PACE = 0.95f` (không đổi `1.10f` cũ), sửa `DESC_NEXT_GOAL_VALUE` nói rõ PACE phải **giảm**, thêm 2 test (`→ 4.75` / `→ 5.0`). Suite **168/168**, kiểm tay `PACE 5.0` → DB `nextGoalValue = 4.5`, thẻ Home hiện "Nhịp 4.5".

---

## 4. Phiên 24 — phải làm gì

### Task mở: **T21 — Polyline trong Lịch sử (bonus)** — task cuối, không bắt buộc nhưng đã duyệt làm

Đọc: [`plan/t21-bonus-polyline.md`](plan/t21-bonus-polyline.md) → `test/verify/T21-bonus-polyline.md` → `Spec.md` §5.2.

Hiện trạng: `TrackingService` **đã** tích luỹ `routePoints` vào `TrackingState` và `ActiveRunScreen` **đã** vẽ `Polyline` (T12). Phần còn thiếu đúng 2 chỗ: (a) `RunViewModel.buildSession()` dòng ~269 đang để `routePoints = null` → phải serialize; (b) `HistoryScreen` dòng ~283 `if (expanded) { SessionDetails(feedback) }` → thêm `MapView` nhỏ.

Phạm vi: `RunViewModel.kt`, `HistoryScreen.kt`, `ActiveRunScreen.kt` (chỉ đổi `private` → `internal` cho `WELLSTRIDE_MAPNIK`). **Không** sửa `TrackingService.kt`, `RunSession.kt`, `AppDatabase.kt`, file Gradle, `test/unit/*.kt`.

Năm điểm dễ sai: (a) **phải dùng lại `WELLSTRIDE_MAPNIK`** — dùng `TileSourceFactory.MAPNIK` là lỗi tile 403 quay lại (xem `[T03-FIX]`); (b) `onDetach()` trong `DisposableEffect` **bắt buộc**, thiếu là leak `MapView`; (c) `routePoints == null` (buổi cũ) và chuỗi hỏng → **ẩn bản đồ**, bọc `runCatching`; (d) giới hạn **2000 điểm** khi serialize, ghi rõ trong KDoc; (e) hiện mỗi item có `expanded` riêng nên mở 3 item = 3 `MapView` cùng sống — đổi sang **một `expandedId` duy nhất**. **Không** đổi schema DB (cột `routePoints` có từ T05).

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

**Đã chấm xong:** T01–T09, T14–T16, T18 (10/10), T07 = 8/10, **T11/T12/T13/T17 = 9/10**, **T03-FIX = 9/10**, **T19/T20/T22 = 10/10**, **T20-FIX = 9/10**. **21/22 task gốc DONE** (+2 task phụ) — chỉ còn **T21** bonus, không bắt buộc.

**T22 = 10/10** — Planner tự chạy lại **cả 5 phép kiểm bảo mật**, tất cả đạt: 3 file cấu hình đều bị ignore, `git ls-files` rỗng, và `git log --all --name-only` rỗng (**chưa từng** bị track ở bất kỳ nhánh nào — phép kiểm mạnh hơn `git ls-files` mà worker tự thêm). Không có key lọt repo (worker kiểm **2** pattern, gồm cả dạng `AQ.…`). Online ≠ offline được chứng minh bằng **3** tín hiệu: văn phong khác hẳn, `nextGoalValue` 0.105 (offline) vs 0.11 (online), và logcat có HTTP/2 của okhttp. Planner kiểm thêm `assembleDebugAndroidTest` vẫn BUILD SUCCESSFUL dù `app/src/androidTest/` giờ rỗng.

**Nợ còn lại (Planner ghi, T22 không xử lý vì task chỉ đọc/kiểm):**

- **Nhánh `PACE` của `OfflineRuleCoachProvider` chưa có test** — thêm 1 ca vào `T20NextGoalPolicyTest.kt`: `goalType = PACE`, `goalTarget = 5f`, `isGoalMet = true` → **4.75**. Đây là nhánh người dùng **thật sự gặp** khi mất mạng (đã chứng minh ở `[T22]` bước offline).
- `HomeScreen` **244 dòng**, `ActiveRunScreen` **225 dòng** vẫn vượt mốc 80.
- `PaceGoal.MIN_PACE_DISTANCE_METERS` và `RunCalculator.PACE_GOAL_MIN_DISTANCE` trùng chức năng — gộp hoặc bỏ.
- DoD *"cuộn 50 item"* của T13 mới kiểm 10 item.
- `app/build.gradle.kts:19` còn `?: "PASTE_KEY_HERE"` (cố ý, theo `plan/t01`): máy **không có** `secrets.properties` sẽ build ra key placeholder và luồng online **âm thầm** rơi về offline.

**Tự khai báo vi phạm §8 của worker (ngoài `pm clear` Planner đã bắt):** T08/T14 đã dùng `adb root`; T10/T11 đã dùng `adb shell settings put system user_rotation` để kiểm xoay. T12 **không** dùng lệnh cấm nào. T22 chỉ dùng `cmd connectivity airplane-mode`, `run-as … sqlite3`, `screencap`, `input tap/swipe`, `am start/force-stop` — **không** vi phạm.

**Bẫy kiểm tay:** `uiautomator dump` trả `null root node` → dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in cả service SystemUI → grep `ServiceRecord\{[^}]*wellstride`; ảnh 900×2000 ↔ màn hình 1080×2400 (nhân 1.2); tap hay trượt ngay sau khi dialog đóng → chờ 2 s rồi tap lại; tên cột DB là **camelCase** (`distanceMeters`, `avgPace`, `isGoalMet`) — `SELECT distance_meters` báo `no such column`.
