# Verify T05 — Room DB + `RunRepository` + `UserPrefs`

> Task: [`plan/t05-persistence.md`](../../plan/t05-persistence.md) · Loại: **kiểm tay** (Room cần Android runtime)

## Điều kiện tiên quyết

- T01 xong (KSP + Room đã thêm)
- Đã tạo `RunSession`, `RunDao`, `AppDatabase`, `RunRepository`, `UserPrefs`

## Các bước

```bash
# 1. KSP sinh code DAO không lỗi
./gradlew :app:compileDebugKotlin
find app/build/generated/ksp -name "RunDao_Impl*" -o -name "*AppDatabase_Impl*" | head

# 2. Schema có đủ 14 cột
#    Room 2.8.5 + KSP sinh file .kt (không phải .java) và bọc tên bảng bằng backtick.
grep -o 'CREATE TABLE IF NOT EXISTS `run_sessions` ([^)]*)' \
  app/build/generated/ksp/debug/kotlin/com/example/wellstride/data/AppDatabase_Impl.kt
#    Đếm cột (kỳ vọng 14):
grep -o 'CREATE TABLE IF NOT EXISTS `run_sessions` ([^)]*)' \
  app/build/generated/ksp/debug/kotlin/com/example/wellstride/data/AppDatabase_Impl.kt \
  | grep -o '`[a-zA-Z]*`' | wc -l

# 3. Chạy app, tạo 1 bản ghi bằng tay qua Demo Mode (nếu T19 xong)
#    hoặc dùng App Inspection của Android Studio -> Databases
./gradlew :app:installDebug
adb shell am start -n com.example.wellstride/.MainActivity

# 4. Kiểm tra DB file tồn tại
adb shell run-as com.example.wellstride ls -l databases/
```

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 1 | `BUILD SUCCESSFUL`, thấy `RunDao_Impl.kt` và `AppDatabase_Impl.kt` (KSP sinh Kotlin) |
| 2 | File generated có `CREATE TABLE IF NOT EXISTS` + tên bảng bọc backtick, và đếm được **14** cột |
| 3 | App chạy, không crash |
| 4 | Thấy `wellstride.db` (hoặc tên DB bạn đặt) |

## Kiểm tra thủ công 14 cột

Mở `AppDatabase_Impl.kt` (hoặc App Inspection), xác nhận đủ:

`id`, `dateMillis`, `distanceMeters`, `durationSeconds`, `avgPace`, `calories`,
`targetType`, `targetValue`, `isGoalMet`, `score`, `aiFeedback`, `nextGoalType`,
`nextGoalValue`, `routePoints`

## Bằng chứng cần ghi vào `evident.md`

Dán output bước 1 + dòng `CREATE TABLE` ở bước 2.

## Fail nếu

- Không thấy `RunDao_Impl` (KSP chưa chạy)
- Thiếu cột nào trong 14 cột trên
- `AppDatabase` không có `exportSchema = false` hoặc thiếu `fallbackToDestructiveMigration(dropAllTables = true)`
- `RunDao.observeAll()` / `getLatest()` thiếu `ORDER BY dateMillis DESC`
- `UserPrefs` là class cụ thể chứ không phải interface (sẽ làm T09 không test được)
