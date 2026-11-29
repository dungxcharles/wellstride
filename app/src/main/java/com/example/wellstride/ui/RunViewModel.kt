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
import com.example.wellstride.domain.RunGoal
import com.example.wellstride.service.TrackingState
import com.example.wellstride.service.TrackingStateHolder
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

        // Dưới 50 m là rác: kết thúc phiên nhưng không ghi DB, không gọi AI.
        if (snapshot.distanceMeters < RunCalculator.MIN_DISTANCE_FOR_DISCARD) {
            holder.finish()
            internalState.update { it.copy(suggestDiscard = true) }
            return
        }

        if (isSaving || internalState.value.lastSavedId != null) return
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
            // MVP: để null, chỉ dùng từ T21.
            routePoints = null
        )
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
