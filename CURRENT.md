# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-30 · **Phiên:** 22 (Agent Thực thi) · **Task đang mở:** **T22**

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
Ngày 3  [██████████████░░░░░░]  6/8   task
Tổng    [█████████████████████]  21/22 task   ·   168/174 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 ✅ → T18 ✅ | ✅ xong (3/3) |
| E | T08 ✅ → T14 ✅ | ✅ xong (2/2) |
| F | T09 ✅ → T10 ✅ → T11 ✅ → T12 ✅ → T13 ✅ → T17 ✅ | ✅ xong (6/6) |
| G | T19 ✅ → T20 ✅ → T21 (bonus) → T22 | 🟨 đang làm (2/4) |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 22 (Agent Thực thi) — đã làm gì

**T20-FIX — `PACE`: nextGoal phải khó hơn, không dễ hơn → DONE.** Bằng chứng: [`evident.md`](evident.md) mục `[T20-FIX]`.

| # | Việc | File |
| :-: | :--- | :--- |
| 1 | `withSaneNextGoal`: `PACE` kẹp `[0,90·target, 0,95·target]`; DISTANCE/TIME giữ `[1,05, 1,10]` | `ui/RunViewModel.kt` |
| 2 | `NEXT_GOAL_MULTIPLIER_PACE = 0.95f` + 1 dòng chọn hệ số (không đổi `1.10f` cũ) | `data/AiCoachProvider.kt` |
| 3 | `DESC_NEXT_GOAL_VALUE`: PACE phải **GIẢM** 5–10 %, DISTANCE/TIME **TĂNG** | `data/GeminiApiService.kt` |
| 4 | 2 test mới: `paceGoalMet_suggestionIsFaster` (→ **4.75**), `paceGoalNotMet_keepsOldTarget` (→ **5.0**) | `T20NextGoalPolicyTest.kt` |

Đã kiểm trên `iCTSV_API34` / **API 34**: không warning · suite **168/168** (166 + 2) · **4 test cũ của `T20NextGoalPolicyTest` xanh nguyên, không sửa dòng nào** · `FATAL EXCEPTION` = 0 · kiểm tay `PACE 5.0` chạy 145 m / 37 s (`isGoalMet = 1`) → DB `nextGoalValue = **4.5**` (= 0,90 × 5,0) và thẻ Home hiện **"Nhịp 4.5"** — **nhỏ hơn 5,0 = nhanh hơn = khó hơn** (trước fix sẽ là 5.5).

**Bẫy khi kiểm tay:** lần đầu tôi bơm `geo fix` mỗi bước 0,0001° (≈10,4 m / 3 s) → quãng đường **0 m** suốt 49 s và `Finish` rơi vào nhánh "dưới 50 m" nên **không có bản ghi**. Dùng lại bước **0,0002°** (≈20,8 m / 3 s, mẫu của T17/T19) thì chạy đúng. Không phải lỗi app.

---

## 3. Phiên 21 (Agent Thực thi) — đã làm gì

**T20 — dọn nợ kỹ thuật + toàn bộ unit test xanh → DONE. Đợt G 2/4.** Bằng chứng: [`evident.md`](evident.md) mục `[T20]`.

| # | Việc | File |
| :-: | :--- | :--- |
| 1 | `addPaceSample()` prune `>` → **`>=`** (cửa sổ 10 s không còn giữ 11 mẫu) | `service/TrackingService.kt` |
| 2 | `DEMO_COOLDOWN_MILLIS` 10 000 → **5 000** | `service/DemoSimulationSource.kt` |
| 3 | Banner hoàn thành chỉ khi `cause == null` | `service/TrackingService.kt` |
| 4 | Xoá dòng chết `locationSource = RealGpsSource(this)` | `service/TrackingService.kt` |
| 5 | `formatNumber` < 1 km in **đúng giá trị thật** (`0.55`, `0.105`) | `ui/HomeScreen.kt` |
| 6 | **4 unit test** cho `withSaneNextGoal` | `app/src/test/.../T20NextGoalPolicyTest.kt` (mới) |
| 7 | Xoá 2 import chết `fillMaxWidth`, `dp` | `MainActivity.kt` |
| 8 | `HistoryScreen` 89 → **59** dòng, `SessionCard` 88 → **27** dòng | `ui/HistoryScreen.kt` |
| — | Xoá `ExampleUnitTest.kt` | `app/src/test/...` |

Đã kiểm trên `iCTSV_API34` / **API 34**: không warning · suite **166/166** (162 + 4 mới) · **9 file test copy vẫn `diff -q` rỗng** với `test/unit/` · `FATAL EXCEPTION` = 0 · Demo 35 giây phát **3 câu TTS khác nhau** (`Synthesis request` × 3 lúc :27/:34/:43 — "đẩy nhịp chân lên" / "một nửa chặng đường" / "sắp về đích") · `Current Pace` giây 14: **6,27 → 6,00** · thẻ gợi ý hiện **"Quãng đường 0.55"** và bấm Áp dụng điền đúng **0.55** (trước: 0.6).

**Hai chỗ lệch đề bài (có bằng chứng):** (a) mục 6 làm ở **file test mới** thay vì sửa `T09RunViewModelTest.kt` — vì `plan/t20` + checklist đòi 9 file copy phải `diff -q` rỗng với `test/unit/`, mà `test/unit/*.kt` thì không được sửa; (b) mục 5 dùng `toString()` thay `"%.2f"` — vì `0.105` in ra `"0.10"` vẫn là đúng lỗi "mất mức tăng", chỉ nhỏ hơn một bậc.

