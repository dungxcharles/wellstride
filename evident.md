# evident.md — Sổ Bằng chứng

> **Append-only.** Chỉ thêm mục mới ở cuối, không sửa mục cũ.
> Mỗi task DONE = 1 mục. Mục phải có **lệnh đã chạy** và **output thật**.
> Mục đích: giữ [`CURRENT.md`](CURRENT.md) ngắn, và cho Planner đối chiếu khi chấm điểm.

**Quy ước:** mục mới nhất ở **cuối file**. Không xoá mục cũ kể cả khi task bị làm lại (thêm mục mới ghi `REWORK`).

---

## Mẫu một mục

~~~markdown
## [TXX] <tên task> — DONE | PARTIAL | BLOCKED | SKIPPED

- **Ngày:** YYYY-MM-DD
- **File đã tạo/sửa:**
  - `path/to/File.kt` — <1 dòng mô tả>
- **Bằng chứng:**
  ```bash
  <lệnh đã chạy>
  ```
  ```text
  <output thật, dán nguyên phần tóm tắt>
  ```
- **Lệch so với plan:** không có | <mô tả + lý do>
- **Rủi ro còn lại:** không có | <mô tả>
- **Planner chấm:** _chưa chấm_ | A:_ B:_ C:_ D:_ E:_ = _/10
~~~

---

## [T00] Khởi tạo bộ khung điều phối — DONE

- **Ngày:** 2026-11-28
- **Người làm:** Planner (không phải worker agent)
- **File đã tạo:**
  - `AGENT.md` — bản giao việc: vai trò, luật cứng, quy trình 7 bước, DoD 6 điều, thang điểm 5 tiêu chí
  - `plan/README.md` + `plan/t01..t22-*.md` — 22 task tự chứa, có hợp đồng API và edge case
  - `test/README.md` + `test/unit/*.kt` (9 file, 146 test) + `test/verify/*.md` (13 file)
  - `CURRENT.md` — con trỏ phiên
  - `evident.md` — file này
- **Bằng chứng:**
  ```bash
  find plan -name "*.md" | wc -l          # 23
  ls test/unit/*.kt | wc -l               # 9
  grep -c "@Test" test/unit/*.kt          # tổng 146
  ls test/verify/*.md | wc -l             # 13
  ```
  ```text
  plan/:   23 file markdown
  test/unit/:   9 file Kotlin, 146 @Test
  test/verify/: 13 file markdown
  mapping: 22/22 task có đúng 1 kiểm chứng
  ```
- **Lệch so với plan:** không có (đây là phiên tạo plan)
- **Rủi ro còn lại:**
  - Version thư viện trong T01 là **gợi ý** (dạng `2.8.x`), worker phải chốt bản thật và ghi lại ở mục T01.
  - 13 task kiểm tay chưa có bằng chứng thực thi — chỉ có kịch bản.
  - Chưa có dòng code nghiệp vụ nào; `app/src` vẫn là scaffold Compose mặc định.
- **Planner chấm:** không áp dụng (Planner tự làm)

---

## [T00-REV1] Hiệu chỉnh Plan, Test và Hợp đồng API (Planner Review) — DONE

- **Ngày:** 2026-11-28
- **Người làm:** Planner (rà soát & hiệu chỉnh trước khi khởi động T01)
- **File đã sửa:**
  - `AGENT.md`, `CURRENT.md`, `PLAN.md`, `plan/README.md` — gỡ mâu thuẫn quyền sửa file, chuẩn hoá 1 phiên = 1 task, sắp xếp lại DAG & 7 đợt (`T01 → T04,T06,T15,T16 → T05,T07 → T02,T03,T18 → T08,T14 → T09..T13,T17 → T19..T22`) để loại bỏ lỗi phụ thuộc ngược và không cần stub ở `AppContainer`
  - `plan/t01..t22` — chốt KSP2 `2.3.6+` (AGP `9.5.2`) + Configuration Cache + `.idea/` vào `.gitignore`; khôi phục thuật toán Step-gate 4s, GPS Fallback & chống Double-Counting (`RunCalculator`, `TrackPoint.isGpsPoint`, `TrackingService`); sửa đặc tả `TrackingStateHolder.publish()` giữ `runState` + `goal`; đồng bộ vòng đời `MainActivity`/`RunViewModel`/`TrackingService`; bổ sung `weekSummary` và reset trạng thái trong `RunViewModel`; khớp hợp đồng UI `HomeScreen`/`ActiveRunScreen`/`HistoryScreen`; chốt ranh giới `RetrofitGeminiApiService` ↔ `GeminiCoachProvider`; chốt `DEMO_GOAL`, `fakeLastRunMillis`, `POST_NOTIFICATIONS` check và nối `ReminderWorker` vào `WellStrideApp`
  - `test/unit/{T04,T06,T09,T16}*Test.kt` — bổ sung 16 unit test mới (tổng **162 `@Test`**) phủ chống double-counting GPS 15s, step-gate 4s, `PaceGoal` < 100m, chạy buổi 2 + `weekSummary` trên `RunViewModel`, và `GeminiCoachProvider`
  - `test/verify/{T01,T02,T03,T05,T20,T22}*.md`, `test/README.md` — sửa bẫy đếm 8 quyền trên merged manifest ở T02, tách bước launch app sang T03, cập nhật số test 162, bổ sung lưu ý Windows/PowerShell
- **Bằng chứng:**
  ```powershell
  # Đếm @Test trong test/unit/*.kt -> tổng 162 (22+40+15+11+16+13+18+15+12)
  # CURRENT.md: 97 dòng (< 150)
  # Kiểm tra chéo 22/22 header Phụ thuộc khớp plan/README.md
  ```
- **Lệch so với plan:** đây là bản hiệu chỉnh chuẩn của Planner trước Phiên 1
- **Rủi ro còn lại:**
  - Version thư viện cụ thể trong T01 (`2.8.x`, `3.0.x`...) vẫn cần chốt bản stable resolve được trên máy chạy thực tế ở Phiên 1.
- **Planner chấm:** không áp dụng (Planner tự hiệu chỉnh)

---

<!-- ===== Thêm mục mới bên dưới dòng này ===== -->

---

## [T01] Gradle, KSP2, secrets, BuildConfig — DONE

- **Ngày:** 2026-11-28
- **File đã tạo/sửa:**
  - `gradle/libs.versions.toml` — thêm 7 version (`ksp`, `room`, `retrofit`, `playServicesLocation`, `osmdroid`, `workRuntimeKtx`, `coroutinesTest`), 11 library + plugin `ksp`; 2 library lifecycle-compose dùng chung `version.ref = "lifecycleRuntimeKtx"`
  - `build.gradle.kts` — thêm `alias(libs.plugins.ksp) apply false`
  - `app/build.gradle.kts` — `alias(libs.plugins.ksp)`, `buildConfig = true`, `testOptions.unitTests.isReturnDefaultValues = true`, 12 dependency (room-compiler qua `ksp`, coroutines-test qua `testImplementation`), đọc `secrets.properties` bằng `providers.fileContents(...).asText.orNull` → `buildConfigField` trong `defaultConfig`
  - `secrets.properties` — tạo mới, đúng 1 dòng `GEMINI_API_KEY=PASTE_KEY_HERE` (placeholder, không phải key thật)
  - `.gitignore` — thêm `secrets.properties` và `.idea/`
- **Version thực tế đã chốt** (đều resolve được, khớp bảng gợi ý của plan):

  | Alias | Version | Ghi chú |
  | :--- | :--- | :--- |
  | `ksp` (plugin) | `2.3.6` | KSP2, chạy được với AGP `9.5.2` built-in Kotlin (task `kspDebugKotlin` sinh ra, không có `kaptDebugKotlin`) |
  | `room-runtime` / `room-ktx` / `room-compiler` | `2.8.5` | bản stable mới nhất dòng `2.8.x` |
  | `retrofit` / `converter-gson` | `3.0.0` | bản `3.x` duy nhất hiện có |
  | `play-services-location` | `21.4.0` | mới nhất dòng `21.x` |
  | `osmdroid` | `6.1.20` | mới nhất dòng `6.1.x` |
  | `work-runtime-ktx` | `2.11.2` | mới nhất dòng `2.11.x` |
  | `lifecycle-viewmodel-compose` / `lifecycle-runtime-compose` | `2.11.1` | dùng chung `version.ref = "lifecycleRuntimeKtx"` |
  | `coroutines-test` | `1.10.2` | mới nhất dòng `1.10.x` |

