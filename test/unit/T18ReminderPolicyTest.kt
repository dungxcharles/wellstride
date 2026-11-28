package com.example.wellstride

import com.example.wellstride.domain.RunCalculator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T18 — Reminder Policy: 4 điều kiện, kiểm tra sát biên.
 * Hàm thuần RunCalculator.isReminderDue nên chạy thẳng trên JVM.
 */
class T18ReminderPolicyTest {

    private val oneDay = 86_400_000L
    private val now = 100 * oneDay

    // ---------- Điều kiện 1: chưa từng chạy ----------

    @Test
    fun noRunEver_neverReminds() {
        assertFalse(RunCalculator.isReminderDue(now, null, null, hourOfDay = 17))
    }

    @Test
    fun noRunEver_neverRemindsEvenAfterLongTime() {
        assertFalse(RunCalculator.isReminderDue(now, null, now - 999 * oneDay, hourOfDay = 17))
    }

    // ---------- Điều kiện 3: đủ 3 ngày chưa chạy ----------

    @Test
    fun exactlyThreeDays_isDue() {
        assertTrue(RunCalculator.isReminderDue(now, now - 3 * oneDay, null, hourOfDay = 17))
    }

    @Test
    fun oneMillisecondShortOfThreeDays_isNotDue() {
        assertFalse(RunCalculator.isReminderDue(now, now - 3 * oneDay + 1, null, hourOfDay = 17))
    }

    @Test
    fun twoDaysAgo_isNotDue() {
        assertFalse(RunCalculator.isReminderDue(now, now - 2 * oneDay, null, hourOfDay = 17))
    }

    @Test
    fun ranToday_isNotDue() {
        assertFalse(RunCalculator.isReminderDue(now, now, null, hourOfDay = 17))
    }

    // ---------- Điều kiện 4: chống spam 3 ngày ----------

    @Test
    fun notifiedThreeDaysAgo_isDueAgain() {
        assertTrue(
            RunCalculator.isReminderDue(
                nowMillis = now,
                lastRunMillis = now - 10 * oneDay,
                lastNotifiedMillis = now - 3 * oneDay,
                hourOfDay = 17
            )
        )
    }

    @Test
    fun notifiedOneDayAgo_isNotDue() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = now,
                lastRunMillis = now - 10 * oneDay,
                lastNotifiedMillis = now - oneDay,
                hourOfDay = 17
            )
        )
    }

    @Test
    fun notifiedTwoDaysAgo_isNotDue() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = now,
                lastRunMillis = now - 10 * oneDay,
                lastNotifiedMillis = now - 2 * oneDay,
                hourOfDay = 17
            )
        )
    }

    // ---------- Điều kiện 2: khung giờ im lặng ----------

    @Test
    fun quietHours_22To06_blocksReminder() {
        listOf(22, 23, 0, 3, 6).forEach { hour ->
            assertFalse(
                "giờ $hour phải bị chặn",
                RunCalculator.isReminderDue(now, now - 10 * oneDay, null, hourOfDay = hour)
            )
        }
    }

    @Test
    fun daytime_07To21_allowsReminder() {
        listOf(7, 12, 17, 21).forEach { hour ->
            assertTrue(
                "giờ $hour phải được phép",
                RunCalculator.isReminderDue(now, now - 10 * oneDay, null, hourOfDay = hour)
            )
        }
    }

    @Test
    fun demoBypass_allowsQuietHours() {
        assertTrue(
            RunCalculator.isReminderDue(
                nowMillis = now,
                lastRunMillis = now - 10 * oneDay,
                lastNotifiedMillis = null,
                hourOfDay = 23,
                isDemoBypassQuietHours = true
            )
        )
    }

    @Test
    fun demoBypass_doesNotOverrideThreeDayRule() {
        assertFalse(
            RunCalculator.isReminderDue(
                nowMillis = now,
                lastRunMillis = now - oneDay,
                lastNotifiedMillis = null,
                hourOfDay = 23,
                isDemoBypassQuietHours = true
            )
        )
    }

    // ---------- isQuietHour trực tiếp ----------

    @Test
    fun isQuietHour_boundaries() {
        assertTrue(RunCalculator.isQuietHour(22))
        assertTrue(RunCalculator.isQuietHour(6))
        assertFalse(RunCalculator.isQuietHour(7))
        assertFalse(RunCalculator.isQuietHour(21))
    }

    // ---------- Kịch bản thực tế: ngày 3, 4, 5 ----------

    @Test
    fun scenario_remindsOnDay3ThenStaysSilentUntilDay6() {
        val lastRun = now - 3 * oneDay

        // Ngày thứ 3: nhắc
        assertTrue(RunCalculator.isReminderDue(now, lastRun, null, hourOfDay = 17))

        // Ngày thứ 4: đã nhắc hôm qua -> im
        assertFalse(RunCalculator.isReminderDue(now + oneDay, lastRun, now, hourOfDay = 17))

        // Ngày thứ 5: vẫn im
        assertFalse(RunCalculator.isReminderDue(now + 2 * oneDay, lastRun, now, hourOfDay = 17))

        // Ngày thứ 6: đủ 3 ngày kể từ lần nhắc -> nhắc lại
        assertTrue(RunCalculator.isReminderDue(now + 3 * oneDay, lastRun, now, hourOfDay = 17))
    }
}