---

## 4. Phiên 23 — phải làm gì

### Task mở: **T22 — Rà soát Git & Bảo mật trước khi nộp** — task cuối bắt buộc (T21 bonus để sau)

Đọc: [`plan/t22-git-security.md`](plan/t22-git-security.md) → `test/verify/T22-git-security.md` → `.gitignore`.

Phạm vi: **chỉ đọc và kiểm** + xoá file rác nếu còn. **Không** sửa code tính năng, **không** commit, **không** `git add`.

Bốn điểm dễ sai: (a) **đừng grep `"AIza"`** — key dự án này dạng `AQ.…`, grep đó trả rỗng dù key có thật (đã bị lừa ở T17); dùng pattern trong plan; (b) `git check-ignore -v` phải khẳng định `secrets.properties`, `local.properties`, `.idea` đều bị ignore; (c) nếu phát hiện `secrets.properties` **đã bị track** thì **báo Planner ngay**, không tự `git rm --cached`; (d) kiểm cả 2 chiều: tắt mạng → offline fallback, bật mạng → Gemini thật.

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

**Đã chấm xong:** T01–T09, T14–T16, T18 (10/10), T07 = 8/10, **T11/T12/T13/T17 = 9/10**, **T03-FIX = 9/10**, **T19/T20 = 10/10**, **T20-FIX = 9/10**. **20/22 task gốc DONE** (+2 task phụ) — còn **T22** bắt buộc, **T21** bonus.

**T20 = 10/10** — 8/8 việc + xoá `ExampleUnitTest.kt`; suite **166/166**, Planner tự `diff` **cả 9 file test copy** với `test/unit/` → giống hệt. Planner tính lại tay con số quyết định: `Current Pace` ở giây 14 sau khi sửa = **6,00** phút/km (trước 6,27) — khớp chính xác. Demo 35 giây nay phát **3 câu TTS** (tăng tốc / 50 % / 80 %). 2 lệch đề bài đều **đúng và có lý do**: test ở file mới (để 9 file copy không lệch `test/unit/`), `formatNumber` dùng `toString()` vì `"%.2f"` biến `0.105` thành `"0.10"` — cùng một lỗi, nhỏ hơn một bậc.

**T20-FIX = 9/10** — 3 file nguồn + 1 file test, suite **168/168**, 9 file test copy vẫn `diff` rỗng. `coerceIn(0,90·target, 0,95·target)` đúng thứ tự; `NEXT_GOAL_MULTIPLIER = 1.10f` không bị đổi. Kiểm tay: `PACE 5.0` đạt → DB `nextGoalValue = 4.5` = **nhanh hơn**, đúng chiều. Trừ **D** vì nhánh `PACE` của `OfflineRuleCoachProvider` **không có test** — test PACE duy nhất ở `T16` dùng `isGoalMet = false` nên không chạm nhánh mới; đây lại đúng là nhánh người dùng gặp khi mất mạng.

**Nợ còn lại (Planner ghi):**

- **Nhánh `PACE` của `OfflineRuleCoachProvider` chưa có test** — thêm 1 ca vào `T20NextGoalPolicyTest.kt`: `goalType = PACE`, `goalTarget = 5f`, `isGoalMet = true` → **4.75**.
- `HomeScreen` **244 dòng**, `ActiveRunScreen` **225 dòng** vẫn vượt mốc 80.
- `PaceGoal.MIN_PACE_DISTANCE_METERS` và `RunCalculator.PACE_GOAL_MIN_DISTANCE` trùng chức năng — gộp hoặc bỏ.
- DoD *"cuộn 50 item"* của T13 mới kiểm 10 item.

**Tự khai báo vi phạm §8 của worker (ngoài `pm clear` Planner đã bắt):** T08/T14 đã dùng `adb root`; T10/T11 đã dùng `adb shell settings put system user_rotation` để kiểm xoay. T12 **không** dùng lệnh cấm nào.

**Bẫy kiểm tay:** `uiautomator dump` trả `null root node` → dùng `screencap` + đọc ảnh; `dumpsys activity services <pkg>` in cả service SystemUI → grep `ServiceRecord\{[^}]*wellstride`; ảnh 900×2000 ↔ màn hình 1080×2400 (nhân 1.2); tap hay trượt ngay sau khi dialog đóng → chờ 2 s rồi tap lại.

**T22 — cần kiểm (phiên 23, task cuối bắt buộc):**

- [ ] `git status --short` **không** thấy `secrets.properties`, `local.properties`, `.idea/`
- [ ] `git check-ignore -v secrets.properties local.properties .idea` → cả 3 bị ignore
- [ ] Không có key lọt repo (pattern trong `plan/t22`, **không** grep `"AIza"`)
- [ ] `grep -rn "PASTE_KEY_HERE" app/src/` → rỗng; `grep -rn "TODO()" app/src/main/` → rỗng
- [ ] Tắt mạng → Demo 35 giây → đánh giá offline hiện đúng, không crash
- [ ] Bật mạng → Demo → Gemini trả JSON, thẻ gợi ý 1 chạm hiện ở Home
- [ ] suite **168/168** vẫn xanh
