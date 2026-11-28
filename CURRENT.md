# CURRENT.md — Con trỏ Phiên làm việc

> File này **ngắn** và **luôn mới**. Nó chỉ trả lời 2 câu: *phiên trước đã làm gì* và *phiên này phải làm gì*.
> Lịch sử đầy đủ nằm ở [`evident.md`](evident.md). Không ghi bằng chứng dài vào file này.

**Cập nhật lần cuối:** 2026-11-28 · **Phiên:** 8 (Agent Thực thi) · **Task đang mở:** **T03**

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
Ngày 1  [██████░░░░░░░░░░░░░░]  6/8   task
Ngày 2  [░░░░░░░░░░░░░░░░░░░░]  0/6   task
Ngày 3  [██░░░░░░░░░░░░░░░░░░]  2/8   task
Tổng    [████████░░░░░░░░░░░░]  8/22  task   ·   109/162 unit test
```

| Đợt | Task (1 phiên = 1 task) | Trạng thái |
| :-: | :--- | :--- |
| A | T01 | ✅ xong (2026-11-28) |
| B | T04 ✅ → T06 ✅ → T15 ✅ → T16 ✅ | ✅ xong (4/4) |
| C | T05 ✅ → T07 ✅ | ✅ xong (2/2) |
| D | T02 ✅ → T03 → T18 | 🟨 đang làm (1/3) |
| E | T08 → T14 | ⬜ |
| F | T09 → T10 → T11 → T12 → T13 → T17 | ⬜ |
| G | T19 → T20 → T21 (bonus) → T22 | ⬜ |

Bảng trạng thái chi tiết từng task: [`plan/README.md`](plan/README.md) §1. Nền móng phiên 0 (bộ khung `AGENT.md` + `plan/` + `test/`): [`evident.md`](evident.md) mục `[T00]`.

---

## 2. Phiên 6 (Agent Thực thi) — đã làm gì

**T05 — Room + `RunRepository` (OCP #4) + `UserPrefs` → DONE (Planner chấm 10/10).** Bằng chứng: [`evident.md`](evident.md) mục `[T05]` + `[T05-REVIEW]`. Task **không có unit test JVM** — kiểm bằng compile + đọc code KSP sinh ra.

| Việc | File (đều trong `data/`) |
| :--- | :--- |
| `@Entity(tableName = "run_sessions")`, 14 cột, `avgPace: Float` không nullable | `RunSession.kt` (mới) |
| 6 hàm: `insert`/`update`/`delete`/`observeAll`/`getLatest`/`getSince`, `ORDER BY dateMillis DESC, id DESC` | `RunDao.kt` (mới) |
| `@Database(version = 1, exportSchema = false)`, singleton `@Volatile` + `synchronized`, `fallbackToDestructiveMigration(dropAllTables = true)`, file `wellstride.db` | `AppDatabase.kt` (mới) |
| `data class WeekSummary`, `interface RunRepository`, `LocalRunRepository` (cửa sổ 7×24 giờ, `sumOf` an toàn với list rỗng) | `RunRepository.kt` (mới) |
| `interface UserPrefs` + `SharedPrefsUserPrefs` (`applicationContext`, `weightKg` mặc định `60f`, sentinel `-1L`) | `UserPrefs.kt` (mới) |

---

## 3. Phiên 7 (Agent Thực thi) — đã làm gì

**T07 — `LocationSource` (OCP #1) + `TrackingStateHolder` → DONE (Planner chấm 10/10). Hết Đợt C (2/2).** Bằng chứng: [`evident.md`](evident.md) mục `[T07]` + `[T07-REVIEW]`.

| Việc | File (thư mục mới `service/`) |
| :--- | :--- |
| `enum RunState`, `data class GeoPoint`, `data class TrackingState` (10 trường đều có default), `class TrackingStateHolder` (`MutableStateFlow` + `asStateFlow()`, 7 hàm) — **68 dòng, 0 `import android`** | `TrackingStateHolder.kt` (mới) |
| `data class TrackPoint`, `interface LocationSource`, `class RealGpsSource` (`callbackFlow` + `awaitClose`, FusedLocation 2 s + `TYPE_STEP_DETECTOR`, `runCatching` + `close()`, `SystemClock.elapsedRealtime()` cho cả 2 nguồn) | `LocationSource.kt` (mới) |
| Copy nguyên bản test của plan | `app/src/test/java/com/example/wellstride/T07TrackingStateHolderTest.kt` (mới) |

---

## 4. Phiên 8 (Agent Thực thi) — đã làm gì

**T02 — AndroidManifest: quyền, Application, Service → DONE.** Bằng chứng: [`evident.md`](evident.md) mục `[T02]`. Task **không có unit test JVM** — kiểm bằng manifest merger.

| Việc | File |
| :--- | :--- |
| Thêm 8 `<uses-permission>` (trước `<application>`), `android:name=".WellStrideApp"`, `<service android:name=".service.TrackingService" android:foregroundServiceType="location" android:exported="false" />` | `app/src/main/AndroidManifest.xml` (sửa — **file duy nhất**) |

Đã kiểm: `:app:processDebugMainManifest` BUILD SUCCESSFUL, `grep -c "uses-permission"` trên file nguồn = **8**, vòng lặp 8 quyền trên merged manifest → 8 dòng `OK` không `THIEU`, merged có `com.example.wellstride.WellStrideApp` + `.service.TrackingService` với `foregroundServiceType="location"` và `exported="false"`, toàn suite **109/109** vẫn xanh.

Merged manifest có **11** quyền (8 của mình + `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` của WorkManager + `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` của AndroidX) — bình thường, **không** đếm tổng trên merged. Không tạo stub `WellStrideApp.kt`/`TrackingService.kt`, không cài app (sẽ `ClassNotFoundException` — đúng dự kiến).

---

## 5. Phiên 9 — phải làm gì

### Task mở: **T03 — `WellStrideApp` + `AppContainer`**

Đọc theo thứ tự: [`plan/t03-app-init.md`](plan/t03-app-init.md) → [`test/verify/T03-app-init.md`](test/verify/T03-app-init.md) (task **kiểm tay**).

Lưu ý phạm vi: T03 tạo `app/src/main/java/com/example/wellstride/WellStrideApp.kt` (+ `AppContainer`, cùng file theo cây file của plan). **Không** sửa file Gradle, **không** thêm dependency, **không** sửa nội dung test, **không** đụng file của T04/T05/T06/T07/T15/T16.

Đây là phiên **đầu tiên được cài app**: manifest T02 đã trỏ `android:name=".WellStrideApp"` nên trước T03 app crash `ClassNotFoundException` — sau T03 phải mở được không crash. `AppContainer` nối **4 hiện thực thật** (không stub): `TrackingStateHolder`, `LocalRunRepository(AppDatabase.getInstance(ctx).runDao())`, `SharedPrefsUserPrefs(ctx)`, `SafeAiCoachProvider(GeminiCoachProvider(RetrofitGeminiApiService()), OfflineRuleCoachProvider())`. DoD còn yêu cầu 2 notification channel `wellstride_tracking` + `wellstride_reminder`.

### Sau T03

`T18` (ReminderWorker) — hết Đợt D.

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

**Đã chấm xong:** T01, T02, T04, T05, T06, T07, T15, T16 — đều 10/10. Bằng chứng ở [`evident.md`](evident.md) mục `[T01-REVIEW]` … `[T07-REVIEW]`. Không còn task nào chờ chấm. **8/22 task DONE — Đợt D 1/3.**

**T03 — cần kiểm (phiên 9):**

- [ ] `WellStrideApp` khai báo `lateinit var container: AppContainer` + `private set`, gán trong `onCreate()`
- [ ] `AppContainer` nối đủ **4 hiện thực thật** (không stub): `TrackingStateHolder`, `LocalRunRepository`, `SharedPrefsUserPrefs`, `SafeAiCoachProvider`
- [ ] `./gradlew :app:assembleDebug` BUILD SUCCESSFUL **và** app cài lên máy mở không crash (lần đầu tiên kiểm được — T02 chưa cài)
- [ ] `adb shell dumpsys notification --noredact | grep wellstride` thấy 2 channel `wellstride_tracking`, `wellstride_reminder`
- [ ] `T04`/`T06`/`T07`/`T15`/`T16` (109 test) vẫn xanh
