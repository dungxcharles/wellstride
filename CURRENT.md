# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-30 · **Phiên:** 19 (Agent Thực thi) · **Task đang mở:** **T19**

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
Ngày 3  [██████████░░░░░░░░░░]  4/8   task
Tổng    [█████████████████░░░]  18/22 task   ·   151/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 ✅ → T13 ✅ → T17 ✅ | ✅ xong (6/6) |
| G | T19 → T20 → T21 (bonus) → T22 | 🟨 đang làm (0/4) |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 19 (Agent Thực thi) — đã làm gì

**T17 — nối AI vào ViewModel & màn hình Tổng kết → DONE. Đợt F 6/6 (hết Đợt F).** Bằng chứng: [`evident.md`](evident.md) mục `[T17]`.

| Việc | File |
| :--- | :--- |
| `score` thêm `minimum: 1` + `maximum: 10`; `nextGoalValue` nêu **đơn vị theo từng `nextGoalType`** + quy tắc +5–10 % | `data/GeminiApiService.kt` |
| Kẹp mức tăng 5–10 % **sau parse** (`withSaneNextGoal`); `finishRun()` đưa về **đúng thứ tự 6 bước** (chặn double-tap lên trước) | `ui/RunViewModel.kt` |

Đã kiểm trên `iCTSV_API34` / **API 34**: không warning · suite **151/151** (T09 vẫn xanh) · `FATAL EXCEPTION` = 0 · **bảng 6/6 bước ĐẠT** · `score` trong DB ∈ {3, 2, 7, 8}, **không** có điểm nào = 10 (nên không bị `coerceIn` cắt) · ca **đạt mục tiêu** 0.5 km chạy 542 m → `nextGoalValue = 0.55` = **+10 %** (không phải +20 %) · `Finish` rồi `force-stop` sau 0,4 s → bản ghi **vẫn còn** với `score = NULL` ⇒ **lưu trước, gọi AI sau** · airplane mode → nội dung offline nguyên văn, không crash · `aiFeedback` = JSON **đúng 7 trường**.

**Hai chỗ lệch plan (đã ghi rõ trong `evident.md`):** (a) kẹp 5–10 % đặt ở `RunViewModel` chứ không phải `GeminiCoachProvider`, vì test T16 ghim hợp đồng "provider trả đúng giá trị parse" — kẹp trong provider sẽ làm đỏ test đó; (b) **không** làm tròn 1 chữ số thập phân như `OfflineRuleCoachProvider`, vì với mục tiêu 0.5 km khoảng +5–10 % là `[0.525, 0.55]` mà 1 chữ số thập phân chỉ có `0.5` (+0 %) hoặc `0.6` (+20 %).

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

## 5. Phiên 20 — phải làm gì

### Task mở: **T19 — `DemoSimulationSource` + Menu Demo ẩn** — Đợt G, task 1/4

Đọc: [`plan/t19-demo-mode.md`](plan/t19-demo-mode.md) (kịch bản `script()` phải khớp **chính xác** test) → `test/unit/T19DemoSimulationSourceTest.kt` (copy nguyên văn vào `app/src/test/java/com/example/wellstride/`, package `com.example.wellstride`) → `Spec.md` §8.3.

Phạm vi: `service/DemoSimulationSource.kt` (mới) + sửa `service/TrackingService.kt` (nhánh `ACTION_START_DEMO` đã có sẵn từ T08, nay nối nguồn mô phỏng + tham số coach Demo) + `MainActivity.kt` (nút "Chạy mô phỏng 35 giây" đã nối `onStartDemo` từ T11). **Không** sửa `RunCalculator.kt`, `VoiceCoach.kt`, `ReminderWorker.kt`, file Gradle.

Bốn điểm dễ sai: (a) `script()` là hàm **thuần**, `startMillis` do tham số quyết định, không đọc đồng hồ hệ thống — test JVM chạy được không cần Robolectric; (b) `TOTAL_POINTS = 35`, `SLOW_SEGMENT_END = 10` — 10 khoảng đầu chạy chậm để TTS kêu "tăng tốc"; (c) `DEMO_GOAL = DistanceGoal(0.1f)` phải vượt **50 %, 80 %, 100 %** để thấy milestone; (d) Demo truyền `slowDurationSeconds = 8L` + `cooldownMillis = 10_000L` qua **tham số**, không sửa hằng số gốc của `RunCalculator`.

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

