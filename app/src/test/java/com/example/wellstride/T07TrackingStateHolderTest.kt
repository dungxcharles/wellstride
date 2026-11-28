package com.example.wellstride

import com.example.wellstride.domain.DistanceGoal
import com.example.wellstride.domain.TimeGoal
import com.example.wellstride.service.GeoPoint
import com.example.wellstride.service.RunState
import com.example.wellstride.service.TrackingState
import com.example.wellstride.service.TrackingStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T07 — TrackingStateHolder: vòng đời 4 trạng thái.
 * Chuyển trạng thái không hợp lệ phải là no-op (không ném, không đổi state).
 */
class T07TrackingStateHolderTest {

    @Test
    fun initialState_isIdle() {
        val holder = TrackingStateHolder()
        assertEquals(RunState.IDLE, holder.state.value.runState)
        assertNull(holder.state.value.goal)
    }

    @Test
    fun start_movesToRunningAndKeepsGoal() {
        val holder = TrackingStateHolder()
        val goal = DistanceGoal(5f)
        holder.start(goal)

        assertEquals(RunState.RUNNING, holder.state.value.runState)
        assertEquals(goal, holder.state.value.goal)
    }

    @Test
    fun start_resetsMetrics() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.publish(
            TrackingState(
                runState = RunState.RUNNING,
                distanceMeters = 800f,
                durationSeconds = 300L,
                steps = 500
            )
        )
        holder.finish()
        holder.start(TimeGoal(20f))

        assertEquals(0f, holder.state.value.distanceMeters, 0.001f)
        assertEquals(0L, holder.state.value.durationSeconds)
        assertEquals(0, holder.state.value.steps)
    }

    @Test
    fun pause_fromRunning_movesToPaused() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.pause()

        assertEquals(RunState.PAUSED, holder.state.value.runState)
    }

    @Test
    fun pause_fromIdle_isNoOp() {
        val holder = TrackingStateHolder()
        holder.pause()

        assertEquals(RunState.IDLE, holder.state.value.runState)
    }

    @Test
    fun resume_fromPaused_movesToRunning() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.pause()
        holder.resume()

        assertEquals(RunState.RUNNING, holder.state.value.runState)
    }

    @Test
    fun resume_fromIdle_isNoOp() {
        val holder = TrackingStateHolder()
        holder.resume()

        assertEquals(RunState.IDLE, holder.state.value.runState)
    }

    @Test
    fun finish_fromRunning_movesToFinished() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.finish()

        assertEquals(RunState.FINISHED, holder.state.value.runState)
    }

    @Test
    fun finish_fromPaused_movesToFinished() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.pause()
        holder.finish()

        assertEquals(RunState.FINISHED, holder.state.value.runState)
    }

    @Test
    fun finish_fromIdle_isNoOp() {
        val holder = TrackingStateHolder()
        holder.finish()

        assertEquals(RunState.IDLE, holder.state.value.runState)
    }

    @Test
    fun discard_fromRunning_clearsEverything() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.publish(
            TrackingState(
                runState = RunState.RUNNING,
                distanceMeters = 1_200f,
                durationSeconds = 600L,
                steps = 900,
                routePoints = listOf(GeoPoint(21.0, 105.0))
            )
        )
        holder.discard()

        val state = holder.state.value
        assertEquals(RunState.IDLE, state.runState)
        assertNull(state.goal)
        assertEquals(0f, state.distanceMeters, 0.001f)
        assertEquals(0L, state.durationSeconds)
        assertEquals(0, state.steps)
        assertTrue(state.routePoints.isEmpty())
    }

    @Test
    fun discard_fromIdle_isNoOp() {
        val holder = TrackingStateHolder()
        holder.discard()

        assertEquals(RunState.IDLE, holder.state.value.runState)
    }

    @Test
    fun startWhileRunning_isNoOpAndKeepsMetrics() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 500f))
        holder.start(TimeGoal(10f))

        assertEquals(RunState.RUNNING, holder.state.value.runState)
        assertEquals(500f, holder.state.value.distanceMeters, 0.001f)
        assertEquals(DistanceGoal(5f), holder.state.value.goal)
    }

    @Test
    fun publish_keepsRunStateWhenUpdateSaysIdle() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.IDLE, distanceMeters = 42f))

        assertEquals(RunState.RUNNING, holder.state.value.runState)
        assertEquals(42f, holder.state.value.distanceMeters, 0.001f)
    }

    @Test
    fun reset_returnsToIdle() {
        val holder = TrackingStateHolder()
        holder.start(DistanceGoal(5f))
        holder.pause()
        holder.reset()

        assertEquals(RunState.IDLE, holder.state.value.runState)
        assertNull(holder.state.value.goal)
    }
}
