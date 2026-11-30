package com.example.wellstride.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wellstride.data.AiCoachProvider
import com.example.wellstride.data.CoachFeedback
import com.example.wellstride.data.CoachFeedbackParser
import com.example.wellstride.data.CoachInput
import com.example.wellstride.data.RunRepository
import com.example.wellstride.data.RunSession
import com.example.wellstride.data.UserPrefs
import com.example.wellstride.data.WeekSummary
import com.example.wellstride.domain.RunCalculator
import com.example.wellstride.domain.GoalType
import com.example.wellstride.domain.RunGoal
import com.example.wellstride.service.GeoPoint
import com.example.wellstride.service.TrackingState
import com.example.wellstride.service.TrackingStateHolder
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val WEEK_WINDOW_MILLIS = 7L * 24L * 3_600L * 1_000L
private const val METERS_PER_KM = 1_000.0

/** Spec §5.3: đạt mục tiêu thì buổi tới chỉ tăng 5–10 %, không nhảy 20 %. */
private const val NEXT_GOAL_MIN_INCREASE = 1.05f
private const val NEXT_GOAL_MAX_INCREASE = 1.10f

/**
 * `PACE` tính bằng **phút/km** nên SỐ NHỎ HƠN = NHANH HƠN = KHÓ HƠN. Nhân 1,05–1,10 như
 * DISTANCE/TIME sẽ cho ra 5,5 phút/km từ 5,0 — tức buổi sau **dễ hơn** buổi vừa đạt.
 */
private const val NEXT_GOAL_PACE_FASTER_MIN = 0.90f
private const val NEXT_GOAL_PACE_FASTER_MAX = 0.95f

/** Chặn phình DB: 2000 điểm × ~22 ký tự ≈ 44 KB/buổi chạy. */
private const val MAX_ROUTE_POINTS = 2_000
private const val ROUTE_POINT_SEPARATOR = ";"

/** Trạng thái 3 màn hình đọc chung. */
data class RunUiState(
    val tracking: TrackingState = TrackingState(),
    val weightKg: Float = 60f,
    val aiLoading: Boolean = false,
    val aiFeedback: CoachFeedback? = null,
    val lastSavedId: Int? = null,
    val suggestDiscard: Boolean = false
)

/**
 * Điều phối 3 màn hình: quan sát [TrackingStateHolder], ghi Room, gọi AI.
 *
 * **Không** giữ `Context` (ràng buộc #2/#3 của dự án) nên test JVM chạy được không cần
 * Robolectric. Việc gửi `startForegroundService` thuộc `MainActivity` (T10) — ViewModel chỉ
 * gọi `holder.*`, còn `TrackingService` tự quan sát `holder.state` để đồng bộ và tự dừng.
 */
