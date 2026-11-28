package com.example.wellstride

import com.example.wellstride.domain.RunCalculator
import com.example.wellstride.service.DemoSimulationSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T19 — DemoSimulationSource.script(): kịch bản 35 giây cho buổi vấn đáp.
 * script() là hàm thuần nên test không phải chờ 35 giây thật.
 */
class T19DemoSimulationSourceTest {

    private val startMillis = 1_700_000_000_000L
    private val script = DemoSimulationSource.script(startMillis)

    private fun stepMeters(i: Int): Double {
        val a = script[i]
        val b = script[i + 1]
        return RunCalculator.haversineMeters(a.lat, a.lon, b.lat, b.lon)
    }

    private fun meanStepMeters(fromIndex: Int, toIndexExclusive: Int): Double {
        val steps = (fromIndex until toIndexExclusive).map { stepMeters(it) }
        return steps.average()
    }

    // ---------- Cấu trúc ----------

    @Test
    fun script_has35Points() {
        assertEquals(35, script.size)
        assertEquals(DemoSimulationSource.TOTAL_POINTS, script.size)
    }

    @Test
    fun timestamps_areOneSecondApart() {
        script.forEachIndexed { index, point ->
            assertEquals(startMillis + index * 1_000L, point.timestampMillis)
        }
    }

    @Test
    fun everyPoint_hasGpsAccuracyAndOneStep() {
        script.forEach { point ->
            assertEquals(5f, point.accuracyMeters, 0.001f)
            assertEquals(1, point.stepDelta)
        }
    }

    @Test
    fun coordinates_areValid() {
        script.forEach { point ->
            assertTrue("lat ngoài khoảng: ${point.lat}", point.lat in -90.0..90.0)
            assertTrue("lon ngoài khoảng: ${point.lon}", point.lon in -180.0..180.0)
        }
    }

    @Test
    fun startMillis_isRespected() {
        val other = DemoSimulationSource.script(0L)
        assertEquals(0L, other.first().timestampMillis)
        assertEquals(script.first().lat, other.first().lat, 0.000001)
        assertEquals(script.first().lon, other.first().lon, 0.000001)
    }

    // ---------- Tổng quãng đường ----------

    @Test
    fun totalDistance_isAtLeast100m() {
        val total = (0 until script.size - 1).sumOf { stepMeters(it) }
        assertTrue("tổng quãng đường chỉ $total m, cần >= 100 m", total >= 100.0)
    }

    @Test
    fun everyStep_movesForward() {
        (0 until script.size - 1).forEach { i ->
            assertTrue("bước $i không di chuyển", stepMeters(i) > 0.0)
        }
    }

    // ---------- Đoạn chậm / đoạn nhanh ----------

    @Test
    fun slowSegment_isSlowerThanFastSegment() {
        val slow = meanStepMeters(0, DemoSimulationSource.SLOW_SEGMENT_END)
        val fast = meanStepMeters(DemoSimulationSource.SLOW_SEGMENT_END, script.size - 1)
        assertTrue("đoạn chậm ($slow m/s) phải chậm hơn đoạn nhanh ($fast m/s)", slow < fast)
    }

    @Test
    fun slowSegment_speedIsAround8kmh() {
        // 8 km/h = 2.22 m/s, cho phép sai số rộng
        val slow = meanStepMeters(0, DemoSimulationSource.SLOW_SEGMENT_END)
        assertTrue("tốc độ đoạn chậm là $slow m/s", slow in 2.0..2.5)
    }

    @Test
    fun fastSegment_speedIsAround13kmh() {
        // 13 km/h = 3.61 m/s, cho phép sai số rộng
        val fast = meanStepMeters(DemoSimulationSource.SLOW_SEGMENT_END, script.size - 1)
        assertTrue("tốc độ đoạn nhanh là $fast m/s", fast in 3.5..3.9)
    }

    // ---------- Ngưỡng demo ----------

    @Test
    fun demoSlowThreshold_isShorterThanProduction() {
        assertEquals(8L, DemoSimulationSource.DEMO_SLOW_DURATION_SECONDS)
        assertTrue(
            "ngưỡng demo phải ngắn hơn ngưỡng thật để kịp khoe TTS trong 35 giây",
            DemoSimulationSource.DEMO_SLOW_DURATION_SECONDS < RunCalculator.SLOW_DURATION_SECONDS
        )
    }

    @Test
    fun slowSegment_lastsLongEnoughToTriggerCoach() {
        // 10 điểm chậm liên tiếp = 10 giây > ngưỡng demo 8 giây
        assertTrue(DemoSimulationSource.SLOW_SEGMENT_END >= DemoSimulationSource.DEMO_SLOW_DURATION_SECONDS)
    }
}
