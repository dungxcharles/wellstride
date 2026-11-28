package com.example.wellstride.service

import com.example.wellstride.domain.RunGoal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RunState { IDLE, RUNNING, PAUSED, FINISHED }

data class GeoPoint(val lat: Double, val lon: Double)

data class TrackingState(
    val runState: RunState = RunState.IDLE,
    val goal: RunGoal? = null,
    val distanceMeters: Float = 0f,
    val durationSeconds: Long = 0L,
    val steps: Int = 0,
    val currentPaceMinPerKm: Float? = null,
    val averagePaceMinPerKm: Float? = null,
    val calories: Int = 0,
    val routePoints: List<GeoPoint> = emptyList(),
    val coachBanner: String? = null
)

/**
 * State holder 4 trạng thái, **thuần Kotlin** (không import `android.*`) để test JVM
 * điều khiển được. Là **class** (không phải `object`) để mỗi test có instance sạch.
 */
class TrackingStateHolder {

    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    /** Hợp lệ từ IDLE/FINISHED; đang RUNNING/PAUSED thì no-op, **không** reset chỉ số. */
    fun start(goal: RunGoal) = transitionFrom(idleOrFinished) {
        TrackingState(runState = RunState.RUNNING, goal = goal)
    }

    fun pause() = transitionFrom(setOf(RunState.RUNNING)) { it.copy(runState = RunState.PAUSED) }

    fun resume() = transitionFrom(setOf(RunState.PAUSED)) { it.copy(runState = RunState.RUNNING) }

    fun finish() = transitionFrom(runningOrPaused) { it.copy(runState = RunState.FINISHED) }

    /** Xoá sạch kể cả `routePoints` — nếu giữ, màn hình sau sẽ vẽ lại đường cũ. */
    fun discard() = transitionFrom(runningOrPaused) { TrackingState() }

    fun reset() {
        _state.value = TrackingState()
    }

    /** Không ghi đè `runState`; giữ `goal` hiện tại khi `update.goal == null`. */
    fun publish(update: TrackingState) {
        _state.update { current ->
            update.copy(runState = current.runState, goal = update.goal ?: current.goal)
        }
    }

    private fun transitionFrom(from: Set<RunState>, build: (TrackingState) -> TrackingState) {
        _state.update { current -> if (current.runState in from) build(current) else current }
    }

    private companion object {
        val idleOrFinished = setOf(RunState.IDLE, RunState.FINISHED)
        val runningOrPaused = setOf(RunState.RUNNING, RunState.PAUSED)
    }
}
