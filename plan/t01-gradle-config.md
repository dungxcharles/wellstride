# T01 — Gradle, KSP2, secrets, BuildConfig

> **PLAN.md:** 1.1 · **Ngày 1 / Sáng** · **Phụ thuộc:** — · **Kiểm chứng:** [`test/verify/T01-gradle-config.md`](../test/verify/T01-gradle-config.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Dự án build được với Room, Retrofit, osmdroid, WorkManager, FusedLocation; `BuildConfig.GEMINI_API_KEY` tồn tại; key không bị git track.

## Đọc trước

- [`AGENT.md`](../AGENT.md) §8 (luật cứng về secrets)
- [`Spec.md`](../Spec.md) §3.1 (bảng dependencies)

## Việc phải làm

- [ ] `gradle/libs.versions.toml` — thêm vào `[versions]`, `[libraries]`, `[plugins]`:

| Alias | Toạ độ | Version gợi ý |
| :--- | :--- | :--- |
| `ksp` (plugin) | `com.google.devtools.ksp` | `2.3.6` (hoặc bản stable `2.3.x` mới hơn — **bắt buộc KSP 2.3.6+** cho AGP `9.5.2` built-in Kotlin; **không** dùng dạng cũ `2.2.10-2.0.x`) |
| `room-runtime` | `androidx.room:room-runtime` | `2.8.x` |
| `room-ktx` | `androidx.room:room-ktx` | cùng bản Room |
| `room-compiler` | `androidx.room:room-compiler` | cùng bản Room (dùng `ksp`) |
| `retrofit` | `com.squareup.retrofit2:retrofit` | `3.0.x` |
| `converter-gson` | `com.squareup.retrofit2:converter-gson` | cùng bản Retrofit |
| `play-services-location` | `com.google.android.gms:play-services-location` | `21.x` |
| `osmdroid` | `org.osmdroid:osmdroid-android` | `6.1.x` |
| `work-runtime-ktx` | `androidx.work:work-runtime-ktx` | `2.11.x` |
| `lifecycle-viewmodel-compose` | `androidx.lifecycle:lifecycle-viewmodel-compose` | dùng chung `version.ref = "lifecycleRuntimeKtx"` (`2.11.1`) |
| `lifecycle-runtime-compose` | `androidx.lifecycle:lifecycle-runtime-compose` | dùng chung `version.ref = "lifecycleRuntimeKtx"` (`2.11.1`) |
| `coroutines-test` (test) | `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.10.x` |

> Nếu một version không resolve được: chọn bản **stable gần nhất cùng major**, ghi lại version thực tế đã dùng vào `evident.md`. Không đổi sang thư viện khác.

- [ ] `build.gradle.kts` (thư mục gốc): thêm `alias(libs.plugins.ksp) apply false` trong `plugins { ... }`
- [ ] `app/build.gradle.kts`:
  - [ ] `plugins { alias(libs.plugins.ksp) }`
  - [ ] `buildFeatures { compose = true; buildConfig = true }`
  - [ ] `testOptions { unitTests.isReturnDefaultValues = true }`
  - [ ] `dependencies { ... }` cho toàn bộ bảng trên (`room-compiler` dùng `ksp(...)`, `coroutines-test` dùng `testImplementation(...)`)
  - [ ] Đọc `secrets.properties` ở **root project** tương thích với `org.gradle.configuration-cache=true` (trong `gradle.properties`) — gợi ý dùng `providers.fileContents(rootProject.layout.projectDirectory.file("secrets.properties")).asText.orNull` rồi parse dòng `GEMINI_API_KEY=...`, truyền vào `buildConfigField("String", "GEMINI_API_KEY", "\"$value\"")` trong `defaultConfig`
  - [ ] Nếu file `secrets.properties` không tồn tại → dùng giá trị `"PASTE_KEY_HERE"`, **không** làm build fail
- [ ] Tạo `secrets.properties` ở thư mục gốc với đúng 1 dòng: `GEMINI_API_KEY=PASTE_KEY_HERE`
- [ ] Cập nhật `.gitignore`: thêm `secrets.properties` và `.idea/` (giữ nguyên các dòng cũ; thêm `.idea/` để `git status` sạch, khớp tiêu chí T22)

## Edge case bắt buộc

- Build **không được fail** khi `secrets.properties` vắng mặt (máy CI, máy bạn cùng nhóm).
- Không hardcode key vào `.kt`, không đưa key vào `gradle.properties` (file này được track).
- KSP phải là **KSP2 (`2.3.6+`)** tương thích AGP 9 built-in Kotlin; không tắt `android.builtInKotlin=false`.
- Build phải tương thích `org.gradle.configuration-cache=true` đang bật sẵn trong `gradle.properties`.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → `BUILD SUCCESSFUL`
- [ ] `./gradlew :app:compileDebugKotlin` không warning mới
- [ ] `git status --short` **không** liệt kê `secrets.properties`
- [ ] `./gradlew :app:generateDebugBuildConfig` sinh ra `BuildConfig.GEMINI_API_KEY`

## Ghi chú cho Planner

Đây là task duy nhất được phép sửa file Gradle. Các task sau không được thêm dependency mới.
