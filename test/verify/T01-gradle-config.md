# Verify T01 — Gradle, KSP2, secrets, BuildConfig

> Task: [`plan/t01-gradle-config.md`](../../plan/t01-gradle-config.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- Đã sửa `gradle/libs.versions.toml` và `app/build.gradle.kts`
- Đã tạo `secrets.properties` ở thư mục gốc

## Các bước

```bash
# 1. Build sạch
./gradlew :app:assembleDebug

# 2. BuildConfig có sinh ra không
./gradlew :app:generateDebugBuildConfig
find app/build/generated -name "BuildConfig.java" -exec grep -n "GEMINI_API_KEY" {} \;

# 3. KSP đã chạy chưa (phải thấy task kspDebugKotlin)
./gradlew :app:tasks --all | grep -i ksp

# 4. secrets.properties và .idea/ không bị track
git status --short
git check-ignore -v secrets.properties .idea

# 5. Build không được fail khi thiếu secrets.properties
mv secrets.properties secrets.properties.bak
./gradlew :app:assembleDebug
mv secrets.properties.bak secrets.properties
```

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 1 | `BUILD SUCCESSFUL` (không lỗi KSP/built-in Kotlin hay Configuration Cache) |
| 2 | `public static final String GEMINI_API_KEY = "PASTE_KEY_HERE";` |
| 3 | Có `kspDebugKotlin` (không phải `kaptDebugKotlin`) |
| 4 | `git status` **không** liệt kê `secrets.properties` và `.idea/`; `check-ignore` in ra 2 dòng |
| 5 | Vẫn `BUILD SUCCESSFUL` (dùng giá trị mặc định) |

## Bằng chứng cần ghi vào `evident.md`

Dán dòng `BUILD SUCCESSFUL` của bước 1, output bước 2, và output bước 4.

## Fail nếu

- Xuất hiện `kaptDebugKotlin` (đang dùng KSP1/kapt thay vì KSP2)
- Bước 5 fail (build phụ thuộc file secrets cục bộ)
- `secrets.properties` hiện trong `git status`
