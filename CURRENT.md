# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-28 · **Phiên:** 1 (Agent Thực thi) · **Task đang mở:** **T04**

---

## 1. Tiến độ

```text
Ngày 1  [█░░░░░░░░░░░░░░░░░░░]  1/8   task
Ngày 2  [░░░░░░░░░░░░░░░░░░░░]  0/6   task
Ngày 3  [░░░░░░░░░░░░░░░░░░░░]  0/8   task
Tổng    [█░░░░░░░░░░░░░░░░░░░]  1/22  task   ·   0/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 → T06 → T15 → T16 | ⬜ |
| C | T05 → T07 | ⬜ |
| D | T02 → T03 → T18 | ⬜ |
| E | T08 → T14 | ⬜ |
| F | T09 → T10 → T11 → T12 → T13 → T17 | ⬜ |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1.

---

## 2. Phiên 0 (Planner) — đã làm gì

Không viết code nghiệp vụ. Đã dựng và hiệu chỉnh toàn bộ bộ khung điều phối (Rev 1):

| Việc | File |
| :--- | :--- |
| Bản giao việc cho worker agent (vai trò, luật, DoD, thang điểm) | [`AGENT.md`](AGENT.md) |
| Chia 22 task thành 22 file tự chứa, chuẩn hoá DAG & hợp đồng API | [`plan/`](plan/) (23 file) |
| Viết sẵn 162 unit test JVM cho 9 task logic (đủ GPS fallback & chống double-count) | [`test/unit/`](test/unit/) (9 file) |
| Viết 13 kịch bản kiểm tay cho 13 task còn lại | [`test/verify/`](test/verify/) (13 file) |
| Bảng mapping 22 task ↔ kiểm chứng + lưu ý Windows | [`test/README.md`](test/README.md) |
| Sổ bằng chứng (append-only) | [`evident.md`](evident.md) |

**Quyết định thiết kế đã chốt** (worker không được đổi lại):

1. `TrackingStateHolder` là **class**, không phải `object` — `publish(update)` luôn giữ nguyên `runState` hiện tại và `goal = update.goal ?: current.goal`.
2. `UserPrefs` là **interface** — để `RunViewModel` test được trên JVM không cần Robolectric.
3. `RunViewModel` **không** giữ `Context`; `MainActivity` gửi `ContextCompat.startForegroundService` cho `ACTION_START`/`ACTION_START_DEMO`, còn `TrackingService` tự quan sát `holder.state` để đồng bộ `PAUSED`/`FINISHED`/`IDLE` và tự dừng.
4. `ui`/`history`/`weekSummary` dùng `SharingStarted.Eagerly` — để test đọc được `.value`.
5. Toàn bộ logic quyết định (pace, MET, step-gate 4s, GPS fallback chống double-counting, reminder, coach, milestone) nằm trong `RunCalculator` dạng hàm thuần.
6. `CoachFeedbackParser.parse` trả `null` thay vì ném (validate tường minh đủ 7 trường, không tin null-safety của Gson); `RetrofitGeminiApiService` tự bọc envelope Gemini bằng `RequestBody`/`ResponseBody`.
7. `DemoSimulationSource.script()` là hàm thuần — test không phải chờ 35 giây; Demo dùng `DEMO_GOAL = DistanceGoal(0.1f)`, `fakeLastRunMillis` cho nút giả lập 3 ngày.
8. KSP bắt buộc dùng bản **KSP2 `2.3.6+`** tương thích AGP `9.5.2` built-in Kotlin; `.gitignore` chặn cả `secrets.properties` và `.idea/`.

---

## 3. Phiên 1 (Agent Thực thi) — đã làm gì

**T01 — Gradle, KSP2, secrets, BuildConfig → DONE.** Bằng chứng đầy đủ: [`evident.md`](evident.md) mục `[T01]`.

| Việc | File |
| :--- | :--- |
| Thêm 7 version + 11 library + plugin `ksp` (`2.3.6`, KSP2) theo bảng 12 dòng | `gradle/libs.versions.toml` |
| `alias(libs.plugins.ksp) apply false` | `build.gradle.kts` |
| `ksp` plugin, `buildConfig = true`, `testOptions.unitTests.isReturnDefaultValues = true`, 12 dependency, `buildConfigField` từ `secrets.properties` (Configuration Cache-safe) | `app/build.gradle.kts` |
| Tạo placeholder `GEMINI_API_KEY=PASTE_KEY_HERE` | `secrets.properties` (không bị git track) |
| Chặn `secrets.properties` + `.idea/` | `.gitignore` |

Version thực tế đã chốt: Room `2.8.5` · Retrofit `3.0.0` · play-services-location `21.4.0` · osmdroid `6.1.20` · work-runtime-ktx `2.11.2` · lifecycle-compose `2.11.1` · coroutines-test `1.10.2` · ksp `2.3.6`.

Đã kiểm: `:app:assembleDebug` BUILD SUCCESSFUL (có `kspDebugKotlin`, không có `kaptDebugKotlin`), `BuildConfig.GEMINI_API_KEY = "PASTE_KEY_HERE"`, build vẫn xanh khi thiếu `secrets.properties`, `git status` không thấy `secrets.properties`/`.idea/`.

---

## 4. Phiên 2 — phải làm gì

### Task mở: **T04 — `domain/RunGoal.kt` (OCP #3)**

> **Planner đã chốt lại thứ tự:** task kế tiếp là **T04**, không phải T02. Lý do: T04 nằm trên đường găng `T01 → T04 → T07 → T03 → T08 → T10 → T12`, còn T02 không nằm trên đường găng và chỉ cần trước T03 (Đợt D). [`plan/README.md`](plan/README.md) §3 giữ nguyên: Đợt B = `T04 → T06 → T15 → T16`.

Đọc theo thứ tự: [`plan/t04-run-goal.md`](plan/t04-run-goal.md) → [`test/unit/T04RunGoalTest.kt`](test/unit/T04RunGoalTest.kt).

Lưu ý phạm vi: T04 chỉ tạo **một** file `app/src/main/java/com/example/wellstride/domain/RunGoal.kt`. **Không** sửa file Gradle, **không** thêm dependency, **không** sửa nội dung test. Copy `test/unit/T04RunGoalTest.kt` sang `app/src/test/java/com/example/wellstride/` rồi chạy `./gradlew testDebugUnitTest --tests "*T04RunGoalTest*"` (22 test).

### Sau T04

`T06 → T15 → T16` (phần còn lại của Đợt B), rồi Đợt C (`T05 → T07`).

---

## 5. Cách cập nhật file này (worker làm cuối mỗi phiên)

1. Sửa dòng **Task đang mở** ở đầu file.
2. Cập nhật thanh tiến độ §1 (`█` cho mỗi task xong) và trạng thái đợt.
3. Thay mục **"Phiên N — đã làm gì"**: giữ **tối đa 3 phiên gần nhất**, phiên cũ hơn thì xoá khỏi đây (đã có trong `evident.md`).
4. Cập nhật mục **"Phiên N+1 — phải làm gì"** thành task kế tiếp.
*(Worker **không** sửa `plan/README.md` — Planner cập nhật bảng trạng thái sau khi chấm.)*

**Giới hạn độ dài:** nếu `CURRENT.md` vượt **150 dòng**, bạn đang ghi sai chỗ — chuyển chi tiết sang `evident.md`.

---

## 6. Việc Planner cần kiểm ở phiên tới

**T01 — đã kiểm xong (2026-11-28), chấm 10/10.** Build sạch từ 0, `BuildConfig` đọc đúng file (thử bằng key khác), KSP2 không kapt, `git status` sạch, build không fail khi thiếu `secrets.properties`. Chi tiết: [`evident.md`](evident.md) mục `[T01-REVIEW]`.

**T04 — cần kiểm:**

- [ ] `git diff` chỉ đụng `domain/RunGoal.kt` + file test copy sang `app/src/test/`
- [ ] `./gradlew testDebugUnitTest --tests "*T04RunGoalTest*"` → **22/22 PASS**
- [ ] Nội dung `app/src/test/.../T04RunGoalTest.kt` giống hệt `test/unit/T04RunGoalTest.kt` (không sửa test)
- [ ] Hợp đồng khớp: `GoalType`, `sealed interface RunGoal` với 3 hàm, 3 `data class`
- [ ] `PaceGoal.statusText` không in số giây âm khi `distanceMeters < 100`
- [ ] `evident.md` + `CURRENT.md` đã cập nhật, có output test thật
