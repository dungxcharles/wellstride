package com.example.wellstride

import com.example.wellstride.data.AiCoachProvider
import com.example.wellstride.data.CoachFeedback
import com.example.wellstride.data.CoachInput
import com.example.wellstride.data.RunRepository
import com.example.wellstride.data.RunSession
import com.example.wellstride.data.UserPrefs
import com.example.wellstride.data.WeekSummary
import com.example.wellstride.domain.DistanceGoal
import com.example.wellstride.domain.GoalType
import com.example.wellstride.domain.PaceGoal
import com.example.wellstride.service.RunState
import com.example.wellstride.service.TrackingState
import com.example.wellstride.service.TrackingStateHolder
import com.example.wellstride.ui.RunViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * T20 — chính sách `nextGoal` của `RunViewModel.withSaneNextGoal` (hàm private nên kiểm qua
 * `finishRun()` với fake coach, đúng pattern của `T09RunViewModelTest`).
 *
 * Vì sao cần: `responseSchema` của Gemini chỉ là gợi ý — Planner đã thấy model trả
 * `nextGoalValue = 6.0` cho mục tiêu `5.0 km` (+20 % trong khi Spec §5.3 yêu cầu +5–10 %).
 *
 * File này **không** sửa `test/unit/T09RunViewModelTest.kt` để bản copy trong
 * `app/src/test/` vẫn giống hệt `test/unit/` (yêu cầu của `plan/t20-test-suite-green.md`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class T20NextGoalPolicyTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Nhánh 1: đạt mục tiêu + model trả +20 % → kẹp xuống đúng +10 %. */
    @Test
    fun goalMet_modelSays20Percent_isClampedTo10Percent() = runTest(dispatcher.scheduler) {
        val repo = T20FakeRepo()
        val holder = TrackingStateHolder()
        val vm = RunViewModel(repo, T20FixedCoach(nextGoalValue = 6.0f), T20FakePrefs(), holder)

        holder.start(DistanceGoal(5f))
        // 5,5 km > 5 km → isGoalMet = true
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 5_500f, durationSeconds = 1_800L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(5.5f, repo.updated.single().nextGoalValue!!, 0.001f)
    }

    /** Nhánh 2: đạt mục tiêu + model trả quá thấp (+0 %) → nâng lên tối thiểu +5 %. */
    @Test
    fun goalMet_modelSaysNoIncrease_isRaisedTo5Percent() = runTest(dispatcher.scheduler) {
        val repo = T20FakeRepo()
        val holder = TrackingStateHolder()
        val vm = RunViewModel(repo, T20FixedCoach(nextGoalValue = 5.0f), T20FakePrefs(), holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 5_500f, durationSeconds = 1_800L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(5.25f, repo.updated.single().nextGoalValue!!, 0.001f)
    }

    /** Nhánh 3: CHƯA đạt mục tiêu → giữ nguyên mục tiêu cũ, không tăng. */
    @Test
    fun goalNotMet_keepsOldTarget() = runTest(dispatcher.scheduler) {
        val repo = T20FakeRepo()
        val holder = TrackingStateHolder()
        val vm = RunViewModel(repo, T20FixedCoach(nextGoalValue = 6.0f), T20FakePrefs(), holder)

        holder.start(DistanceGoal(5f))
        // 1 km < 5 km → isGoalMet = false
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 1_000f, durationSeconds = 600L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(5.0f, repo.updated.single().nextGoalValue!!, 0.001f)
    }

    /**
     * PACE: `targetValue` là phút/km nên NHỎ hơn = nhanh hơn = KHÓ hơn.
     * Model trả 5.5 (chậm hơn, tức dễ hơn) cho mục tiêu 5.0 → phải kẹp về 0,95 × 5 = 4.75.
     */
    @Test
    fun paceGoalMet_suggestionIsFaster() = runTest(dispatcher.scheduler) {
        val repo = T20FakeRepo()
        val holder = TrackingStateHolder()
        val vm = RunViewModel(
            repo,
            T20FixedCoach(nextGoalValue = 5.5f, nextGoalType = GoalType.PACE),
            T20FakePrefs(),
            holder
        )

        holder.start(PaceGoal(5f))
        // 1 km trong 300 s → avgPace = 5,0 phút/km ≤ 5,0 → isGoalMet = true
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 1_000f, durationSeconds = 300L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(4.75f, repo.updated.single().nextGoalValue!!, 0.001f)
    }

    /** PACE chưa đạt → giữ nguyên mục tiêu cũ, không tự làm khó hơn. */
    @Test
    fun paceGoalNotMet_keepsOldTarget() = runTest(dispatcher.scheduler) {
        val repo = T20FakeRepo()
        val holder = TrackingStateHolder()
        val vm = RunViewModel(
            repo,
            T20FixedCoach(nextGoalValue = 4.5f, nextGoalType = GoalType.PACE),
            T20FakePrefs(),
            holder
        )

        holder.start(PaceGoal(5f))
        // 1 km trong 400 s → avgPace = 6,67 phút/km > 5,0 → isGoalMet = false
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 1_000f, durationSeconds = 400L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(5.0f, repo.updated.single().nextGoalValue!!, 0.001f)
    }

    /** Nhánh 4: model đổi hẳn loại mục tiêu → giá trị thuộc đơn vị khác, giữ nguyên. */
    @Test
    fun differentGoalType_valueIsLeftUntouched() = runTest(dispatcher.scheduler) {
        val repo = T20FakeRepo()
        val holder = TrackingStateHolder()
        val vm = RunViewModel(
            repo,
            T20FixedCoach(nextGoalValue = 22f, nextGoalType = GoalType.TIME),
            T20FakePrefs(),
            holder
        )

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 5_500f, durationSeconds = 1_800L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(GoalType.TIME.name, repo.updated.single().nextGoalType)
        assertEquals(22f, repo.updated.single().nextGoalValue!!, 0.001f)
    }
}

private class T20FixedCoach(
    private val nextGoalValue: Float,
    private val nextGoalType: GoalType = GoalType.DISTANCE
) : AiCoachProvider {

    override suspend fun evaluate(input: CoachInput): CoachFeedback = CoachFeedback(
        score = 8,
        summary = "Buổi chạy tốt",
        strength = "Giữ nhịp ổn định",
        improvement = "Tăng tốc đoạn cuối",
        recoveryTip = "Giãn cơ đùi sau",
        nextGoalType = nextGoalType,
        nextGoalValue = nextGoalValue
    )
}

private class T20FakePrefs : UserPrefs {
    override var weightKg: Float = 60f
    override var lastNotifiedMillis: Long? = null
}

private class T20FakeRepo : RunRepository {
    val inserted = mutableListOf<RunSession>()
    val updated = mutableListOf<RunSession>()
    private val runs = MutableStateFlow<List<RunSession>>(emptyList())

    override fun observeRuns(): Flow<List<RunSession>> = runs

    override suspend fun getLatest(): RunSession? = runs.value.lastOrNull()

    override suspend fun getWeekSummary(nowMillis: Long): WeekSummary =
        WeekSummary(0f, 0, runs.value.size)

    override suspend fun insert(session: RunSession): Long {
        inserted += session
        runs.value = runs.value + session.copy(id = inserted.size)
        return inserted.size.toLong()
    }

    override suspend fun update(session: RunSession) {
        updated += session
        runs.value = runs.value.map { if (it.id == session.id) session else it }
    }

    override suspend fun delete(id: Int) {
        runs.value = runs.value.filterNot { it.id == id }
    }
}