class RunViewModel(
    private val repository: RunRepository,
    private val coach: AiCoachProvider,
    private val prefs: UserPrefs,
    private val holder: TrackingStateHolder
) : ViewModel() {

    private data class InternalState(
        val weightKg: Float,
        val aiLoading: Boolean = false,
        val aiFeedback: CoachFeedback? = null,
        val lastSavedId: Int? = null,
        val suggestDiscard: Boolean = false
    )

    private val internalState = MutableStateFlow(InternalState(weightKg = prefs.weightKg))

    /**
     * Chặn double-insert **đồng bộ**: đặt cờ trước khi vào vùng suspend, vì
     * `repository.insert` có thể đang chạy trên dispatcher khác khi người dùng bấm lần 2.
     */
    private var isSaving = false

    val ui: StateFlow<RunUiState> = combine(holder.state, internalState) { tracking, internal ->
        RunUiState(
            tracking = tracking,
            weightKg = internal.weightKg,
            aiLoading = internal.aiLoading,
            aiFeedback = internal.aiFeedback,
            lastSavedId = internal.lastSavedId,
            suggestDiscard = internal.suggestDiscard
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RunUiState(weightKg = prefs.weightKg)
    )

    val history: StateFlow<List<RunSession>> = repository.observeRuns()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Dẫn xuất từ [history] thay vì gọi `repository.getWeekSummary(now)`: xoá một buổi chạy
     * phải cập nhật tổng tuần **ngay**, và cửa sổ ở đây là 7×24 giờ giống repository.
     */
    val weekSummary: StateFlow<WeekSummary> = history
        .map(::summarizeWeek)
        .stateIn(viewModelScope, SharingStarted.Eagerly, WeekSummary(0f, 0, 0))

    fun startRun(goal: RunGoal, isDemo: Boolean = false) {
        // Reset TRƯỚC khi start: thiếu bước này thì buổi thứ 2 trong cùng phiên không lưu được.
        isSaving = false
        internalState.update {
            it.copy(
                lastSavedId = null,
                aiFeedback = null,
                aiLoading = false,
                suggestDiscard = false
            )
        }
        holder.start(goal)
    }

    fun pauseRun() = holder.pause()

    fun resumeRun() = holder.resume()

    fun finishRun() {
        val snapshot = holder.state.value
        val goal = snapshot.goal ?: return

        // Bước 1 (plan T17): chặn double-tap TRƯỚC mọi việc khác.
        if (isSaving || internalState.value.lastSavedId != null) return

        // Bước 2: dưới 50 m là rác — kết thúc phiên nhưng không ghi DB, không gọi AI.
        if (snapshot.distanceMeters < RunCalculator.MIN_DISTANCE_FOR_DISCARD) {
            holder.finish()
            internalState.update { it.copy(suggestDiscard = true) }
            return
        }

        isSaving = true
        holder.finish()

        val session = buildSession(snapshot, goal)
        val input = CoachInput(
            distanceMeters = snapshot.distanceMeters,
            durationSeconds = snapshot.durationSeconds,
            averagePaceMinPerKm = RunCalculator.averagePaceMinPerKm(
                snapshot.distanceMeters,
                snapshot.durationSeconds
            ),
            calories = snapshot.calories,
            goalType = goal.type,
            goalTarget = goal.targetValue,
            isGoalMet = goal.isMet(
                snapshot.distanceMeters,
                snapshot.durationSeconds,
                RunCalculator.averagePaceMinPerKm(snapshot.distanceMeters, snapshot.durationSeconds)
            )
        )

        viewModelScope.launch {
            try {
                // Ghi Room NGAY, không chờ AI: mất mạng vẫn phải giữ được buổi chạy.
                val savedId = repository.insert(session).toInt()
                internalState.update { it.copy(lastSavedId = savedId, aiLoading = true) }

                val feedback = runCatching { coach.evaluate(input) }.getOrNull()
                    ?.withSaneNextGoal(input)
                if (feedback == null) {
                    internalState.update { it.copy(aiFeedback = null, aiLoading = false) }
                } else {
                    internalState.update { it.copy(aiFeedback = feedback, aiLoading = false) }
                    runCatching {
                        repository.update(
                            session.copy(
                                id = savedId,
                                score = feedback.score,
                                aiFeedback = CoachFeedbackParser.fallbackJson(feedback),
                                nextGoalType = feedback.nextGoalType.name,
                                nextGoalValue = feedback.nextGoalValue
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                // Không để lỗi ghi DB làm sập ViewModel.
                internalState.update { it.copy(aiLoading = false) }
            } finally {
                isSaving = false
            }
        }
    }

    fun discardRun() {
        holder.discard()
        isSaving = false
        internalState.update {
            it.copy(
                lastSavedId = null,
                aiFeedback = null,
                aiLoading = false,
                suggestDiscard = false
            )
        }
    }

    fun deleteRun(id: Int) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun updateWeight(kg: Float) {
        prefs.weightKg = kg
        internalState.update { it.copy(weightKg = kg) }
    }

    /**
     * `responseSchema` chỉ là gợi ý: Planner đã thấy model trả `nextGoalValue = 6.0` cho mục tiêu
     * `5.0 km` (+20 % trong khi Spec §5.3 yêu cầu +5–10 %). Kẹp ở **đây** — nơi duy nhất biết mục
     * tiêu cũ — để khung nhận xét trên UI và bản ghi DB dùng cùng một giá trị.
     *
     * Không kẹp trong `GeminiCoachProvider`: hợp đồng của nó (test T16) là trả **đúng** giá trị
     * parse được từ model, không thêm chính sách.
     *
     * Model đổi hẳn loại mục tiêu (DISTANCE → TIME) thì giá trị thuộc đơn vị khác, kẹp theo % của
     * mục tiêu cũ sẽ vô nghĩa → giữ nguyên.
     */
    private fun CoachFeedback.withSaneNextGoal(input: CoachInput): CoachFeedback {
        if (nextGoalType != input.goalType) return this
        val target = input.goalTarget
        val clamped = if (input.isGoalMet) {
            if (nextGoalType == GoalType.PACE) {
                // coerceIn(min, max) — với PACE thì MIN là 0,90·target (khó hơn 10 %).
                nextGoalValue.coerceIn(
                    target * NEXT_GOAL_PACE_FASTER_MIN,
                    target * NEXT_GOAL_PACE_FASTER_MAX
                )
            } else {
                nextGoalValue.coerceIn(
                    target * NEXT_GOAL_MIN_INCREASE,
                    target * NEXT_GOAL_MAX_INCREASE
                )
            }
        } else {
            // Chưa đạt thì giữ nguyên mục tiêu cũ — giống OfflineRuleCoachProvider.
            target
        }
        // KHÔNG làm tròn 1 chữ số thập phân: với mục tiêu 0.5 km, khoảng +5–10 % là
        // [0.525, 0.55] mà 1 chữ số thập phân chỉ có 0.5 (+0 %) hoặc 0.6 (+20 %) — cả hai
        // đều sai. Giữ nguyên giá trị đã kẹp.
        return copy(nextGoalValue = clamped)
    }

    private fun buildSession(state: TrackingState, goal: RunGoal): RunSession {
        val avgPace = RunCalculator.averagePaceMinPerKm(state.distanceMeters, state.durationSeconds)
        return RunSession(
            dateMillis = System.currentTimeMillis(),
            distanceMeters = state.distanceMeters,
            durationSeconds = state.durationSeconds,
            // Cột này không nullable trong Room → 0f khi pace chưa hợp lệ.
            avgPace = avgPace ?: 0f,
            calories = state.calories,
            targetType = goal.type.name,
            targetValue = goal.targetValue,
            isGoalMet = goal.isMet(state.distanceMeters, state.durationSeconds, avgPace),
            score = null,
            aiFeedback = "",
            nextGoalType = null,
            nextGoalValue = null,
            routePoints = serializeRoutePoints(state.routePoints)
        )
    }

    /**
     * Nén tuyến đường thành `"lat,lng;lat,lng;..."` (6 chữ số thập phân ≈ 11 cm) để lưu vào cột
     * `routePoints` — cột này **đã có từ T05** nên không cần migration (OCP #4).
     *
     * Chỉ lấy [MAX_ROUTE_POINTS] điểm **đầu tiên**: đủ để nhận ra hình dáng buổi chạy mà không
     * phình DB. Rỗng → `null` để `HistoryScreen` ẩn bản đồ thay vì vẽ khung trống.
     */
    private fun serializeRoutePoints(points: List<GeoPoint>): String? {
        if (points.isEmpty()) return null
        return points.take(MAX_ROUTE_POINTS).joinToString(ROUTE_POINT_SEPARATOR) {
            String.format(Locale.US, "%.6f,%.6f", it.lat, it.lon)
        }
    }

    private fun summarizeWeek(sessions: List<RunSession>): WeekSummary {
        val cutoffMillis = System.currentTimeMillis() - WEEK_WINDOW_MILLIS
        val recent = sessions.filter { it.dateMillis >= cutoffMillis }
        return WeekSummary(
            totalKm = (recent.sumOf { it.distanceMeters.toDouble() } / METERS_PER_KM).toFloat(),
            totalCalories = recent.sumOf { it.calories },
            sessionCount = recent.size
        )
    }
}
