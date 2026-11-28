# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-28 · **Phiên:** 5 (Agent Thực thi) · **Task đang mở:** **T05**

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
Ngày 3  [██░░░░░░░░░░░░░░░░░░]  2/8   task
Tổng    [█████░░░░░░░░░░░░░░░]  5/22  task   ·   94/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 → T07 | 🟨 đang làm (0/2) |
| D | T02 → T03 → T18 | ⬜ |
| E | T08 → T14 | ⬜ |
| F | T09 → T10 → T11 → T12 → T13 → T17 | ⬜ |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 3 (Agent Thực thi) — đã làm gì

**T06 — `domain/RunCalculator.kt` (hàm thuần, primitive) → DONE (Planner chấm 10/10).** Bằng chứng: [`evident.md`](evident.md) mục `[T06]` + `[T06-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `object RunCalculator`: 19 hằng số theo hợp đồng + 15 hằng số nội bộ có tên, 16 hàm thuần (haversine, lọc GPS, step-gate, fallback, stride, pace, MET, milestone, quiet-hour, reminder) — 180 dòng | `app/src/main/java/com/example/wellstride/domain/RunCalculator.kt` (mới) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T06RunCalculatorTest.kt` (mới) |

Bảy cạm bẫy đã xử lý đúng: `R = 6_371_000.0` (ra `111_194.9` m); `metForSpeed` dùng `<` thuần nên `4.0→3.8`, `11.5→11.5`; `isPointAcceptable` bỏ kiểm vận tốc khi `deltaMillis == 0L`; `gpsDeltaMetersOrZero` trả `0.0` khi recovering / `!hasRecentStep` / `!acceptable` (scenario ra đúng `118.0`); `isCooldownElapsed` giữ tham số mặc định cho T14; `isReminderDue` thuần với `MILLIS_PER_DAY = 86_400_000L`; không hàm nào trả Infinity/NaN.

---

## 3. Phiên 4 (Agent Thực thi) — đã làm gì

**T15 — `CoachFeedback` + `GeminiApiService` → DONE (Planner chấm 10/10).** Bằng chứng: [`evident.md`](evident.md) mục `[T15]` + `[T15-REVIEW]`.

| Việc | File |
| :--- | :--- |
| `data class CoachFeedback` (7 trường) + `object CoachFeedbackParser`: `parse` trả `null` thay vì ném (validate tường minh 7 trường trên `JsonObject`, không tin null-safety của Gson), `fallbackJson` roundtrip | `app/src/main/java/com/example/wellstride/data/CoachFeedback.kt` (mới) |
| `interface GeminiApiService` + `internal interface GeminiRestApi` (`@Body RequestBody` → `ResponseBody`) + `RetrofitGeminiApiService` (OkHttp 15 s, `systemInstruction` + `contents` + `generationConfig`/`responseSchema` 7 trường, key qua header `x-goog-api-key`) | `app/src/main/java/com/example/wellstride/data/GeminiApiService.kt` (mới) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T15CoachFeedbackJsonTest.kt` (mới) |

Cạm bẫy chính đã xử lý: `JsonParser.parseString("")` trả `JsonNull` (phải kiểm `isJsonObject`); envelope rỗng `candidates:[]`/`parts:[]` trả `null` ngay trong `extractPayload`; `nextGoalType` map bằng `GoalType.entries.firstOrNull` (không `valueOf`); `score.coerceIn(1, 10)` sau parse; `fallbackJson` dựng bằng `addProperty` (giữ `Float`, không ép `Double`).

---

## 4. Phiên 5 (Agent Thực thi) — đã làm gì

**T16 — `data/AiCoachProvider.kt` (OCP #2) → DONE. Đợt B hoàn tất (4/4).** Bằng chứng: [`evident.md`](evident.md) mục `[T16]`.

| Việc | File |
| :--- | :--- |
| Một file chứa đủ 5 khai báo: `data class CoachInput` (7 trường), `interface AiCoachProvider`, `GeminiCoachProvider`, `OfflineRuleCoachProvider`, `SafeAiCoachProvider` + 20 hằng số có tên | `app/src/main/java/com/example/wellstride/data/AiCoachProvider.kt` (mới) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T16AiCoachProviderTest.kt` (mới) |

Đã kiểm: **18/18 T16 PASS**, toàn suite **94/94** (1 + 22 + 40 + 13 + 18), `:app:compileDebugKotlin --rerun-tasks` + `:app:assembleDebug` BUILD SUCCESSFUL không warning, `diff` test copy rỗng.

Cạm bẫy chính đã xử lý: `SafeAiCoachProvider` dùng 1 dòng `runCatching { … }.getOrElse { … }` nên bắt cả `OutOfMemoryError`; `GeminiCoachProvider` ném `IllegalStateException("parse failed")` khi parse `null` để decorator fallback; `nextGoalValue` làm tròn bằng `(raw * 10f).roundToInt() / 10f`; `summary` + mọi chuỗi dùng `Locale.US`; `recoveryTip` ngưỡng `calories >= 300`; `CoachInput` giữ đúng thứ tự 7 tham số.

---

## 5. Phiên 6 — phải làm gì

### Task mở: **T05 — Room entity/DAO/DB + `RunRepository` + `UserPrefs`**

Đọc theo thứ tự: [`plan/t05-persistence.md`](plan/t05-persistence.md) → [`test/verify/T05-persistence.md`](test/verify/T05-persistence.md) (task **kiểm tay**, không có unit test).

Lưu ý phạm vi: T05 là task **đầu tiên dùng KSP thật** — phải thấy `RunDao_Impl` / `AppDatabase_Impl` do KSP sinh ra. **Không** sửa file Gradle, **không** thêm dependency, **không** đụng `domain/RunGoal.kt` (T04), `domain/RunCalculator.kt` (T06), `data/CoachFeedback.kt` + `data/GeminiApiService.kt` (T15), `data/AiCoachProvider.kt` (T16).

Ràng buộc #2 ở đầu file: `UserPrefs` phải là **interface** (để `RunViewModel` test trên JVM không cần Robolectric).

### Sau T05

`T07` (cuối Đợt C), rồi Đợt D (`T02 → T03 → T18`).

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

**Đã chấm xong:** T01, T04, T06, T15, T16 — đều 10/10. Bằng chứng ở [`evident.md`](evident.md) mục `[T01-REVIEW]`, `[T04-REVIEW]`, `[T06-REVIEW]`, `[T15-REVIEW]`, `[T16-REVIEW]`. Không còn task nào chờ chấm. **Hết Đợt B — 5/22 task DONE.**

**T05 — cần kiểm (phiên 6):**

- [ ] `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL, KSP sinh `RunDao_Impl` + `AppDatabase_Impl`
- [ ] File generated có `CREATE TABLE IF NOT EXISTS run_sessions` và đủ 14 cột
- [ ] `UserPrefs` là **interface**, không phải class cụ thể (ràng buộc #2)
- [ ] `T04`/`T06`/`T15`/`T16` (94 test) vẫn xanh — T05 không sửa file của các task trước
