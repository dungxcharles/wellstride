# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-28 · **Phiên:** 3 (Agent Thực thi) · **Task đang mở:** **T15**

**Ràng buộc thiết kế đã chốt** (Planner, worker **không** được đổi lại):

1. `TrackingStateHolder` là **class**, không phải `object` — `publish(update)` luôn giữ nguyên `runState` hiện tại và `goal = update.goal ?: current.goal`.
2. `UserPrefs` là **interface** — để `RunViewModel` test được trên JVM không cần Robolectric.
3. `RunViewModel` **không** giữ `Context`; `MainActivity` gửi `ContextCompat.startForegroundService` cho `ACTION_START`/`ACTION_START_DEMO`, còn `TrackingService` tự quan sát `holder.state` để đồng bộ `PAUSED`/`FINISHED`/`IDLE` và tự dừng.
4. `ui`/`history`/`weekSummary` dùng `SharingStarted.Eagerly` — để test đọc được `.value`.
5. Toàn bộ logic quyết định (pace, MET, step-gate 4s, GPS fallback chống double-counting, reminder, coach, milestone) nằm trong `RunCalculator` dạng hàm thuần.
6. `CoachFeedbackParser.parse` trả `null` thay vì ném (validate tường minh đủ 7 trường, không tin null-safety của Gson); `RetrofitGeminiApiService` tự bọc envelope Gemini bằng `RequestBody`/`ResponseBody`.
7. `DemoSimulationSource.script()` là hàm thuần — test không phải chờ 35 giây; Demo dùng `DEMO_GOAL = DistanceGoal(0.1f)`, `fakeLastRunMillis` cho nút giả lập 3 ngày.
8. KSP bắt buộc dùng bản **KSP2 `2.3.6+`** tương thích AGP `9.5.2` built-in Kotlin; `.gitignore` chặn cả `secrets.properties` và `.idea/`.

---

## 1. Tiến độ