**Đã chấm xong:** T01–T09, T14–T16, T18 (10/10), T07 = 8/10 sau đính chính, **T11 = 9/10** (vi phạm `pm clear`), **T12 = 9/10**, **T03-FIX = 9/10**, **T13 = 9/10**, **T17 = 9/10**. **19/22 task DONE — Đợt F ✅ 6/6, sang Đợt G.**

**T17 = 9/10** — 6/6 bước ĐẠT. Planner xác nhận **cả 2 lệch plan đều đúng**: (a) kẹp 5–10 % ở `RunViewModel` chứ không ở `GeminiCoachProvider` vì test T16 ghim hợp đồng "provider trả đúng giá trị parse"; (b) không làm tròn 1 chữ số thập phân. Bằng chứng quyết định: `targetValue 0.5` + `isGoalMet 1` → `nextGoalValue 0.55` (+10 %, không phải +20 %); `count(score = 10)` = **0** chứng minh `minimum/maximum` của schema có tác dụng. Worker còn bắt được lỗi trong hướng dẫn của Planner (key dạng `AQ.…`, không phải `AIza…`).

**Nợ kỹ thuật để T20 dọn (Planner ghi, không trừ thêm điểm):**

- **`HomeScreen.formatNumber` in `"%.1f"`** → với mục tiêu < 1 km, `0.55` hiện thành `0.6` và nút "Áp dụng gợi ý" điền `0.6` ⇒ người dùng thấy và áp dụng **+20 %**, đúng cái `withSaneNextGoal` vừa kẹp xuống +10 %. **Đây là chỗ T17 chưa đóng vòng.**
- `withSaneNextGoal` (3 nhánh, hàm thuần) **không có unit test** — thêm 3 ca vào `T09RunViewModelTest` bằng fake coach.
- `PACE`: nhân 1,05–1,10 làm mục tiêu **dễ hơn** (phút/km lớn hơn = chậm hơn). Có sẵn từ `OfflineRuleCoachProvider`, nên xử lý riêng cho `PACE`.
- Còn **2 import chết** trong `MainActivity.kt` (`fillMaxWidth` dòng 17, `dp` dòng 28).
- DoD *"cuộn 50 item"* của T13 mới kiểm 10 item; `HistoryScreen` 88 dòng, `SessionCard` 87 dòng (mốc 80).

**Tự khai báo vi phạm §8 của worker (ngoài `pm clear` Planner đã bắt):** T08/T14 đã dùng `adb root`; T10/T11 đã dùng `adb shell settings put system user_rotation` để kiểm xoay. T12 **không** dùng lệnh cấm nào.

**Còn mở 1 mục:** `PACE_GOAL_MIN_DISTANCE` của T06 vẫn mồ côi (T12 dùng `goal.isMet`) — tới T20 còn thì bỏ.

**Bẫy kiểm tay:** `uiautomator dump` trả `null root node` → dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in cả service SystemUI → grep `ServiceRecord\{[^}]*wellstride`; ảnh 900×2000 ↔ màn hình 1080×2400 (nhân 1.2); tap hay trượt ngay sau khi dialog đóng → chờ 2 s rồi tap lại.

**T19 — cần kiểm (phiên 20):**

- [ ] `DemoSimulationSource(intervalMillis = 1000L) : LocationSource`; `track()` trả `Flow<TrackPoint>`
- [ ] `script(startMillis)` là hàm **thuần**, đủ `TOTAL_POINTS = 35`, khớp **chính xác** test JVM
- [ ] 10 khoảng đầu chậm (`SLOW_SEGMENT_END = 10`) → TTS kêu tăng tốc; `DEMO_GOAL = DistanceGoal(0.1f)` vượt 50 %/80 %/100 %
- [ ] Demo truyền `DEMO_SLOW_DURATION_SECONDS = 8L` + `DEMO_COOLDOWN_MILLIS = 10_000L` qua **tham số**, không sửa hằng số `RunCalculator`
- [ ] `ACTION_START_DEMO` nối `DemoSimulationSource`, chạy 35 giây rồi Finish → có bản ghi + khung AI
- [ ] Nút "Giả lập 3 ngày chưa chạy" vẫn bắn thông báo **ngay sau** buổi Demo 35 giây (không bị cooldown 3 ngày chặn)
- [ ] `assembleDebug` không warning; suite **151/151** + test T19; kiểm tay theo `test/verify/T19-*.md`
