package com.example.wellstride.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.wellstride.CHANNEL_TRACKING
import com.example.wellstride.MainActivity
import com.example.wellstride.R
import com.example.wellstride.WellStrideApp
import com.example.wellstride.data.UserPrefs
import com.example.wellstride.domain.DistanceGoal
import com.example.wellstride.domain.GoalType
import com.example.wellstride.domain.PaceGoal
import com.example.wellstride.domain.RunCalculator
import com.example.wellstride.domain.RunGoal
import com.example.wellstride.domain.TimeGoal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val TAG = "TrackingService"
private const val TICK_INTERVAL_MILLIS = 1_000L
private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000.0
private const val SECONDS_PER_MINUTE = 60.0
private const val KMH_FACTOR = 3_600.0

// ---------- Coach (T14) ----------
private const val DEFAULT_TARGET_PACE = 6.5f
private const val DEMO_FINISH_BANNER =
    "Hoàn thành mô phỏng 35 giây! Bấm Kết thúc để xem đánh giá AI."
private const val MILESTONE_HALF = 50f
private const val MILESTONE_EIGHTY = 80f
private const val SLOW_MESSAGE =
    "Pace hiện tại đang chậm hơn mục tiêu một chút, đẩy nhịp chân lên nhé!"
private const val MILESTONE_HALF_MESSAGE =
    "Bạn đã đi được một nửa chặng đường, cố gắng duy trì nhé!"
private const val MILESTONE_EIGHTY_MESSAGE = "Sắp về đích rồi, giữ vững nhịp độ này!"
private const val KILOMETER_MESSAGE = "Một cây số đạt nhịp, rất tốt!"

/** Mẫu quãng đường trong cửa sổ trượt 10 giây dùng để tính pace tức thời. */
private data class PaceSample(val timestampMillis: Long, val deltaMeters: Double)

/**
 * Foreground service thu thập dữ liệu chạy. Điều khiển bằng Intent action và tự đồng bộ
 * với [TrackingStateHolder] (ràng buộc #3: service tự quan sát `holder.state`).
 *
 * Không tự lưu DB khi FINISHED — việc lưu thuộc `RunViewModel` (T09).
 */
class TrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    private lateinit var holder: TrackingStateHolder
    private lateinit var userPrefs: UserPrefs
    private lateinit var locationSource: LocationSource
    private var stepDetectorAvailable = false

    private var trackingJob: Job? = null
    private var tickerJob: Job? = null
    private var observerJob: Job? = null

    private var distanceMeters = 0f
    private var gpsDistanceMeters = 0.0
    private var steps = 0
    private var caloriesAccum = 0.0
    private var routePoints = mutableListOf<GeoPoint>()
    private var lastValidGps: TrackPoint? = null
    private var lastStepMillis: Long? = null
    private var isInFallbackMode = false
    private val paceWindow = ArrayDeque<PaceSample>()

    private var accumulatedMillis = 0L
    private var runningSince: Long? = null
    private var lastCaloriesMillis = 0L

    // ---------- Coach (T14) ----------
    private var voiceCoach: VoiceCoach? = null

    /**
     * Banner phải sống NGOÀI `TrackingState`: `publishState()` tạo `TrackingState(...)`
     * mới mỗi giây, nên nếu không đưa biến này vào mọi lần publish thì banner vừa hiện
     * sẽ bị xoá ngay ở tick kế tiếp.
     */
    private var coachBanner: String? = null
    private var lastCoachAnnounceMillis: Long? = null
    private var slowSinceMillis: Long? = null
    private var lastProgressPercent = 0f
    private var lastAnnouncedKm = 0
    private var isDemoMode = false

    /** Chặn ACTION_START lặp — KHÔNG dựa vào `holder.state == RUNNING`. */
    private val isTrackingActive: Boolean get() = trackingJob?.isActive == true

    /**
     * Cờ phiên riêng: `trackingJob` có thể đã complete (nguồn vị trí đóng vì thiếu quyền)
     * trong khi phiên vẫn đang mở — dùng cờ này để biết khi nào phải dừng service.
     */
    private var sessionActive = false

    override fun onCreate() {
        super.onCreate()
        val container = (application as WellStrideApp).container
        holder = container.trackingStateHolder
        userPrefs = container.userPrefs
        // `locationSource` được gán trong beginTracking() theo chế độ chạy (GPS thật / Demo).
        stepDetectorAvailable = detectStepDetector()
        voiceCoach = VoiceCoach(this) { text -> coachBanner = text }
        observeHolder()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 1. Foreground TRƯỚC mọi việc nặng — quá 5 giây Android 14+ sẽ ném
        //    ForegroundServiceDidNotStartInTimeException.
        try {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID,
                buildNotification(holder.state.value.runState),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Không được phép chạy foreground location", e)
            holder.discard()
            stopSelf()
            return START_NOT_STICKY
        }

        // 2. Rồi mới xử lý action.
        when (intent?.action) {
            ACTION_START -> goalFromIntent(intent)?.let { beginTracking(it) }
            ACTION_START_DEMO -> beginTracking(DemoSimulationSource.DEMO_GOAL, demo = true)
            ACTION_PAUSE -> holder.pause()
            ACTION_RESUME -> holder.resume()
            ACTION_FINISH -> holder.finish()
            ACTION_DISCARD -> holder.discard()
            else -> Unit
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        voiceCoach?.shutdown()
        voiceCoach = null
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    // ---------- Vòng đời ----------

    private fun beginTracking(goal: RunGoal, demo: Boolean = false) {
        if (isTrackingActive) return
        try {
            // ViewModel đã startRun(goal) TRƯỚC khi gửi Intent thì goal != null — không start
            // lại, tránh xoá chỉ số vừa tích luỹ (plan T19, nhánh ACTION_START_DEMO).
            if (holder.state.value.goal == null) holder.start(goal)
            sessionActive = true
            isDemoMode = demo
            // Demo không đụng GPS thật: 35 điểm mô phỏng, mỗi giây một điểm.
            locationSource = if (demo) DemoSimulationSource() else RealGpsSource(this)
            resetAccumulators()
            startTicker()
            trackingJob = serviceScope.launch { consumeTrackPoints() }
        } catch (e: SecurityException) {
            Log.w(TAG, "Quyền vị trí bị thu hồi khi bắt đầu", e)
            sessionActive = false
            holder.discard()
            stopSelf()
        }
    }

    private fun observeHolder() {
        observerJob = serviceScope.launch {
            holder.state.collect { state ->
                when (state.runState) {
                    RunState.PAUSED -> pauseClock()
                    RunState.RUNNING -> resumeClock()
                    RunState.FINISHED, RunState.IDLE -> if (sessionActive) stopTracking()
                }
                if (sessionActive) updateNotification(state.runState)
            }
        }
    }

    private fun stopTracking() {
        sessionActive = false
        trackingJob?.cancel()
        trackingJob = null
        tickerJob?.cancel()
        tickerJob = null
        pauseClock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ---------- Thu thập dữ liệu ----------

    private suspend fun consumeTrackPoints() {
        locationSource.track()
            .onCompletion { cause ->
                if (isDemoMode && cause == null) {
                    // Demo kết thúc bình thường sau 35 điểm: mời người trình bày bấm Kết thúc.
                    // Bị cancel (người dùng Huỷ/Kết thúc giữa chừng) thì KHÔNG báo hoàn thành.
                    coachBanner = DEMO_FINISH_BANNER
                    publishState()
                } else if (cause != null) {
                    Log.w(TAG, "Nguồn vị trí kết thúc bất thường", cause)
                } else {
                    // Flow có thể đóng MÀ KHÔNG có exception (RealGpsSource close() khi thiếu quyền).
                    Log.w(TAG, "Nguồn vị trí đóng không exception — kiểm tra quyền GPS")
                }
            }
            .catch { Log.w(TAG, "Lỗi đọc nguồn vị trí", it) }
            .collect { point -> handlePoint(point) }
    }

    private fun handlePoint(point: TrackPoint) {
        if (holder.state.value.runState != RunState.RUNNING) return
        synchronized(lock) {
            // PHÂN NHÁNH BẰNG isGpsPoint — step event có accuracy = Float.MAX_VALUE.
            if (point.isGpsPoint) handleGpsPoint(point) else handleStepPoint(point)
        }
        publishState()
    }

    private fun handleStepPoint(point: TrackPoint) {
        lastStepMillis = point.timestampMillis
        steps += point.stepDelta
        if (RunCalculator.shouldEnterFallbackMode(point.timestampMillis, lastValidGps?.timestampMillis)) {
            isInFallbackMode = true
            val delta = RunCalculator.fallbackDeltaMeters(point.stepDelta, gpsDistanceMeters, steps)
            if (delta > 0.0) {
                distanceMeters += delta.toFloat()
                addPaceSample(point.timestampMillis, delta)
                addCalories(delta, point.timestampMillis)
            }
        }
    }

    private fun handleGpsPoint(point: TrackPoint) {
        if (point.stepDelta > 0) {
            lastStepMillis = point.timestampMillis
            steps += point.stepDelta
        }
        val accuracyOk = point.accuracyMeters <= RunCalculator.MAX_ACCURACY_METERS
        val previous = lastValidGps

        if (previous == null) {
            if (accuracyOk) {
                lastValidGps = point
                routePoints.add(GeoPoint(point.lat, point.lon))
            }
            return
        }

        val deltaMeters = RunCalculator.haversineMeters(previous.lat, previous.lon, point.lat, point.lon)
        val deltaMillis = point.timestampMillis - previous.timestampMillis

        if (isInFallbackMode && accuracyOk) {
            // Chống double-counting: quãng đường lúc mất sóng đã cộng bằng sải chân.
            RunCalculator.gpsDeltaMetersOrZero(
                isRecoveringFromFallback = true,
                accuracyMeters = point.accuracyMeters,
                deltaMeters = deltaMeters,
                deltaMillis = deltaMillis,
                hasRecentStep = true
            )
            lastValidGps = point
            isInFallbackMode = false
            routePoints.add(GeoPoint(point.lat, point.lon))
            return
        }

        val hasRecentStep = RunCalculator.hasRecentStep(
            point.timestampMillis,
            lastStepMillis,
            stepDetectorAvailable
        )
        val accepted = RunCalculator.gpsDeltaMetersOrZero(
            isRecoveringFromFallback = false,
            accuracyMeters = point.accuracyMeters,
            deltaMeters = deltaMeters,
            deltaMillis = deltaMillis,
            hasRecentStep = hasRecentStep
        )
        if (accepted > 0.0) {
            gpsDistanceMeters += accepted
            distanceMeters += accepted.toFloat()
            addPaceSample(point.timestampMillis, accepted)
            addCalories(accepted, point.timestampMillis)
            routePoints.add(GeoPoint(point.lat, point.lon))
            lastValidGps = point
        }
    }

    private fun addPaceSample(timestampMillis: Long, deltaMeters: Double) {
        paceWindow.addLast(PaceSample(timestampMillis, deltaMeters))
        // `>=` chứ KHÔNG `>`: mỗi mẫu mang quãng đường của khoảng NGAY TRƯỚC nó, nên cửa sổ
        // `>` giữ 11 mẫu (11 giây quãng đường) mà vẫn chia cho 10 000 ms → Current Pace nhanh
        // hơn thực tế ~10 % và `isSlowPace` khó đúng hơn thiết kế.
        while (paceWindow.isNotEmpty() &&
            timestampMillis - paceWindow.first().timestampMillis >= RunCalculator.PACE_WINDOW_MILLIS
        ) {
            paceWindow.removeFirst()
        }
    }

    private fun addCalories(deltaMeters: Double, timestampMillis: Long) {
        val elapsed = timestampMillis - lastCaloriesMillis
        lastCaloriesMillis = timestampMillis
        if (elapsed <= 0L || deltaMeters <= 0.0) return
        val speedKmh = deltaMeters / elapsed * KMH_FACTOR
        val met = RunCalculator.metForSpeed(speedKmh)
        caloriesAccum += RunCalculator.caloriesForMinutes(met, userPrefs.weightKg, elapsed / MILLIS_PER_MINUTE)
    }

    // ---------- Đồng hồ & publish ----------

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                publishState()
                // Cập nhật cả khi nguồn vị trí đã đóng: đồng hồ vẫn phải chạy.
                updateNotification(holder.state.value.runState)
                delay(TICK_INTERVAL_MILLIS)
            }
        }
    }

    private fun pauseClock() {
        synchronized(lock) {
            val since = runningSince ?: return
            accumulatedMillis += SystemClock.elapsedRealtime() - since
            runningSince = null
        }
    }

    private fun resumeClock() {
        synchronized(lock) {
            if (runningSince == null) runningSince = SystemClock.elapsedRealtime()
        }
    }

    /** Tích luỹ CHỈ khi RUNNING — thời gian pause không được cộng bù. */
    private fun currentDurationSeconds(): Long {
        val running = runningSince?.let { SystemClock.elapsedRealtime() - it } ?: 0L
        return (accumulatedMillis + running) / MILLIS_PER_SECOND
    }

    private fun publishState() {
        synchronized(lock) {
            val durationSeconds = currentDurationSeconds()
            val windowMeters = paceWindow.sumOf { it.deltaMeters }
            val currentPace = RunCalculator.currentPaceMinPerKm(
                windowMeters,
                RunCalculator.PACE_WINDOW_MILLIS
            )
            val averagePace = RunCalculator.averagePaceMinPerKm(distanceMeters, durationSeconds)

            // Coach quyết định TRƯỚC khi dựng state để banner hiện ngay ở tick này.
            if (holder.state.value.runState == RunState.RUNNING) {
                evaluateCoach(currentPace, averagePace)
            }

            holder.publish(
                TrackingState(
                    distanceMeters = distanceMeters,
                    durationSeconds = durationSeconds,
                    steps = steps,
                    currentPaceMinPerKm = currentPace,
                    averagePaceMinPerKm = averagePace,
                    calories = caloriesAccum.roundToInt(),
                    routePoints = routePoints.toList(),
                    coachBanner = coachBanner
                )
            )
        }
    }

    // ---------- Coach (T14) ----------

    /**
     * `PaceGoal` lấy đúng mục tiêu; `DistanceGoal` dùng pace chuẩn 6.5 (Demo 6.0);
     * `TimeGoal` trả `null` — mục tiêu chỉ là thời gian nên KHÔNG nhắc chậm.
     */
    private fun targetPaceFor(goal: RunGoal?): Float? = when (goal) {
        is PaceGoal -> goal.targetValue
        is DistanceGoal -> if (isDemoMode) {
            DemoSimulationSource.DEMO_TARGET_PACE_MIN_PER_KM
        } else {
            DEFAULT_TARGET_PACE
        }
        is TimeGoal, null -> null
    }

    private fun evaluateCoach(currentPace: Float?, averagePace: Float?) {
        val now = SystemClock.elapsedRealtime()
        val goal = holder.state.value.goal
        val targetPace = targetPaceFor(goal)
        val slowSeconds = if (isDemoMode) {
            DemoSimulationSource.DEMO_SLOW_DURATION_SECONDS
        } else {
            RunCalculator.SLOW_DURATION_SECONDS
        }
        val cooldownMillis = if (isDemoMode) {
            DemoSimulationSource.DEMO_COOLDOWN_MILLIS
        } else {
            RunCalculator.COOLDOWN_SECONDS * MILLIS_PER_SECOND
        }

        // (a) Chậm liên tục đủ lâu VÀ hết cooldown → nhắc tăng tốc.
        if (RunCalculator.isSlowPace(currentPace, targetPace)) {
            val since = slowSinceMillis ?: now.also { slowSinceMillis = it }
            if (now - since >= slowSeconds * MILLIS_PER_SECOND &&
                RunCalculator.isCooldownElapsed(now, lastCoachAnnounceMillis, cooldownMillis)
            ) {
                announce(SLOW_MESSAGE, now)
            }
        } else {
            slowSinceMillis = null
        }

        val type = goal?.type
        // (b) Mốc 50% / 80% — chỉ DISTANCE và TIME.
        if (type == GoalType.DISTANCE || type == GoalType.TIME) {
            val percent = goal.progressPercent(distanceMeters, currentDurationSeconds(), averagePace)
            val halfCrossed = RunCalculator.crossedMilestone(lastProgressPercent, percent, MILESTONE_HALF)
            val eightyCrossed = RunCalculator.crossedMilestone(lastProgressPercent, percent, MILESTONE_EIGHTY)
            if (halfCrossed &&
                RunCalculator.isCooldownElapsed(now, lastCoachAnnounceMillis, cooldownMillis)
            ) {
                announce(MILESTONE_HALF_MESSAGE, now)
            } else if (eightyCrossed &&
                RunCalculator.isCooldownElapsed(now, lastCoachAnnounceMillis, cooldownMillis)
            ) {
                announce(MILESTONE_EIGHTY_MESSAGE, now)
            }
            // Luôn tiến con trỏ, kể cả khi bị cooldown chặn — không xếp hàng chờ.
            lastProgressPercent = percent
        }

        // (c) PACE: mỗi 1 km đạt nhịp VÀ hết cooldown.
        if (type == GoalType.PACE && targetPace != null) {
            val km = (distanceMeters / METERS_PER_KM).toInt()
            if (km > lastAnnouncedKm) {
                lastAnnouncedKm = km
                if (averagePace != null && averagePace <= targetPace &&
                    RunCalculator.isCooldownElapsed(now, lastCoachAnnounceMillis, cooldownMillis)
                ) {
                    announce(KILOMETER_MESSAGE, now)
                }
            }
        }
    }

    private fun announce(text: String, nowMillis: Long) {
        lastCoachAnnounceMillis = nowMillis
        coachBanner = text
        voiceCoach?.speak(text)
    }

    private fun resetAccumulators() {
        synchronized(lock) {
            distanceMeters = 0f
            gpsDistanceMeters = 0.0
            steps = 0
            caloriesAccum = 0.0
            routePoints = mutableListOf()
            lastValidGps = null
            lastStepMillis = null
            isInFallbackMode = false
            paceWindow.clear()
            accumulatedMillis = 0L
            runningSince = SystemClock.elapsedRealtime()
            lastCaloriesMillis = SystemClock.elapsedRealtime()
            coachBanner = null
            lastCoachAnnounceMillis = null
            slowSinceMillis = null
            lastProgressPercent = 0f
            lastAnnouncedKm = 0
        }
    }

    // ---------- Notification ----------

    private fun buildNotification(runState: RunState): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleAction = if (runState == RunState.PAUSED) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (runState == RunState.PAUSED) "Resume" else "Pause"

        return NotificationCompat.Builder(this, CHANNEL_TRACKING)
            // setSmallIcon là bắt buộc, thiếu sẽ ném IllegalArgumentException lúc notify.
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("WellStride — Đang chạy")
            .setContentText(notificationText())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            .addAction(
                R.drawable.ic_launcher_foreground,
                toggleLabel,
                PendingIntent.getService(
                    this,
                    toggleAction.hashCode(),
                    Intent(this, TrackingService::class.java).setAction(toggleAction),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()
    }

    private fun notificationText(): String {
        val duration = currentDurationSeconds()
        val minutes = duration / SECONDS_PER_MINUTE.toLong()
        val seconds = duration % SECONDS_PER_MINUTE.toLong()
        val km = distanceMeters / METERS_PER_KM
        return String.format(
            java.util.Locale.US,
            "%02d:%02d · %.2f km",
            minutes,
            seconds,
            km
        )
    }

    private fun updateNotification(runState: RunState) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIF_ID, buildNotification(runState))
    }

    // ---------- Helpers ----------

    private fun detectStepDetector(): Boolean {
        val sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        return hasSensor && hasPermission
    }

    /** Map Intent extra sang [RunGoal]; thiếu/sai → `null` → bỏ qua, không crash. */
    private fun goalFromIntent(intent: Intent): RunGoal? {
        val typeName = intent.getStringExtra(EXTRA_GOAL_TYPE) ?: return null
        val value = intent.getFloatExtra(EXTRA_GOAL_VALUE, 0f)
        if (value <= 0f) return null
        return when (GoalType.entries.firstOrNull { it.name == typeName }) {
            GoalType.DISTANCE -> DistanceGoal(value)
            GoalType.TIME -> TimeGoal(value)
            GoalType.PACE -> PaceGoal(value)
            null -> null
        }
    }

    companion object {
        const val ACTION_START = "com.example.wellstride.START"
        const val ACTION_PAUSE = "com.example.wellstride.PAUSE"
        const val ACTION_RESUME = "com.example.wellstride.RESUME"
        const val ACTION_FINISH = "com.example.wellstride.FINISH"
        const val ACTION_DISCARD = "com.example.wellstride.DISCARD"
        const val ACTION_START_DEMO = "com.example.wellstride.START_DEMO"
        const val EXTRA_GOAL_TYPE = "extraGoalType"
        const val EXTRA_GOAL_VALUE = "extraGoalValue"
        const val NOTIF_ID = 1001
        const val CHANNEL_ID = CHANNEL_TRACKING

        private const val METERS_PER_KM = 1_000f
    }
}