```text
Ngày 1  [███░░░░░░░░░░░░░░░░░]  3/8   task
Ngày 2  [░░░░░░░░░░░░░░░░░░░░]  0/6   task
Ngày 3  [░░░░░░░░░░░░░░░░░░░░]  0/8   task
Tổng    [███░░░░░░░░░░░░░░░░░]  3/22  task   ·   63/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 → T16 | 🟨 đang làm (2/4) |
| C | T05 → T07 | ⬜ |
| D | T02 → T03 → T18 | ⬜ |
| E | T08 → T14 | ⬜ |
| F | T09 → T10 → T11 → T12 → T13 → T17 | ⬜ |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 1 (Agent Thực thi) — đã làm gì

**T01 — Gradle, KSP2, secrets, BuildConfig → DONE (Planner chấm 10/10).** Bằng chứng: [`evident.md`](evident.md) mục `[T01]` + `[T01-REVIEW]`.

| Việc | File |
| :--- | :--- |
| Thêm 7 version + 11 library + plugin `ksp` (`2.3.6`, KSP2) theo bảng 12 dòng | `gradle/libs.versions.toml` |
| `alias(libs.plugins.ksp) apply false` | `build.gradle.kts` |
| `ksp` plugin, `buildConfig = true`, `testOptions.unitTests.isReturnDefaultValues = true`, 12 dependency, `buildConfigField` từ `secrets.properties` (Configuration Cache-safe) | `app/build.gradle.kts` |
| Tạo placeholder `GEMINI_API_KEY=PASTE_KEY_HERE` | `secrets.properties` (không bị git track) |
| Chặn `secrets.properties` + `.idea/` | `.gitignore` |

Version thực tế đã chốt: Room `2.8.5` · Retrofit `3.0.0` · play-services-location `21.4.0` · osmdroid `6.1.20` · work-runtime-ktx `2.11.2` · lifecycle-compose `2.11.1` · coroutines-test `1.10.2` · ksp `2.3.6`.

---

## 3. Phiên 2 (Agent Thực thi) — đã làm gì

**T04 — `domain/RunGoal.kt` (OCP #3) → DONE (Planner chấm 10/10).** Bằng chứng: [`evident.md`](evident.md) mục `[T04]` + `[T04-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `enum GoalType`, `sealed interface RunGoal` (3 hàm), `DistanceGoal`/`TimeGoal`/`PaceGoal` — 98 dòng, 5 hằng số có tên | `app/src/main/java/com/example/wellstride/domain/RunGoal.kt` (mới) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T04RunGoalTest.kt` (mới) |

Ba điểm dễ sai đã xử lý đúng: `Locale.US` cho `"Còn lại %.1f km"`; `PaceGoal.statusText` **không** dựa vào `isMet` (50 m vẫn ra `"Đạt nhịp"`, không in số giây âm); `targetValue <= 0f` → `progressPercent = 0f` và `isMet = false` cho cả 3 loại.

---

## 4. Phiên 3 (Agent Thực thi) — đã làm gì

**T06 — `domain/RunCalculator.kt` (hàm thuần, primitive) → DONE.** Bằng chứng: [`evident.md`](evident.md) mục `[T06]`.

| Việc | File |
| :--- | :--- |
| `object RunCalculator`: 19 hằng số theo hợp đồng + 15 hằng số nội bộ có tên, 16 hàm thuần (haversine, lọc GPS, step-gate, fallback, stride, pace, MET, milestone, quiet-hour, reminder) — 180 dòng | `app/src/main/java/com/example/wellstride/domain/RunCalculator.kt` (mới) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T06RunCalculatorTest.kt` (mới) |

Đã kiểm: **40/40 T06 PASS**, toàn suite **63/63** (ExampleUnitTest 1 + T04 22 + T06 40), `:app:assembleDebug` BUILD SUCCESSFUL không warning, `diff` test copy rỗng, không `import android`.

Bảy cạm bẫy đã xử lý đúng: `R = 6_371_000.0` (ra `111_194.9` m); `metForSpeed` dùng `<` thuần nên `4.0→3.8`, `11.5→11.5`; `isPointAcceptable` bỏ kiểm vận tốc khi `deltaMillis == 0L`; `gpsDeltaMetersOrZero` trả `0.0` khi recovering / `!hasRecentStep` / `!acceptable` (scenario ra đúng `118.0`); `isCooldownElapsed` giữ tham số mặc định cho T14; `isReminderDue` thuần với `MILLIS_PER_DAY = 86_400_000L`; không hàm nào trả Infinity/NaN.

---

## 5. Phiên 4 — phải làm gì

### Task mở: **T15 — `CoachFeedback` + `GeminiApiService`**

Đọc theo thứ tự: [`plan/t15-coach-feedback-api.md`](plan/t15-coach-feedback-api.md) → [`test/unit/T15CoachFeedbackJsonTest.kt`](test/unit/T15CoachFeedbackJsonTest.kt) (13 test).

Lưu ý phạm vi: **không** sửa file Gradle, **không** thêm dependency, **không** sửa nội dung test, **không** đụng `RunGoal.kt` (T04) hay `RunCalculator.kt` (T06) — cả hai đã DONE. Copy `test/unit/T15CoachFeedbackJsonTest.kt` sang `app/src/test/java/com/example/wellstride/` rồi chạy `./gradlew testDebugUnitTest --tests "*T15CoachFeedbackJsonTest*"`.

Nhắc lại ràng buộc #6 ở đầu file: `CoachFeedbackParser.parse` phải trả `null` thay vì ném khi JSON hỏng.

### Sau T15

`T16` (cuối Đợt B), rồi Đợt C (`T05 → T07`).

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

**Chờ Planner chấm:** T06 — DoD ở [`plan/t06-run-calculator.md`](plan/t06-run-calculator.md), bằng chứng ở [`evident.md`](evident.md) mục `[T06]`. (T04 đã chấm 10/10, xem `[T04-REVIEW]`.)

**T15 — cần kiểm (phiên 4):**

- [ ] `CoachFeedbackParser.parse` trả `null` (không ném) với JSON hỏng/thiếu trường
- [ ] `./gradlew testDebugUnitTest --tests "*T15CoachFeedbackJsonTest*"` → **13/13 PASS**
- [ ] `T04RunGoalTest` (22) + `T06RunCalculatorTest` (40) vẫn xanh — T15 không sửa file của T04/T06