- **Bằng chứng:**

  **1. Build sạch**
  ```bash
  ./gradlew :app:assembleDebug
  ```
  ```text
  > Task :app:kspDebugKotlin
  > Task :app:compileDebugKotlin
  > Task :app:assembleDebug

  BUILD SUCCESSFUL in 1m 27s
  39 actionable tasks: 39 executed
  Configuration cache entry stored.
  ```

  **2. BuildConfig có `GEMINI_API_KEY`**
  ```bash
  ./gradlew :app:generateDebugBuildConfig
  find app/build/generated -name "BuildConfig.java" -exec grep -n "GEMINI_API_KEY" {} \;
  ```
  ```text
  BUILD SUCCESSFUL in 1s
  === find + grep ===
  13:  public static final String GEMINI_API_KEY = "PASTE_KEY_HERE";
  ```

  **3. KSP đã chạy (KSP2, không phải kapt)**
  ```bash
  ./gradlew :app:tasks --all | grep -i ksp
  ```
  ```text
  kspDebugAndroidTestKotlin
  kspDebugKotlin
  kspDebugUnitTestKotlin
  kspReleaseKotlin
  ```
  (không có dòng nào chứa `kapt`)

  **4. `secrets.properties` và `.idea/` không bị git thấy**
  ```bash
  git status --short
  git check-ignore -v secrets.properties .idea
  ```
  ```text
  ?? .gitignore
  ?? AGENT.md
  ?? CURRENT.md
  ?? PLAN.md
  ?? Spec.md
  ?? app/
  ?? build.gradle.kts
  ?? evident.md
  ?? gradle.properties
  ?? gradle/
  ?? gradlew
  ?? gradlew.bat
  ?? plan/
  ?? settings.gradle.kts
  ?? test/
  === git check-ignore -v ===
  .gitignore:16:secrets.properties	secrets.properties
  .gitignore:17:.idea/	.idea
  ```
  (repo chưa có commit nào nên mọi file hiện là untracked; `secrets.properties` và `.idea/` **không** xuất hiện)

  **5. Build không fail khi thiếu `secrets.properties`**
  ```bash
  mv secrets.properties secrets.properties.bak
  ./gradlew :app:assembleDebug
  mv secrets.properties.bak secrets.properties
  ```
  ```text
  BUILD SUCCESSFUL in 2s
  39 actionable tasks: 39 up-to-date
  Configuration cache entry stored.
  === restore ===
  GEMINI_API_KEY=PASTE_KEY_HERE
  ```
  Chạy lại với `--rerun-tasks` khi file vẫn vắng mặt để chắc chắn task sinh BuildConfig thật sự chạy:
  ```text
  Reusing configuration cache.
  > Task :app:generateDebugBuildConfig
  BUILD SUCCESSFUL in 7s
  ```

  **6. Version thật resolve được (không chỉ khai báo)**
  ```bash
  ./gradlew :app:dependencies --configuration debugRuntimeClasspath
  ```
  ```text
  androidx.room:room-runtime:2.8.5
  androidx.room:room-ktx:2.8.5
  androidx.room:room-compiler:2.8.5        (kspDebugKotlinProcessorClasspath)
  com.squareup.retrofit2:retrofit:3.0.0
  com.squareup.retrofit2:converter-gson:3.0.0
  com.google.android.gms:play-services-location:21.4.0
  org.osmdroid:osmdroid-android:6.1.20
  androidx.work:work-runtime-ktx:2.11.2
  androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1
  androidx.lifecycle:lifecycle-runtime-compose:2.11.1
  org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2   (debugUnitTestRuntimeClasspath)
  ```
  `./gradlew :app:compileDebugKotlin` → không có warning `w:` nào.

- **Lệch so với plan:**
  - Alias trong `libs.versions.toml` dùng đúng tên ở bảng plan (`room-runtime`, `lifecycle-viewmodel-compose`, ...) thay vì thêm tiền tố `androidx-` như các entry cũ của file. Lý do: plan là đặc tả duy nhất của task và không task nào khác tham chiếu accessor của 11 thư viện này (đã grep `plan/`, `test/`, `Spec.md`, `PLAN.md`).
  - Không có lệch nào khác: `minSdk`/`compileSdk`/`targetSdk`/`applicationId` giữ nguyên.
- **Rủi ro còn lại:**
  - `ksp = 2.3.6` là bản thấp nhất mà plan cho phép; KSP đã có `2.3.14`. Nếu sau này AGP built-in Kotlin nâng lên và KSP báo lệch phiên bản Kotlin thì chỉ cần bump trong `[versions]` (không đổi alias).
  - `coroutines-test 1.10.2` kéo `kotlinx-coroutines-core` lên `1.10.2` **chỉ trên classpath test**; classpath app vẫn `1.9.0` (do `lifecycle 2.11.1`). Chênh lệch này vô hại cho unit test JVM nhưng cần nhớ khi viết test ở T09.
  - `secrets.properties` chỉ tồn tại trên máy này; máy khác build ra `BuildConfig.GEMINI_API_KEY = "PASTE_KEY_HERE"` và T17 sẽ không gọi được Gemini thật cho tới khi mỗi người tự điền key.
- **Planner chấm:** A:2 B:2 C:2 D:2 E:2 = **10/10 (Xuất sắc)** — xem mục `[T01-REVIEW]` bên dưới

---

## [T01-REVIEW] Planner kiểm chứng T01 + chốt thứ tự phiên 2 — DONE

- **Ngày:** 2026-11-28
- **Người làm:** Planner (kiểm chứng độc lập, không dựa vào báo cáo của worker)
- **Kết quả:** T01 **ĐẠT — 10/10**. Mọi con số worker báo đều tái lập được.
- **Bằng chứng (Planner tự chạy lại):**

  | # | Bước | Kết quả |
  | :-: | :--- | :--- |
  | 1 | `./gradlew clean :app:assembleDebug` | `BUILD SUCCESSFUL in 6s`, 39 executed, không warning `w:` |
  | 2 | `BuildConfig.GEMINI_API_KEY` | `"PASTE_KEY_HERE"` |
  | 3 | KSP vs kapt | 4 task `ksp*`, **0** task `kapt*` |
  | 4 | `git check-ignore -v` | `.gitignore:16:secrets.properties` · `.gitignore:17:.idea/` |
  | 5 | Build khi thiếu `secrets.properties` | `BUILD SUCCESSFUL` |
  | 6 | 12 dependency resolve | build thành công chứng minh |

- **Hai phép thử Planner thêm (worker chưa làm):**
  - Đặt `GEMINI_API_KEY=TEST_KEY_12345` → `BuildConfig` ra `"TEST_KEY_12345"`, Configuration Cache bị invalidate đúng (`1 actionable task: 1 executed`). Chứng minh `providers.fileContents` thực sự đọc file, không chỉ rơi vào nhánh fallback. Đã khôi phục placeholder.
  - `clean` rồi build lại từ 0 để loại trừ artifact cũ.
