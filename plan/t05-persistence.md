# T05 — Room + `RunRepository` (OCP #4) + `UserPrefs`

> **PLAN.md:** 1.5 · **Ngày 1 / Chiều** · **Phụ thuộc:** T01, T04 · **Kiểm chứng:** [`test/verify/T05-persistence.md`](../test/verify/T05-persistence.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

1 bảng `run_sessions` duy nhất, đủ cột kể cả `score` và cột mở rộng `routePoints`, bọc sau `interface RunRepository` để sau này đổi sang cloud mà không sửa UI.

## Đọc trước

- [`Spec.md`](../Spec.md) §6 (bảng cột)
- [`plan/t04-run-goal.md`](t04-run-goal.md) — `GoalType` dùng cho `targetType`

## Hợp đồng API (bất biến)

```kotlin
package com.example.wellstride.data

data class RunSession(
    val id: Int = 0,
    val dateMillis: Long,
    val distanceMeters: Float,
    val durationSeconds: Long,
    val avgPace: Float,
    val calories: Int,
    val targetType: String,
    val targetValue: Float,
    val isGoalMet: Boolean,
    val score: Int?,
    val aiFeedback: String,
    val nextGoalType: String?,
    val nextGoalValue: Float?,
    val routePoints: String? = null
)

data class WeekSummary(val totalKm: Float, val totalCalories: Int, val sessionCount: Int)

interface RunRepository {
    fun observeRuns(): Flow<List<RunSession>>
    suspend fun getLatest(): RunSession?
    suspend fun getWeekSummary(nowMillis: Long): WeekSummary
    suspend fun insert(session: RunSession): Long
    suspend fun update(session: RunSession)
    suspend fun delete(id: Int)
}

class LocalRunRepository(private val dao: RunDao) : RunRepository

interface UserPrefs {
    var weightKg: Float          // mặc định 60f
    var lastNotifiedMillis: Long?
}

class SharedPrefsUserPrefs(context: Context) : UserPrefs
```

## Việc phải làm

- [ ] `RunSession.kt`: `@Entity(tableName = "run_sessions")`, `@PrimaryKey(autoGenerate = true) val id: Int = 0`, đủ 14 cột như trên
- [ ] `RunDao.kt`:
  - [ ] `@Insert` `suspend fun insert(session: RunSession): Long`
  - [ ] `@Update` `suspend fun update(session: RunSession)`
  - [ ] `@Query("DELETE FROM run_sessions WHERE id = :id")` `suspend fun delete(id: Int)`
  - [ ] `@Query("SELECT * FROM run_sessions ORDER BY dateMillis DESC, id DESC")` `fun observeAll(): Flow<List<RunSession>>`
  - [ ] `@Query("SELECT * FROM run_sessions ORDER BY dateMillis DESC, id DESC LIMIT 1")` `suspend fun getLatest(): RunSession?`
  - [ ] `@Query("SELECT * FROM run_sessions WHERE dateMillis >= :sinceMillis ORDER BY dateMillis DESC")` `suspend fun getSince(sinceMillis: Long): List<RunSession>`
- [ ] `AppDatabase.kt`: `@Database(entities = [RunSession::class], version = 1, exportSchema = false)`, singleton `getInstance(context)`, tên file DB `"wellstride.db"`, dùng `.fallbackToDestructiveMigration(dropAllTables = true)` (chuẩn Room `2.7+/2.8+`, tránh warning deprecation của overload không tham số)
- [ ] `RunRepository.kt`: interface + `LocalRunRepository` (map `getSince` → `WeekSummary`)
- [ ] `UserPrefs.kt`: interface + impl `SharedPreferences` với key `weight_kg` và `last_notified_millis`

## Edge case bắt buộc

- `observeAll()` và `getLatest()` **bắt buộc** sắp xếp `ORDER BY dateMillis DESC, id DESC` để `history.firstOrNull()` luôn là buổi chạy mới nhất.
- `getWeekSummary(nowMillis)` tính trên **7×24 giờ** gần nhất (`nowMillis - 7*24*3600*1000`), không phải 7 ngày lịch. Ghi rõ điều này trong KDoc.
- DB rỗng → `getLatest()` trả `null`, `getWeekSummary` trả `WeekSummary(0f, 0, 0)` — không được ném exception.
- `routePoints` để `null` ở MVP, **không** dùng cho tới T21.
- `avgPace` lưu `0f` khi không hợp lệ (Room không nhận `Float?` cho cột này ở MVP).

## Definition of Done

- [ ] `./gradlew :app:compileDebugKotlin` → `BUILD SUCCESSFUL` (KSP sinh `RunDao_Impl` không lỗi)
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] Kiểm chứng tay theo [`test/verify/T05-persistence.md`](../test/verify/T05-persistence.md)

## Ghi chú cho Planner

`UserPrefs` là **interface** (khác Spec) để `RunViewModel` test được trên JVM không cần Robolectric. Đây là quyết định có chủ đích, không phải sai hợp đồng.
