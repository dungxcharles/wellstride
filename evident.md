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