- **Phạm vi:** đúng 5 file (`gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `.gitignore`, `secrets.properties`). `plan/`, `test/`, `AGENT.md`, `PLAN.md`, `Spec.md` giữ nguyên mtime. Không thêm dòng Kotlin nào.
- **Quyết định của Planner — thứ tự phiên 2:**
  - Prompt của Planner ở phiên 1 ghi nhầm "Task đang mở → T02". Worker làm đúng lời và **tự gắn cảnh báo** mâu thuẫn trong `CURRENT.md` §4 + checklist §6 — hành vi đúng (escalate thay vì tự quyết).
  - Chốt: task kế tiếp là **T04**, không phải T02. T04 nằm trên đường găng `T01 → T04 → T07 → T03 → T08 → T10 → T12`; T02 chỉ cần trước T03 (Đợt D).
  - `plan/README.md` §3 **giữ nguyên**: Đợt B = `T04 → T06 → T15 → T16`.
- **Đã dọn:** xoá dòng nhiễu `ls: cannot access 'secrets.properties'` trong khối bằng chứng bước 5 của mục `[T01]` (ngoại lệ một lần của luật append-only — chỉ xoá rác, không đổi số liệu hay kết luận).
- **Rủi ro còn lại:** không có thêm. Rủi ro version trong `[T01]` vẫn giữ nguyên hiệu lực (`ksp 2.3.6` là bản thấp nhất được phép).
- **Planner chấm:** không áp dụng (Planner tự kiểm)

---

## [T04] `domain/RunGoal.kt` (OCP #3) — DONE

- **Ngày:** 2026-11-28
- **File đã tạo/sửa:**
  - `app/src/main/java/com/example/wellstride/domain/RunGoal.kt` — tạo mới, 98 dòng: `enum GoalType`, `sealed interface RunGoal` (3 hàm), `DistanceGoal` / `TimeGoal` / `PaceGoal` + 5 hằng số có tên
  - `app/src/test/java/com/example/wellstride/T04RunGoalTest.kt` — copy nguyên bản từ `test/unit/`, không sửa ký tự nào
- **Bằng chứng:**

  **1. Test T04 (22 case)**
  ```bash
  cp test/unit/T04RunGoalTest.kt app/src/test/java/com/example/wellstride/
  ./gradlew testDebugUnitTest --tests "*T04RunGoalTest*"
  ```
  ```text
  > Task :app:kspDebugKotlin
  > Task :app:compileDebugKotlin
  > Task :app:compileDebugUnitTestKotlin
  > Task :app:testDebugUnitTest

  BUILD SUCCESSFUL in 12s
  29 actionable tasks: 11 executed, 18 up-to-date
  ```
  Đếm thật từ report XML (Gradle không in số test khi pass):
  ```bash
  grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
    app/build/test-results/testDebugUnitTest/TEST-com.example.wellstride.T04RunGoalTest.xml
  ```
  ```text
  tests="22" skipped="0" failures="0" errors="0"
  ```

  **2. Build APK**
  ```bash
  ./gradlew :app:assembleDebug
  ```
  ```text
  BUILD SUCCESSFUL in 1s
  ```
  Không có dòng `w:` / `warning:` nào (grep sạch).

  **3. Test copy không bị sửa**
  ```bash
  diff test/unit/T04RunGoalTest.kt app/src/test/java/com/example/wellstride/T04RunGoalTest.kt
  ```
  ```text
  (không có output — không có khác biệt)
  ```

  **4. Phạm vi**
  ```bash
  git status --short
  ```
  ```text
  ?? app/src/main/java/com/example/wellstride/domain/
  ?? app/src/test/java/com/example/wellstride/T04RunGoalTest.kt
  ```

  **5. Không phụ thuộc Android**
  ```bash
  grep -n "import android" app/src/main/java/com/example/wellstride/domain/RunGoal.kt
  ```
  ```text
  (không có kết quả)
  ```
  Import thực tế chỉ có `java.util.Locale`, `kotlin.math.max`, `kotlin.math.min`, `kotlin.math.roundToInt`.

  **6. Regression (DoD #4)**
  ```bash
  ./gradlew testDebugUnitTest
  ```
  ```text
  BUILD SUCCESSFUL in 20s
  name="com.example.wellstride.ExampleUnitTest" tests="1" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T04RunGoalTest"  tests="22" skipped="0" failures="0" errors="0"
  ```

- **Quyết định hiện thực đáng ghi lại:**
  - `percentOf(achieved, target)` là hàm private dùng chung cho `DistanceGoal`/`TimeGoal`: `target <= 0f → 0f`, còn lại `min(100f, max(0f, achieved/target*100f))` — một chỗ duy nhất chống chia 0 và chặn biên.
  - `PaceGoal.statusText` **không** gọi `isMet` (chỉ xét `avgPace`), nên `PaceGoal(6f).statusText(50f, 16L, 5.5f) == "Đạt nhịp"` dù `isMet == false` — không bao giờ in `"Chậm hơn -30 giây/km"`.
  - `DistanceGoal.statusText` dùng `String.format(Locale.US, ...)`; `TimeGoal` dùng `roundToInt().coerceAtLeast(0)` cho phần phút còn lại.
- **Lệch so với plan:** không có. Hợp đồng API giữ nguyên 100% (không đổi tên, không thêm tham số); 98 dòng < 120 dòng; không magic number.
- **Rủi ro còn lại:**
  - `TimeGoal.statusText` làm tròn: `TimeGoal(30f).statusText(0f, 0L, null)` → `"Còn lại 30 phút"`, nhưng phần lẻ ≥ 0.5 phút sẽ làm tròn **lên** (vd còn 14.6 phút → `"Còn lại 15 phút"`). Plan cho phép cả `ceil` và `roundToInt`, test không phủ phần lẻ — nếu Planner muốn luôn làm tròn lên thì phải đổi sang `ceil` (không ảnh hưởng 22 test hiện tại).
  - `PaceGoal.progressPercent` luôn `0f` theo plan, nên UI (T12) **không** được vẽ progress bar cho mục tiêu nhịp — phải dùng `statusText`.
- **Planner chấm:** A:2 B:2 C:2 D:2 E:2 = **10/10 (Xuất sắc)** — xem mục `[T04-REVIEW]` bên dưới

---

## [T04-REVIEW] Planner kiểm chứng T04 — DONE

- **Ngày:** 2026-11-28
- **Kết quả:** T04 **ĐẠT — 10/10**. Không có báo cáo khống.
- **Bằng chứng (Planner tự chạy lại):**

  | # | Bước | Kết quả |
  | :-: | :--- | :--- |
  | 1 | `testDebugUnitTest --tests "*T04RunGoalTest*"` | `tests="22" skipped="0" failures="0" errors="0"` |
  | 2 | Toàn bộ suite (regression DoD #4) | `ExampleUnitTest` 1/1 + `T04RunGoalTest` 22/22 |
  | 3 | `:app:assembleDebug` | `BUILD SUCCESSFUL` |
  | 4 | `compileDebugKotlin --rerun-tasks` | không warning `w:` |
  | 5 | `diff` test copy | rỗng — không sửa ký tự nào |
  | 6 | Phạm vi | chỉ `?? domain/` + `?? T04RunGoalTest.kt`; `plan/`, `test/`, `AGENT.md`, `PLAN.md`, `Spec.md` mtime không đổi |
  | 7 | `grep "import android"` | không có |
  | 8 | Độ dài | 98 dòng (giới hạn 120) |

- **Ba cạm bẫy Planner cảnh báo trước đều xử lý đúng:** `String.format(Locale.US, ...)`; `PaceGoal.statusText` không gọi `isMet` (nên `statusText(50f, 16L, 5.5f)` ra `"Đạt nhịp"` dù `isMet == false`); `targetValue <= 0f` → progress `0f` và `isMet false` cho cả 3 loại.
- **Điểm cộng về chất lượng:** gom logic chống chia 0 + chặn biên vào một hàm `percentOf(achieved, target)` dùng chung, thay vì lặp `if (target <= 0f)` ở 6 chỗ. KDoc ở `PaceGoal.statusText` giải thích *vì sao* không dùng `isMet`.
- **Agent tự phát hiện một điểm Planner chưa nghĩ tới:** `TimeGoal.statusText` dùng `roundToInt()` nên phần lẻ ≥ 0.5 phút bị làm tròn **lên** (còn 14.6 phút → hiện "Còn lại 15 phút"). Plan cho phép cả `ceil` và `roundToInt`, test không phủ phần lẻ → không sai, nhưng nếu muốn luôn làm tròn lên thì đổi sang `ceil`.
- **Planner đã làm nốt phần sổ sách của mình:** `plan/README.md` §1 T04 → `✅ DONE`; điền điểm vào mục `[T04]`.
- **Rủi ro còn lại:** `PaceGoal.progressPercent` luôn `0f` theo plan → T12 **không** được vẽ progress bar cho mục tiêu nhịp, phải dùng `statusText`.
- **Planner chấm:** không áp dụng (Planner tự kiểm)

---

## [T06] `domain/RunCalculator.kt` (hàm thuần, primitive) — DONE

- **Ngày:** 2026-11-28
- **File đã tạo/sửa:**
  - `app/src/main/java/com/example/wellstride/domain/RunCalculator.kt` — tạo mới, 180 dòng: `object RunCalculator` với 19 hằng số theo hợp đồng + 15 hằng số nội bộ có tên (bán kính Trái Đất, ms/ngày, bảng MET, ngưỡng tốc độ), 16 hàm thuần
  - `app/src/test/java/com/example/wellstride/T06RunCalculatorTest.kt` — copy nguyên bản từ `test/unit/`, không sửa ký tự nào
- **Bằng chứng:**

  **1. Test T06 (40 case)**
  ```bash
  cp test/unit/T06RunCalculatorTest.kt app/src/test/java/com/example/wellstride/
  ./gradlew testDebugUnitTest --tests "*T06RunCalculatorTest*"
  ```
  ```text
  BUILD SUCCESSFUL in 12s
  ```
  ```bash
  grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
    app/build/test-results/testDebugUnitTest/TEST-com.example.wellstride.T06RunCalculatorTest.xml
  ```
  ```text
  tests="40" skipped="0" failures="0" errors="0"
  ```

  **2. Toàn suite 63 test (xoá report cũ rồi chạy lại để chắc chắn sinh mới)**
  ```bash
  rm -rf app/build/test-results/testDebugUnitTest
  ./gradlew testDebugUnitTest
  ```
  ```text
  BUILD SUCCESSFUL in 2s
  name="com.example.wellstride.ExampleUnitTest"    tests="1"  skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T04RunGoalTest"     tests="22" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T06RunCalculatorTest" tests="40" skipped="0" failures="0" errors="0"
  ```
  Tổng 63/63 xanh.

  **3. Build APK**
  ```bash
  ./gradlew :app:assembleDebug
  ```
  ```text
  BUILD SUCCESSFUL in 4s
  ```
  grep `^w:` / `warning:` sạch — không warning mới.

  **4. Test copy không bị sửa**
  ```bash
  diff test/unit/T06RunCalculatorTest.kt app/src/test/java/com/example/wellstride/T06RunCalculatorTest.kt
  ```
  ```text
  (không có output — không có khác biệt)
  ```

  **5. Phạm vi**
  ```bash
  git status --short
  ```
  ```text
  ?? app/src/main/java/com/example/wellstride/domain/
  ?? app/src/test/java/com/example/wellstride/T06RunCalculatorTest.kt
  ```
  (`M CURRENT.md`, `M evident.md`, `M plan/README.md` là của phiên ghi sổ này và của Planner — `plan/README.md` Planner tự sửa, worker không đụng.)

  **6. Không phụ thuộc Android**
  ```bash
  grep -n "import android" app/src/main/java/com/example/wellstride/domain/RunCalculator.kt
  ```
  ```text
  (không có kết quả)
  ```
  Import thực tế: `kotlin.math.{asin, cos, min, sin, sqrt}`.

- **7 cạm bẫy của plan đã xử lý:**
  1. `EARTH_RADIUS_METERS = 6_371_000.0` (không phải 6_378_137) → `haversineMeters(0,0,1,0) = 111_194.9` m, test ±50 m pass.
  2. `metForSpeed` dùng `when` với `<` thuần, không `<=` → biên rơi vào nhóm TRÊN: `4.0→3.8`, `6.0→6.0`, `8.0→8.8`, `10.0→10.2`, `11.5→11.5`.
  3. `isPointAcceptable` chỉ kiểm vận tốc khi `deltaMillis > 0L` → `(10f, 500.0, 0L) == true`, không chia 0 ra Infinity.
  4. `gpsDeltaMetersOrZero` có tham số tên `hasRecentStep` trùng tên hàm `hasRecentStep(...)`; trả `0.0` khi `isRecoveringFromFallback || !hasRecentStep || !isPointAcceptable(...)` → `scenario_gpsLost15sThenRecovered` ra đúng `118.0` (không phải 158.0).
  5. `isCooldownElapsed` giữ tham số mặc định `cooldownMillis: Long = COOLDOWN_SECONDS * MILLIS_PER_SECOND_LONG` (= 180_000L) → `T14CoachPolicyTest` gọi 2 tham số vẫn biên dịch.
  6. `isReminderDue` thuần: mọi mốc thời gian qua tham số, không `System.currentTimeMillis()`, không `Calendar`, không `SharedPreferences`; `MILLIS_PER_DAY = 86_400_000L` là hằng số.
  7. Không hàm nào trả Infinity/NaN: `averagePaceMinPerKm(0f, 0L) == null`, `currentPaceMinPerKm` trả `null` khi `windowMeters < 5.0` hoặc `windowMillis <= 0`.
- **Lệch so với plan:** không có. Hợp đồng API khớp 100% (19 hằng số + 16 hàm, đúng tên/kiểu/thứ tự tham số, kể cả 2 tham số mặc định). Không magic number trong thân hàm — mọi ngưỡng đều có tên.
- **Rủi ro còn lại:**
  - `MIN_DISTANCE_FOR_DISCARD = 50f`, `PACE_WINDOW_MILLIS = 10_000L`, `SLOW_DURATION_SECONDS = 30L`, `PACE_GOAL_MIN_DISTANCE = 100f` đã khai báo theo hợp đồng nhưng **chưa hàm nào trong T06 dùng** — chúng sẽ được `TrackingService` (T08) / `CoachPolicy` (T14) dùng. Nếu T08/T14 không dùng, đó là hằng số chết cần Planner xem lại.
  - `currentPaceMinPerKm` không chặn `windowMeters` phi lý (vd 1e9 m trong 1 ms) — plan không yêu cầu, nhưng T12 hiển thị trực tiếp nên nếu nguồn GPS hỏng có thể ra pace rất nhỏ.
- **Planner chấm:** A:2 B:2 C:2 D:2 E:2 = **10/10 (Xuất sắc)** — xem mục `[T06-REVIEW]` bên dưới

---

## [T06-REVIEW] Planner kiểm chứng T06 — DONE

- **Ngày:** 2026-11-28
- **Kết quả:** T06 **ĐẠT — 10/10**.
- **Bằng chứng (Planner tự chạy lại):**

  | # | Bước | Kết quả |
  | :-: | :--- | :--- |
  | 1 | `testDebugUnitTest --tests "*T06RunCalculatorTest*"` | `tests="40" skipped="0" failures="0" errors="0"` |
  | 2 | Toàn bộ suite | `ExampleUnitTest` 1 + `T04RunGoalTest` 22 + `T06RunCalculatorTest` 40 = **63/63** |
  | 3 | `:app:assembleDebug` | `BUILD SUCCESSFUL` |
  | 4 | `compileDebugKotlin --rerun-tasks` | không warning `w:` |
  | 5 | `diff` test copy | rỗng |
  | 6 | `grep "import android"` | không có; chỉ `kotlin.math.{asin,cos,min,sin,sqrt}` |
  | 7 | `RunGoal.kt` mtime | 11:21 — không bị sửa |
  | 8 | Độ dài | 180 dòng |

- **Đối chiếu hợp đồng bằng `comm` (không đếm bằng mắt):** 18 hằng số public của implementation **trùng khít** danh sách trong `plan/t06-run-calculator.md` — `comm -23` (thiếu) rỗng, `comm -13` (thừa) rỗng. 16 hàm đúng tên/kiểu/thứ tự tham số, giữ đủ 2 tham số mặc định (`cooldownMillis`, `isDemoBypassQuietHours`).
- **7 cạm bẫy Planner cảnh báo trước đều xử lý đúng**, kiểm bằng code chứ không chỉ bằng test xanh: `EARTH_RADIUS_METERS = 6_371_000.0`; `metForSpeed` dùng `when` với `<` thuần; `isPointAcceptable` chỉ kiểm vận tốc khi `deltaMillis > 0L`; `gpsDeltaMetersOrZero` gọi `isPointAcceptable(...)` đủ 3 điều kiện; `isCooldownElapsed` giữ default; `isReminderDue` thuần; `averagePaceMinPerKm(0f, 0L) == null`.
- **Rủi ro agent tự nêu — Planner xác nhận đúng:** 4 hằng số (`MIN_DISTANCE_FOR_DISCARD`, `PACE_WINDOW_MILLIS`, `SLOW_DURATION_SECONDS`, `PACE_GOAL_MIN_DISTANCE`) chưa hàm nào trong T06 dùng; chúng thuộc hợp đồng và sẽ được T08/T14 dùng. Nếu tới T20 mà vẫn chưa ai dùng thì đó là hằng số chết, Planner sẽ xử lý.
- **Một lỗi nhỏ trong sổ (không ảnh hưởng kết luận):** mục `[T06]` ghi *"19 hằng số theo hợp đồng + 15 hằng số nội bộ"*; số đúng là **18 public + 21 private** (kiểm bằng `grep -c`). Số hàm 16 là đúng. Ghi lại ở đây thay vì sửa mục cũ để giữ luật append-only.
- **Planner đã làm nốt sổ sách của mình:** `plan/README.md` §1 T01 → `✅ DONE` (bị bỏ sót từ phiên 1) và T06 → `✅ DONE`; điền điểm vào mục `[T06]`.
- **Planner chấm:** không áp dụng (Planner tự kiểm)

---

## [T15] `CoachFeedback` + `GeminiApiService` — DONE

- **Ngày:** 2026-11-28
- **File đã tạo/sửa:**
  - `app/src/main/java/com/example/wellstride/data/CoachFeedback.kt` — tạo mới: `data class CoachFeedback` (7 trường) + `object CoachFeedbackParser` (`parse` trả `null` thay vì ném, `fallbackJson` roundtrip)
  - `app/src/main/java/com/example/wellstride/data/GeminiApiService.kt` — tạo mới: `interface GeminiApiService`, `internal interface GeminiRestApi` (`@Body RequestBody` → `ResponseBody`), `class RetrofitGeminiApiService` (OkHttp 15s, envelope `systemInstruction` + `contents` + `generationConfig`/`responseSchema`)
  - `app/src/test/java/com/example/wellstride/T15CoachFeedbackJsonTest.kt` — copy nguyên bản từ `test/unit/`, không sửa ký tự nào
- **Bằng chứng:**

  **1. Test T15 (13 case)**
  ```bash
  cp test/unit/T15CoachFeedbackJsonTest.kt app/src/test/java/com/example/wellstride/
  ./gradlew testDebugUnitTest --tests "*T15CoachFeedbackJsonTest*"
  ```
  ```text
  BUILD SUCCESSFUL in 18s
  ```
  ```bash
  grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
    app/build/test-results/testDebugUnitTest/TEST-com.example.wellstride.T15CoachFeedbackJsonTest.xml
  ```
  ```text
  tests="13" skipped="0" failures="0" errors="0"
  ```

  **2. Toàn suite 76 test (xoá report cũ rồi chạy lại)**
  ```bash
  rm -rf app/build/test-results/testDebugUnitTest
  ./gradlew testDebugUnitTest
  ```
  ```text
  BUILD SUCCESSFUL in 2s
  name="com.example.wellstride.ExampleUnitTest"          tests="1"  skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T04RunGoalTest"           tests="22" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T06RunCalculatorTest"     tests="40" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T15CoachFeedbackJsonTest" tests="13" skipped="0" failures="0" errors="0"
  ```
  Tổng 76/76 xanh — T04/T06 không bị làm đỏ.

  **3. Build + không warning**
  ```bash
  ./gradlew :app:assembleDebug
  ./gradlew :app:compileDebugKotlin --rerun-tasks
  ```
  ```text
  BUILD SUCCESSFUL in 3s
  BUILD SUCCESSFUL in 14s
  ```
  grep `^w:` / `warning:` / `^e:` đều sạch ở cả hai lệnh.

  **4. Không hardcode key**
  ```bash
  grep -r "AIza" app/src/
  ```
  ```text
  (rỗng — không có kết quả)
  ```

  **5. Test copy không bị sửa**
  ```bash
  diff test/unit/T15CoachFeedbackJsonTest.kt app/src/test/java/com/example/wellstride/T15CoachFeedbackJsonTest.kt
  ```
  ```text
  (không có output — không có khác biệt)
  ```

  **6. Phạm vi**
  ```bash
  git status --short
  ```
  ```text
  ?? app/src/main/java/com/example/wellstride/data/
  ?? app/src/test/java/com/example/wellstride/T15CoachFeedbackJsonTest.kt
  ```

- **10 cạm bẫy đã xử lý:**
  1. **Gson bỏ qua null-safety:** không dùng `gson.fromJson(str, CoachFeedback::class.java)`. `parse` đọc `JsonParser.parseString` → `isJsonObject` → validate tường minh đủ 7 trường (tồn tại + `isJsonPrimitive` + đúng kiểu + `String` không blank). `"{}"` → `null`.
  2. **`JsonParser.parseString("")` trả `JsonNull` không ném:** kiểm `isJsonObject` trước khi `asJsonObject`, toàn bộ thân `parse` bọc `runCatching`. `""` → `null`.
  3. **Retrofit không dùng `GsonConverterFactory`:** `GeminiRestApi.generateContent(@Body body: RequestBody): Response<ResponseBody>`, body dựng bằng `requestJson.toRequestBody("application/json".toMediaType())` → không bị escape `\"...\"`.
  4. **`nextGoalType`:** `GoalType.entries.firstOrNull { it.name == s }`, không `valueOf` → `"FOO"` cho `null` chứ không ném.
  5. **`fallbackJson`:** dựng `JsonObject` bằng `addProperty` rồi `.toString()`; `nextGoalValue` truyền thẳng `Float` (overload `Number`), không ép `Double`. Object trần 7 trường → roundtrip bằng `data class` equality pass.
  6. **Envelope:** chỉ bóc khi `root.has("candidates")`. `{"candidates":[]}` và `{"candidates":[{"content":{"parts":[]}}]}` trả `null` ngay trong `extractPayload`, không rơi xuống nhánh parse-thẳng.
  7. **Clamp score:** `score.coerceIn(1, 10)` **sau** khi parse → `0→1`, `99→10`.
  8. **Không thêm dependency:** dùng `okhttp3` 4.12.0 + Gson 2.13.1 vốn đã resolve qua Retrofit 3.0.0. `gradle/libs.versions.toml` không đổi.
  9. **Endpoint/Base URL/header:** `https://generativelanguage.googleapis.com/` + `v1beta/models/gemini-3.5-flash-lite:generateContent` + header `x-goog-api-key`, giữ đúng chuỗi plan yêu cầu.
  10. **Không log key, không gọi mạng trong test:** test chỉ chạm `CoachFeedbackParser`; key chỉ đọc từ `BuildConfig.GEMINI_API_KEY` và truyền vào header, không `Log`.
- **Lệch so với plan:** không có. Hợp đồng API khớp 100% (`CoachFeedback` 7 trường đúng thứ tự/kiểu; `GeminiApiService.generateFeedback(requestJson: String): String`; `RetrofitGeminiApiService(apiKey: String = BuildConfig.GEMINI_API_KEY)`; `CoachFeedbackParser.parse/fallbackJson`). Thêm `internal interface GeminiRestApi` là chi tiết nội bộ của impl, không đổi hợp đồng.
- **Rủi ro còn lại:**
  - `RetrofitGeminiApiService` **chưa được chạy thật** (không test nào chạm mạng) — envelope `systemInstruction`/`responseSchema` mới chỉ đúng theo Spec §11.1/§11.2 bằng đọc code. Lần chạy thật đầu tiên (T17) cần kiểm HTTP 200 + parse ra `CoachFeedback`.
  - `generateFeedback` ném `IllegalStateException` khi Gemini trả body rỗng/HTTP lỗi; đúng ý đồ `SafeAiCoachProvider` (T16) nhưng hiện chưa có test phủ nhánh này.
  - `goalTypeNames` trong schema lấy từ `GoalType.entries` — nếu sau này thêm loại mục tiêu mới, schema tự mở rộng nhưng `CoachFeedbackParser` vẫn map được; không cần sửa tay.
- **Planner chấm:** A:2 B:2 C:2 D:2 E:2 = **10/10 (Xuất sắc)** — xem mục `[T15-REVIEW]` bên dưới

---

## [T15-REVIEW] Planner kiểm chứng T15 — DONE

- **Ngày:** 2026-11-28
- **Kết quả:** T15 **ĐẠT — 10/10 (Xuất sắc)**.
- **Bằng chứng (Planner tự chạy lại, không dùng số của worker):**

  | # | Bước | Kết quả |
  | :-: | :--- | :--- |
  | 1 | `testDebugUnitTest --tests "*T15CoachFeedbackJsonTest*"` | `tests="13" skipped="0" failures="0" errors="0"` |
  | 2 | Toàn bộ suite | 1 + 22 + 40 + 13 = **76/76**, 0 skip |
  | 3 | `:app:assembleDebug` | `BUILD SUCCESSFUL` |
  | 4 | `compileDebugKotlin --rerun-tasks` | không dòng `w:`/`warning:` nào |
  | 5 | `diff` test copy (bỏ CRLF) | rỗng — **13 test không bị sửa một ký tự** |
  | 6 | `grep -r "AIza" app/src/` | rỗng |
  | 7 | mtime `RunGoal.kt` / `RunCalculator.kt` / test T04 / test T06 | 11:21 / 11:41 / 11:21 / 11:41 — **không bị đụng** |
  | 8 | `git show --stat HEAD` | đúng 2 file nguồn mới + 1 test + `CURRENT.md` + `evident.md` |
  | 9 | Kích thước | `CoachFeedback.kt` 111 dòng, `GeminiApiService.kt` 168 dòng |

- **Đối chiếu hợp đồng API (đọc code, không chỉ nhìn test xanh):** `CoachFeedback` đúng 7 trường, đúng thứ tự, đúng kiểu (`Int`, 4×`String`, `GoalType`, `Float`). `GeminiApiService.generateFeedback(requestJson: String): String` đúng chữ ký. `RetrofitGeminiApiService(apiKey: String = BuildConfig.GEMINI_API_KEY)` đúng default param. `CoachFeedbackParser.parse(raw): CoachFeedback?` + `fallbackJson(feedback): String` đúng. Thêm `internal interface GeminiRestApi` — chi tiết nội bộ, không đổi hợp đồng.
- **Kiểm chứng cạm bẫy #1 và #3 bằng grep, không bằng niềm tin:** `grep -n "GsonConverterFactory\|fromJson"` chỉ khớp **2 dòng comment** (giải thích tại sao KHÔNG dùng) — không có lời gọi thật. `addConverterFactory` không xuất hiện trong code. `@Body body: RequestBody` + `Response<ResponseBody>` có thật. `GoalType.valueOf` không xuất hiện. `TIMEOUT_SECONDS = 15L` đúng.
- **Đối chiếu Spec §11 tự động (không đọc mắt):** ghép các literal của `SYSTEM_INSTRUCTION` rồi so chuỗi với dòng `>` của Spec §11.1 → **bằng nhau tuyệt đối, 367/367 ký tự**, kể cả dấu `—` và dấu chấm cuối. `responseSchema` có đúng **7 property**, `required` đúng **7 phần tử**, hai danh sách khớp nhau; `nextGoalType` có `enum` sinh từ `GoalType.entries.map { it.name }` (tự mở rộng nếu thêm loại mục tiêu).
- **10 cạm bẫy Planner cảnh báo trước đều xử lý đúng**, đáng chú ý: `parse` bọc `runCatching` **toàn thân** và kiểm `isJsonObject` trước `asJsonObject` (nên `""` → `JsonNull` → `null`, không ném); `extractPayload` trả `null` ngay trong nhánh envelope khi `candidates`/`parts` rỗng, không rơi xuống nhánh parse-thẳng; `stringOrNull` có thêm `takeIf { it.isNotBlank() }` (chặt hơn plan yêu cầu); `fallbackJson` dựng `JsonObject` bằng `addProperty` nên Gson tự escape, `nextGoalValue` truyền thẳng `Float` qua overload `Number` — không ép `Double`.
- **Phát hiện của Planner (không phải lỗi của T15):** `AndroidManifest.xml` hiện **không có** `<uses-permission>` nào, kể cả `INTERNET`. Quyền này thuộc **T02** (Đợt D), nên code T15 biên dịch và test xanh nhưng **chưa gọi được Gemini thật** cho tới khi T02 xong. Đã kiểm thứ tự đợt: T17 (chạy thật đầu tiên) ở Đợt F, sau Đợt D → **không cần đổi thứ tự**, nhưng Planner ghi lại để không ai hoảng khi test tay ở T16 thấy `SecurityException`.
- **Nit (không trừ điểm):** `generateFeedback` ném `IllegalStateException("... HTTP ${response.code()}")` khi `body()` null, nhưng bỏ qua `response.errorBody()` — message lỗi của Gemini (thường nói rõ field nào sai schema) bị mất, khó debug ở T17. Hợp đồng plan không bắt buộc, nên chỉ ghi nhận.
- **Sổ sách:** worker ghi `[T15]` đủ 6 khối bằng chứng (có cả lệnh `rm -rf app/build/test-results` trước khi đếm lại — đúng cách, tránh đọc report cũ), tự nêu 3 rủi ro, không báo cáo khống. Planner đã cập nhật `plan/README.md` T15 → `✅ DONE` và điền điểm vào `[T15]`.
- **Planner chấm:** không áp dụng (Planner tự kiểm)

---

## [T16] `data/AiCoachProvider.kt` (OCP #2) — DONE

- **Ngày:** 2026-11-28
- **File đã tạo/sửa:**
  - `app/src/main/java/com/example/wellstride/data/AiCoachProvider.kt` — tạo mới, 1 file chứa đủ 5 khai báo: `data class CoachInput` (7 trường), `interface AiCoachProvider`, `GeminiCoachProvider`, `OfflineRuleCoachProvider`, `SafeAiCoachProvider` + 20 hằng số có tên
  - `app/src/test/java/com/example/wellstride/T16AiCoachProviderTest.kt` — copy nguyên bản từ `test/unit/`, không sửa ký tự nào
- **Bằng chứng:**

  **1. Test T16 (18 case)**
  ```bash
  cp test/unit/T16AiCoachProviderTest.kt app/src/test/java/com/example/wellstride/
  ./gradlew testDebugUnitTest --tests "*T16AiCoachProviderTest*"
  ```
  ```text
  BUILD SUCCESSFUL in 12s
  ```
  ```bash
  grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
    app/build/test-results/testDebugUnitTest/TEST-com.example.wellstride.T16AiCoachProviderTest.xml
  ```
  ```text
  tests="18" skipped="0" failures="0" errors="0"
  ```

  **2. Toàn suite 94 test (xoá report cũ rồi chạy lại)**
  ```bash
  rm -rf app/build/test-results/testDebugUnitTest
  ./gradlew testDebugUnitTest
  ```
  ```text
  BUILD SUCCESSFUL in 15s
  name="com.example.wellstride.ExampleUnitTest"          tests="1"  skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T04RunGoalTest"           tests="22" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T06RunCalculatorTest"     tests="40" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T15CoachFeedbackJsonTest" tests="13" skipped="0" failures="0" errors="0"
  name="com.example.wellstride.T16AiCoachProviderTest"   tests="18" skipped="0" failures="0" errors="0"
  TỔNG: 94 test · 0 failures · 0 errors
  ```
  T04/T06/T15 không bị làm đỏ.

  **3. Build + không warning**
  ```bash
  ./gradlew :app:compileDebugKotlin --rerun-tasks
  ./gradlew :app:assembleDebug
  ```
  ```text
  BUILD SUCCESSFUL in 8s
  BUILD SUCCESSFUL in 3s
  ```
  grep `^w:` / `warning:` / `^e:` đều sạch ở cả hai lệnh.

  **4. Test copy không bị sửa**
  ```bash
  diff test/unit/T16AiCoachProviderTest.kt app/src/test/java/com/example/wellstride/T16AiCoachProviderTest.kt
  ```
  ```text
  (không có output — không có khác biệt)
  ```

  **5. Phạm vi**
  ```bash
  git status --short
  ```
  ```text
  ?? app/src/main/java/com/example/wellstride/data/AiCoachProvider.kt
  ?? app/src/test/java/com/example/wellstride/T16AiCoachProviderTest.kt
  ```

- **11 cạm bẫy đã xử lý:**
  1. **Bắt `Throwable`, không `Exception`:** `SafeAiCoachProvider` dùng đúng 1 dòng `runCatching { primary.evaluate(input) }.getOrElse { fallback.evaluate(input) }` → `safe_fallsBackWhenPrimaryThrowsRuntimeError` (ném `OutOfMemoryError`) pass.
  2. **`runCatching`/`getOrElse` là inline** nên gọi suspend bên trong được; không bọc trong hàm non-inline tự viết → không có lỗi "Suspension functions can be called only within coroutine body".
  3. **Thứ tự 7 tham số `CoachInput`** giữ đúng plan (`distanceMeters, durationSeconds, averagePaceMinPerKm, calories, goalType, goalTarget, isGoalMet`) — test khởi tạo bằng tham số vị trí.
  4. **`GeminiCoachProvider` ném `IllegalStateException("parse failed")`** khi `parse` trả `null` → `safe_fallsBackToRuleWhenGeminiReturnsBrokenJson` rơi về rule, `score = 9`.
  5. **Làm tròn `nextGoalValue`:** `(raw * 10f).roundToInt() / 10f` → `5f * 1.10f = 5.5000001` thành `5.5f` chính xác; `goalTarget = 0f` → `0f`, không `NaN`.
  6. **`summary` dùng `String.format(Locale.US, …)`** → không phụ thuộc locale vi-VN của máy (nếu thiếu `Locale` sẽ ra `"1,0 km"`).
  7. **`recoveryTip` ngưỡng `calories >= 300`** (không phải `> 300`).
  8. **`score` vẫn `coerceIn(1, 10)`** dù công thức max chỉ ra 9.
  9. **`GeminiCoachProvider` chỉ đóng gói 7 trường số liệu** thành JSON gọn (`JsonObject` + `addProperty`, `averagePaceMinPerKm` null → `JsonNull`); **không** bọc `systemInstruction`/`generationConfig`, không gọi Retrofit.
  10. **`OfflineRuleCoachProvider` thuần:** không random, không `System.currentTimeMillis()` → `rule_isDeterministic` so 2 lần gọi bằng data-class equality pass.
  11. **Không sửa** `CoachFeedback.kt`, `GeminiApiService.kt`, `T15CoachFeedbackJsonTest.kt`, file T04/T06; **không thêm dependency** (`coroutines-test` đã có từ T01).
- **Lệch so với plan:** không có. Hợp đồng API khớp 100% (`CoachInput` 7 trường đúng thứ tự/kiểu; `AiCoachProvider.evaluate(input): CoachFeedback`; 3 class đúng tên + đúng tham số constructor). Bảng công thức `OfflineRuleCoachProvider` khớp từng dòng.
- **Rủi ro còn lại:**
  - `GeminiCoachProvider` chỉ được test bằng fake `GeminiApiService`; chuỗi JSON 7 trường gửi lên Gemini thật chưa được kiểm (sẽ lộ ở T17 khi chạy end-to-end).
  - `nextGoalValue` làm tròn bằng `roundToInt()` nên giá trị rất lớn (vượt `Int.MAX_VALUE/10`) sẽ bị saturate — không thực tế với mục tiêu chạy bộ, nhưng là giới hạn kỹ thuật của cách làm tròn.
  - `summary` dùng `%.1f` km và `%d` phút (giây bị cắt phần lẻ) — plan không quy định chi tiết định dạng, test chỉ kiểm `isNotBlank()`.
- **Planner chấm:** A:2 B:2 C:2 D:2 E:2 = **10/10 (Xuất sắc)** — xem mục `[T16-REVIEW]` bên dưới

---

## [T16-REVIEW] Planner kiểm chứng T16 — DONE

- **Ngày:** 2026-11-28
- **Kết quả:** T16 **ĐẠT — 10/10 (Xuất sắc)**. Hết Đợt B (4/4 task).
- **Bằng chứng (Planner tự chạy lại, xoá report cũ trước khi đếm):**

  | # | Bước | Kết quả |
  | :-: | :--- | :--- |
  | 1 | `rm -rf test-results` + `testDebugUnitTest` | 1 + 22 + 40 + 13 + **18** = **94/94**, 0 skip |
  | 2 | `:app:assembleDebug` | `BUILD SUCCESSFUL` |
  | 3 | `compileDebugKotlin --rerun-tasks` | không dòng `w:`/`warning:` |
  | 4 | `diff` test copy (bỏ CRLF) | rỗng — **18 test nguyên bản** |
  | 5 | mtime `CoachFeedback.kt` / `GeminiApiService.kt` / test T15 / `RunGoal.kt` / `RunCalculator.kt` | 12:08 / 12:08 / 12:09 / 11:21 / 11:41 — **không bị đụng** |
  | 6 | `git status --short` | đúng 2 file mới (`.kt` nguồn + test), không file thừa |
  | 7 | Kích thước | 131 dòng, 25 hằng số có tên, 7 `fun` (1 interface + 6 impl) |

- **Đối chiếu bảng công thức `OfflineRuleCoachProvider` từng dòng** (đọc code, không chỉ nhìn test xanh): `BASE_SCORE 6` + `GOAL_MET_BONUS 2` + `FAST_PACE_BONUS 1`; `FAST_PACE_THRESHOLD_MIN_PER_KM = 6.5f` dùng `<=` (test biên `pace = 6.0` và `7.0` đều đúng phía); `coerceIn(1, 10)`; `nextGoalType = input.goalType`; `NEXT_GOAL_MULTIPLIER = 1.10f`; `HIGH_CALORIES_THRESHOLD = 300` dùng `>=`; 4 chuỗi `strength`/`improvement`/`recoveryTip` khớp **nguyên văn** bảng plan; `summary` đúng mẫu `"Bạn đã hoàn thành %.1f km trong %d phút."`.
- **Kiểm chứng cạm bẫy #1 và #5 bằng grep, không bằng niềm tin:** `grep -c "catch (e: Exception)"` = **0** (nên `OutOfMemoryError` vẫn rơi vào fallback); `SafeAiCoachProvider.evaluate` đúng **1 dòng** `runCatching { … }.getOrElse { … }`; `grep -c "Random"` = 0 và `grep -c "currentTimeMillis"` = 0 (deterministic thật, không phải may mắn); `grep -c "Locale.US"` = 1 (đúng chỗ `buildSummary`); `GeminiCoachProvider` ném `IllegalStateException("parse failed")` khi `parse` trả `null` — đây là điều kiện để test `safe_fallsBackToRuleWhenGeminiReturnsBrokenJson` xanh.
- **Agent phát hiện đúng một lỗi của Planner:** prompt T16 của tôi có dòng *"Commit `feat: T16`"*, trái với `AGENT.md:149` — *"Không commit, không push, không tag. Git chỉ để Planner làm."* Agent đã **không** commit và báo lại thay vì làm theo prompt sai. Planner ghi nhận và đã tự commit. Đây là hành vi đúng, không phải lệch plan.
- **Đính chính số liệu trong mục `[T16]`:** agent ghi *"20 hằng số có tên"*; `grep -c "^private const val"` cho **25**. Số hàm 7 là đúng. Ghi ở đây thay vì sửa mục cũ (luật append-only).
- **Quan sát của Planner (không trừ điểm — plan quy định vậy):** việc làm tròn 1 chữ số được áp cho **cả hai nhánh**, kể cả nhánh `isGoalMet = false` (trả về `goalTarget`). Với `goalTarget` có hơn 1 chữ số thập phân — ví dụ pace goal `6.25` — `nextGoalValue` sẽ thành `6.3` dù người dùng **không** đạt mục tiêu. Test hiện chỉ dùng `5f` và `0f` nên không lộ. Đúng chữ plan, nhưng T17/T18 khi hiển thị mục tiêu gợi ý cần biết để không ngạc nhiên.
- **Rủi ro agent tự nêu — Planner xác nhận đúng cả 3:** (a) `GeminiCoachProvider` mới test bằng fake `GeminiApiService`, chuỗi JSON 7 trường gửi Gemini thật chưa kiểm — sẽ lộ ở T17; (b) `roundToInt()` saturate thật nếu `goalTarget > Int.MAX_VALUE / 10` — với mục tiêu chạy bộ (0.1–100) không thể xảy ra, coi như không có rủi ro thực tế; (c) `summary` cắt phần lẻ của giây (`630s` → `10 phút`) — plan không quy định định dạng, chấp nhận.
- **Sổ sách:** `[T16]` có đủ 5 khối bằng chứng + 11 cạm bẫy + 3 rủi ro + mục "lệch so với plan". Planner đã cập nhật `plan/README.md` T16 → `✅ DONE` và điền điểm.
- **Planner chấm:** không áp dụng (Planner tự kiểm)

---

## [T05] Room + `RunRepository` (OCP #4) + `UserPrefs` — DONE

- **Ngày:** 2026-11-28
- **File đã tạo/sửa** (5 file, tất cả trong `app/src/main/java/com/example/wellstride/data/`):
  - `RunSession.kt` (26 dòng) — `@Entity(tableName = "run_sessions")`, 14 cột, `avgPace: Float` không nullable
  - `RunDao.kt` (30 dòng) — 6 hàm: `insert` / `update` / `delete` / `observeAll` / `getLatest` / `getSince`
  - `AppDatabase.kt` (30 dòng) — `@Database(version = 1, exportSchema = false)`, singleton `@Volatile` + `synchronized`, `fallbackToDestructiveMigration(dropAllTables = true)`
  - `RunRepository.kt` (45 dòng) — `data class WeekSummary`, `interface RunRepository`, `LocalRunRepository` (map `getSince` → `WeekSummary`)
  - `UserPrefs.kt` (47 dòng) — `interface UserPrefs` + `SharedPrefsUserPrefs` (dùng `applicationContext`)
  - Tổng 8 hằng số có tên (`WEEK_WINDOW_MILLIS`, `METERS_PER_KM`, `DB_NAME`, `PREFS_NAME`, `KEY_WEIGHT_KG`, `KEY_LAST_NOTIFIED`, `DEFAULT_WEIGHT_KG`, `NO_NOTIFICATION`)
- **Bằng chứng:**

  **1. KSP sinh code DAO không lỗi**
  ```bash
  ./gradlew :app:compileDebugKotlin
  find app/build/generated/ksp -name "RunDao_Impl*" -o -name "*AppDatabase_Impl*" | head
  ```
  ```text
  BUILD SUCCESSFUL in 7s
  app/build/generated/ksp/debug/kotlin/com/example/wellstride/data/AppDatabase_Impl.kt
  app/build/generated/ksp/debug/kotlin/com/example/wellstride/data/RunDao_Impl.kt
  ```

  **2. Schema đúng 14 cột**
  ```bash
  grep -rn "CREATE TABLE IF NOT EXISTS" app/build/generated/ksp/ | head -1
  grep -o 'CREATE TABLE IF NOT EXISTS `run_sessions` ([^)]*)' \
    app/build/generated/ksp/debug/kotlin/com/example/wellstride/data/AppDatabase_Impl.kt \
    | grep -o '`[a-zA-Z]*`' | wc -l
  ```
  ```text
  37:  connection.execSQL("CREATE TABLE IF NOT EXISTS `run_sessions` (`id` INTEGER PRIMARY KEY
     AUTOINCREMENT NOT NULL, `dateMillis` INTEGER NOT NULL, `distanceMeters` REAL NOT NULL,
     `durationSeconds` INTEGER NOT NULL, `avgPace` REAL NOT NULL, `calories` INTEGER NOT NULL,
     `targetType` TEXT NOT NULL, `targetValue` REAL NOT NULL, `isGoalMet` INTEGER NOT NULL,
     `score` INTEGER, `aiFeedback` TEXT NOT NULL, `nextGoalType` TEXT, `nextGoalValue` REAL,
     `routePoints` TEXT)")
  14
  ```
  Đủ 14 cột: `id, dateMillis, distanceMeters, durationSeconds, avgPace, calories, targetType,
  targetValue, isGoalMet, score, aiFeedback, nextGoalType, nextGoalValue, routePoints`.
  Nullable đúng chỗ: `score`, `nextGoalType`, `nextGoalValue`, `routePoints` không có `NOT NULL`.

  **3. Build APK**
  ```bash
  ./gradlew :app:assembleDebug
  ```
  ```text
  BUILD SUCCESSFUL in 3s
  ```
  `./gradlew :app:compileDebugKotlin --rerun-tasks` → `BUILD SUCCESSFUL in 8s`, grep `^w:` / `warning:` / `^e:` **sạch** (không có warning deprecation của `fallbackToDestructiveMigration`).

  **4. Regression toàn suite**
  ```bash
  rm -rf app/build/test-results/testDebugUnitTest
  ./gradlew testDebugUnitTest
  ```
  ```text
  BUILD SUCCESSFUL in 20s
  TỔNG: 94 test · 0 failures · 0 errors
  ```
  (1 + 22 + 40 + 13 + 18 — T04/T06/T15/T16 không bị làm đỏ)

  **5. `ORDER BY` vào tận SQL sinh ra**
  ```bash
  grep -n "ORDER BY dateMillis DESC" app/build/generated/ksp/debug/kotlin/com/example/wellstride/data/RunDao_Impl.kt
  ```
  ```text
  131:    val _sql: String = "SELECT * FROM run_sessions ORDER BY dateMillis DESC, id DESC"
  209:    val _sql: String = "SELECT * FROM run_sessions ORDER BY dateMillis DESC, id DESC LIMIT 1"
  287:    val _sql: String = "SELECT * FROM run_sessions WHERE dateMillis >= ? ORDER BY dateMillis DESC"
  ```

  **6. `UserPrefs` là interface**
  ```bash
  grep -n "^interface UserPrefs" app/src/main/java/com/example/wellstride/data/UserPrefs.kt
  ```
  ```text
  10:interface UserPrefs {
  ```

  **7. Phạm vi**
  ```bash
  git status --short
  ```
  ```text
  ?? app/src/main/java/com/example/wellstride/data/AppDatabase.kt
  ?? app/src/main/java/com/example/wellstride/data/RunDao.kt
  ?? app/src/main/java/com/example/wellstride/data/RunRepository.kt
  ?? app/src/main/java/com/example/wellstride/data/RunSession.kt
  ?? app/src/main/java/com/example/wellstride/data/UserPrefs.kt
  ```

- **12 cạm bẫy đã xử lý:**
  1. `fallbackToDestructiveMigration(dropAllTables = true)` — named arg, không dùng overload không tham số (đã deprecated ở Room 2.7+); compile sạch không warning.
  2. `UserPrefs` là **interface** (ràng buộc #2), impl tách riêng `SharedPrefsUserPrefs`.
  3. `RunSession` đúng 14 cột; `avgPace: Float` **không** nullable (lưu `0f` khi không hợp lệ); `id: Int = 0`; `routePoints: String? = null`.
  4. `ORDER BY dateMillis DESC, id DESC` ở **cả** `observeAll()` và `getLatest()` — đã grep thấy trong SQL KSP sinh ra (mục 5).
  5. `getWeekSummary` dùng cửa sổ **7×24 giờ** (`WEEK_WINDOW_MILLIS = 7L * 24L * 3_600L * 1_000L`), literal `Long`; đã ghi rõ trong KDoc là không phải 7 ngày lịch.
  6. DB rỗng: `getLatest()` trả `null` (`LIMIT 1`), `getWeekSummary` dùng `sumOf` + `sessions.size` nên trả `WeekSummary(0f, 0, 0)` — không `reduce`/`first()` trên list rỗng.
  7. `lastNotifiedMillis`: `getLong(key, -1L).takeIf { it != -1L }` → `null`; setter gỡ key khi `null`.
  8. `SharedPrefsUserPrefs` dùng `context.applicationContext`; `weightKg` mặc định `60f`.
  9. `AppDatabase` đúng `@Database(entities = [RunSession::class], version = 1, exportSchema = false)`, `abstract fun runDao()`, singleton `@Volatile` + `synchronized`, file `"wellstride.db"`.
  10. `WeekSummary.totalKm = tổng distanceMeters / 1000f`, `totalCalories = tổng calories`, `sessionCount = size`.
  11. Không sửa `app/build.gradle.kts`, `gradle/libs.versions.toml`, hay file của T01/T04/T15/T16.
  12. **Không commit / push / tag / add** — theo `AGENT.md` §8 và chỉ đạo trực tiếp của Planner.
- **Lệch so với plan:**
  - `test/verify/T05-persistence.md` bước 2 viết `find … -name "*.java"` và grep chuỗi `CREATE TABLE IF NOT EXISTS run_sessions` (không backtick). Thực tế Room 2.8.5 + KSP sinh **`.kt`** và bọc tên bảng bằng backtick → hai lệnh đó trả rỗng dù schema đúng. Đã dùng lại grep có backtick + đếm cột; kết quả 14/14. Đề nghị Planner sửa verify script thành `-name "*.kt"` và pattern có backtick.
  - Không có lệch nào khác về hợp đồng API: `RunSession` 14 trường đúng thứ tự/kiểu, `WeekSummary`, `RunRepository` 6 hàm, `LocalRunRepository(dao)`, `UserPrefs` 2 property `var`, `SharedPrefsUserPrefs(context)`.
- **Rủi ro còn lại:**
  - T05 **không có unit test JVM** (Room cần Android runtime) — các hành vi `getWeekSummary` trên DB rỗng, thứ tự `id DESC` khi trùng `dateMillis`, và sentinel `-1L` của `lastNotifiedMillis` mới chỉ đúng **theo code đọc**, chưa có test chạy thật. Bước 3–4 của verify (install app, `adb shell run-as … ls databases/`) chưa chạy vì cần emulator/thiết bị.
  - `SharedPrefsUserPrefs` chưa được test (cần `Context`); T09 sẽ test `RunViewModel` qua fake `UserPrefs` nên phần impl này chỉ được kiểm khi chạy app thật.
  - `getSince` không có `id DESC` (plan chỉ yêu cầu `ORDER BY dateMillis DESC`) — không ảnh hưởng `WeekSummary` vì chỉ cộng tổng.
- **Planner chấm:** A:2 B:2 C:2 D:2 E:2 = **10/10 (Xuất sắc)** — xem mục `[T05-REVIEW]` bên dưới

---

## [T05-REVIEW] Planner kiểm chứng T05 — DONE

- **Ngày:** 2026-11-28
- **Kết quả:** T05 **ĐẠT — 10/10 (Xuất sắc)**. Task đầu tiên của Đợt C.
- **Bằng chứng (Planner tự chạy lại, không dùng số của worker):**

  | # | Bước | Kết quả |
  | :-: | :--- | :--- |
  | 1 | `compileDebugKotlin --rerun-tasks` | `BUILD SUCCESSFUL in 5s`, 8 task thực thi |
  | 2 | `compileDebugKotlin` (lần 2, đọc warning) | không dòng `w:`/`warning:` — **không có deprecation của `fallbackToDestructiveMigration`** |
  | 3 | `find app/build/generated/ksp` | thấy `AppDatabase_Impl.kt` + `RunDao_Impl.kt` |
  | 4 | `CREATE TABLE` trong `AppDatabase_Impl.kt` | đếm tay **14 cột** đúng thứ tự; `score`/`nextGoalType`/`nextGoalValue`/`routePoints` **không** có `NOT NULL` |
  | 5 | SQL trong `RunDao_Impl.kt` | `ORDER BY dateMillis DESC, id DESC` (observeAll), `… LIMIT 1` (getLatest), `WHERE dateMillis >= ?` (getSince), `DELETE FROM run_sessions WHERE id = ?` — khớp **nguyên văn** plan |
  | 6 | `:app:assembleDebug` | `BUILD SUCCESSFUL` |
  | 7 | `testDebugUnitTest` | **94/94**, 0 fail, 0 err — T04/T06/T15/T16 không bị làm đỏ |
  | 8 | mtime file cũ | `AiCoachProvider.kt` 12:18, `CoachFeedback.kt` 12:08, `GeminiApiService.kt` 12:08 — **không bị đụng** |
  | 9 | Kích thước | 5 file, tổng 178 dòng (26/30/30/45/47), 8 hằng số có tên |

- **Đối chiếu hợp đồng API từng dòng:** `RunSession` đúng 14 trường, đúng thứ tự, `id: Int = 0`, `avgPace: Float` **không** nullable, `routePoints: String? = null`; `WeekSummary(totalKm, totalCalories, sessionCount)`; `RunRepository` đúng 6 hàm; `LocalRunRepository(dao)`; `UserPrefs` là **interface** với 2 `var`; `SharedPrefsUserPrefs(context)`.
- **Kiểm chứng 12 cạm bẫy bằng code, không bằng niềm tin:** `fallbackToDestructiveMigration(dropAllTables = true)` có named arg (dòng 27); `context.applicationContext` (dòng 25); `@Volatile` + `synchronized` + double-check (dòng 16–22); `WEEK_WINDOW_MILLIS = 7L * 24L * 3_600L * 1_000L` (literal Long, không tràn Int); `getWeekSummary` dùng `sumOf` + `sessions.size` nên **không ném** trên list rỗng (đã kiểm: `sumOf` trên `List` rỗng trả `0.0`/`0`); sentinel `NO_NOTIFICATION = -1L` + `takeIf` + `editor.remove` khi set `null`.
- **Một phát hiện của worker về lỗi của Planner — đúng, Planner đã sửa:** `test/verify/T05-persistence.md` bước 2 viết `find … -name "*.java"` và grep `CREATE TABLE IF NOT EXISTS run_sessions` không backtick. Room 2.8.5 + KSP sinh **`.kt`** và bọc tên bảng bằng backtick → hai lệnh đó trả rỗng dù schema đúng 14/14. Planner đã sửa `test/verify/T05-persistence.md`: bước 2 dùng pattern có backtick + thêm lệnh đếm cột, và 3 dòng kỳ vọng `.java` → `.kt`. Đã `grep -rn '\*\.java' test/verify/` xác nhận **chỉ** file này bị, các verify khác không ảnh hưởng.
- **Rủi ro còn lại — Planner xác nhận đúng cả 3:** (a) T05 không có unit test JVM, nên `getWeekSummary` trên DB rỗng, thứ tự `id DESC` khi trùng `dateMillis`, và sentinel `-1L` mới đúng **theo code đọc**; (b) `SharedPrefsUserPrefs` chưa test (cần `Context`) — T09 sẽ test qua fake `UserPrefs`; (c) `getSince` không có `id DESC` — đúng như plan, không ảnh hưởng `WeekSummary` vì chỉ cộng tổng.
- **Ghi chú cho Planner ở phiên sau:** bước 3–4 của verify (install app, `adb shell run-as … ls databases/`) vẫn chưa chạy được vì cần emulator. Nếu tới T20 mà chưa ai chạy app thật thì đây là vùng chưa được kiểm chứng lớn nhất của dự án — Planner phải nêu rõ khi báo cáo, không được nói "DB đã chạy".
- **Planner chấm:** không áp dụng (Planner tự kiểm)
