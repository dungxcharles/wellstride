package com.example.wellstride.service

import android.os.SystemClock
import com.example.wellstride.domain.DistanceGoal
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nguồn vị trí mô phỏng 35 giây cho buổi vấn đáp (Spec §8.3).
 *
 * [script] là hàm **thuần**: mốc thời gian lấy từ tham số `startMillis`, không đọc đồng hồ hệ
 * thống — nhờ vậy test JVM kiểm được toàn bộ kịch bản mà không phải chờ 35 giây thật.
 * Chỉ [track] (đường chạy thật) mới đọc `SystemClock.elapsedRealtime()`, và đọc **một lần** để
 * mốc thời gian của các điểm khớp hệ quy chiếu với `TrackingService`
 * (`lastCaloriesMillis`, `hasRecentStep`, `shouldEnterFallbackMode` đều dùng mốc đó).
 */
class DemoSimulationSource(
    private val intervalMillis: Long = DEFAULT_INTERVAL_MILLIS
) : LocationSource {

    override fun track(): Flow<TrackPoint> = flow {
        val startMillis = SystemClock.elapsedRealtime()
        script(startMillis).forEachIndexed { index, point ->
            // delay GIỮA các điểm: điểm đầu phát ngay để đồng hồ của service khớp mốc 0.
            if (index > 0) delay(intervalMillis)
            emit(point)
        }
    }

    companion object {
        const val TOTAL_POINTS = 35

        /** 10 khoảng đầu (`0→1` … `9→10`) chạy chậm; từ `10→11` trở đi chạy nhanh. */
        const val SLOW_SEGMENT_END = 10

        const val DEMO_SLOW_DURATION_SECONDS = 8L
        /** 5 s để 35 giây demo phát đủ 3 câu: nhắc tăng tốc, mốc 50 %, mốc 80 %. */
        const val DEMO_COOLDOWN_MILLIS = 5_000L
        const val DEMO_TARGET_PACE_MIN_PER_KM = 6.0f

        /** 100 m → vượt đủ mốc 50 %, 80 %, 100 % trong 35 điểm. */
        val DEMO_GOAL = DistanceGoal(0.1f)

        private const val DEFAULT_INTERVAL_MILLIS = 1_000L
        private const val MILLIS_PER_POINT = 1_000L
        private const val STEP_DELTA = 1
        private const val DEMO_ACCURACY_METERS = 5f

        /** 8 km/h ≈ 2,22 m/s → pace 7,5 phút/km > 6,0 × 1,15 = 6,9 nên TTS nhắc tăng tốc. */
        private const val SLOW_STEP_METERS = 2.222

        /** 13 km/h ≈ 3,61 m/s. */
        private const val FAST_STEP_METERS = 3.611

        private const val START_LAT = 21.0285
        private const val START_LON = 105.8542
        private const val START_BEARING_DEGREES = 45.0
        private const val BEARING_DRIFT_DEGREES = 0.5
        private const val METERS_PER_DEGREE_LAT = 111_132.95
        private const val METERS_PER_DEGREE_LON_EQUATOR = 111_320.0

        /**
         * 35 điểm, mỗi điểm cách điểm trước [SLOW_STEP_METERS] (10 bước đầu) hoặc
         * [FAST_STEP_METERS] (24 bước sau) theo hướng đông bắc, hơi cong dần.
         * Tổng ≈ 108,8 m.
         */
        fun script(startMillis: Long = 0L): List<TrackPoint> {
            val points = ArrayList<TrackPoint>(TOTAL_POINTS)
            var lat = START_LAT
            var lon = START_LON
            var bearing = START_BEARING_DEGREES

            for (index in 0 until TOTAL_POINTS) {
                points += TrackPoint(
                    lat = lat,
                    lon = lon,
                    accuracyMeters = DEMO_ACCURACY_METERS,
                    timestampMillis = startMillis + index * MILLIS_PER_POINT,
                    stepDelta = STEP_DELTA,
                    isGpsPoint = true
                )
                // Bước i→i+1: i < 10 là chậm (kể cả 9→10), từ 10 trở đi là nhanh.
                val step = if (index < SLOW_SEGMENT_END) SLOW_STEP_METERS else FAST_STEP_METERS
                val bearingRad = Math.toRadians(bearing)
                lat += step * cos(bearingRad) / METERS_PER_DEGREE_LAT
                lon += step * sin(bearingRad) /
                    (METERS_PER_DEGREE_LON_EQUATOR * cos(Math.toRadians(lat)))
                bearing += BEARING_DRIFT_DEGREES
            }
            return points
        }
    }
}
