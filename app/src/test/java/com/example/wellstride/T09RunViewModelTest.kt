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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * T09 — RunViewModel: lưu DB trước khi gọi AI, chống lưu trùng, chống rác < 50 m.
 * Dùng fake cho cả 3 phụ thuộc nên không cần Android, không cần mạng.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class T09RunViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ---------- finishRun: chống dữ liệu rác ----------

    @Test
    fun finishRun_below50m_suggestsDiscardAndSavesNothing() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 20f, durationSeconds = 10L))
        vm.finishRun()
        advanceUntilIdle()

        assertTrue(vm.ui.value.suggestDiscard)
        assertEquals(0, repo.inserted.size)
    }

    @Test
    fun finishRun_above50m_savesExactlyOneSession() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(
            TrackingState(
                runState = RunState.RUNNING,
                distanceMeters = 1_000f,
                durationSeconds = 600L,
                steps = 900,
                calories = 80
            )
        )
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(1, repo.inserted.size)
        assertFalse(vm.ui.value.suggestDiscard)
        assertEquals(1_000f, repo.inserted.first().distanceMeters, 0.01f)
        assertEquals("DISTANCE", repo.inserted.first().targetType)
    }

    @Test
    fun finishRun_twice_savesOnlyOnce() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 800f, durationSeconds = 300L))
        vm.finishRun()
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(1, repo.inserted.size)
    }

    // ---------- finishRun: AI ----------

    @Test
    fun finishRun_savesFirstThenCallsAi() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val coach = FakeCoach()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, coach = coach, holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 1_000f, durationSeconds = 600L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(1, coach.calls)
        assertNotNull(vm.ui.value.aiFeedback)
        assertFalse(vm.ui.value.aiLoading)
        assertEquals(1, repo.updated.size)
        assertNotNull(repo.updated.first().score)
    }

    @Test
    fun finishRun_whenAiThrows_doesNotCrashAndKeepsSession() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, coach = ThrowingCoach(), holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 1_000f, durationSeconds = 600L))
        vm.finishRun()
        advanceUntilIdle()

        assertEquals(1, repo.inserted.size)
        assertFalse(vm.ui.value.aiLoading)
    }

    // ---------- Các lệnh khác ----------

    @Test
    fun deleteRun_forwardsToRepository() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val vm = buildViewModel(repo = repo)

        vm.deleteRun(42)
        advanceUntilIdle()

        assertEquals(listOf(42), repo.deleted)
    }

    @Test
    fun updateWeight_persistsAndReflectsInUi() = runTest(dispatcher.scheduler) {
        val prefs = FakePrefs()
        val vm = buildViewModel(prefs = prefs)

        vm.updateWeight(72.5f)
        advanceUntilIdle()

        assertEquals(72.5f, prefs.weightKg, 0.01f)
        assertEquals(72.5f, vm.ui.value.weightKg, 0.01f)
    }

    @Test
    fun discardRun_returnsHolderToIdle() = runTest(dispatcher.scheduler) {
        val holder = TrackingStateHolder()
        val vm = buildViewModel(holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 300f))
        vm.discardRun()
        advanceUntilIdle()

        assertEquals(RunState.IDLE, holder.state.value.runState)
    }

    @Test
    fun discardRun_clearsSuggestDiscardFlag() = runTest(dispatcher.scheduler) {
        val holder = TrackingStateHolder()
        val vm = buildViewModel(holder = holder)

        holder.start(DistanceGoal(5f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 20f, durationSeconds = 10L))
        vm.finishRun()
        advanceUntilIdle()
        assertTrue(vm.ui.value.suggestDiscard)

        vm.discardRun()
        advanceUntilIdle()
        assertFalse(vm.ui.value.suggestDiscard)
    }

    @Test
    fun startRun_afterFinishedRun_allowsSavingSecondSession() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, holder = holder)

        // Buổi 1
        vm.startRun(DistanceGoal(2f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 500f, durationSeconds = 200L))
        vm.finishRun()
        advanceUntilIdle()
        assertEquals(1, repo.inserted.size)

        // Buổi 2 trong cùng phiên mở app
        vm.startRun(DistanceGoal(3f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 800f, durationSeconds = 320L))
        vm.finishRun()
        advanceUntilIdle()
        assertEquals(2, repo.inserted.size)
    }

    @Test
    fun deleteRun_updatesWeekSummary() = runTest(dispatcher.scheduler) {
        val repo = FakeRunRepository()
        val holder = TrackingStateHolder()
        val vm = buildViewModel(repo = repo, holder = holder)

        vm.startRun(DistanceGoal(2f))
        holder.publish(TrackingState(runState = RunState.RUNNING, distanceMeters = 1_000f, durationSeconds = 360L, calories = 70))
        vm.finishRun()
        advanceUntilIdle()
        assertEquals(1, vm.weekSummary.value.sessionCount)
        assertEquals(1.0f, vm.weekSummary.value.totalKm, 0.01f)

        val savedId = vm.ui.value.lastSavedId!!
        vm.deleteRun(savedId)
        advanceUntilIdle()
        assertEquals(0, vm.weekSummary.value.sessionCount)
        assertEquals(0f, vm.weekSummary.value.totalKm, 0.01f)
    }

    // ---------- Fixture ----------

    private fun buildViewModel(
        repo: RunRepository = FakeRunRepository(),
        coach: AiCoachProvider = FakeCoach(),
        prefs: UserPrefs = FakePrefs(),
        holder: TrackingStateHolder = TrackingStateHolder()
    ) = RunViewModel(repo, coach, prefs, holder)
}

// ---------- Fakes ----------

private class FakeRunRepository : RunRepository {
    val inserted = mutableListOf<RunSession>()
    val updated = mutableListOf<RunSession>()
    val deleted = mutableListOf<Int>()
    private val runs = MutableStateFlow<List<RunSession>>(emptyList())

    override fun observeRuns(): Flow<List<RunSession>> = runs

    override suspend fun getLatest(): RunSession? = runs.value.lastOrNull()

    override suspend fun getWeekSummary(nowMillis: Long): WeekSummary =
        WeekSummary(runs.value.sumOf { (it.distanceMeters / 1000f).toDouble() }.toFloat(), 0, runs.value.size)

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
        deleted += id
        runs.value = runs.value.filterNot { it.id == id }
    }
}

private class FakeCoach : AiCoachProvider {
    var calls = 0
    override suspend fun evaluate(input: CoachInput): CoachFeedback {
        calls++
        return CoachFeedback(
            score = 8,
            summary = "Buổi chạy tốt",
            strength = "Giữ nhịp ổn định",
            improvement = "Tăng tốc đoạn cuối",
            recoveryTip = "Giãn cơ đùi sau",
            nextGoalType = GoalType.DISTANCE,
            nextGoalValue = 5.5f
        )
    }
}

private class ThrowingCoach : AiCoachProvider {
    override suspend fun evaluate(input: CoachInput): CoachFeedback =
        throw IllegalStateException("Gemini lỗi")
}

private class FakePrefs : UserPrefs {
    override var weightKg: Float = 60f
    override var lastNotifiedMillis: Long? = null
}
