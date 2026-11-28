package com.example.wellstride.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.wellstride.CHANNEL_REMINDER
import com.example.wellstride.R
import com.example.wellstride.WellStrideApp
import com.example.wellstride.domain.RunCalculator
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val REMINDER_HOUR = 17
private const val REMINDER_MINUTE = 30
private const val PERIOD_HOURS = 24L
private const val DEMO_FAKE_DAYS_AGO = 4L
private const val MILLIS_PER_DAY = 86_400_000L
private const val NOTIFICATION_ID = 1002

private const val NOTIFICATION_TITLE = "Đã 3 ngày rồi!"
private const val NOTIFICATION_BODY = "WellStride nhắc bạn một buổi chạy nhẹ để giữ nhịp."

/**
 * Nhắc nhở tối đa 1 lần / 3 ngày. Toàn bộ 4 điều kiện nằm trong hàm thuần
 * [RunCalculator.isReminderDue] (T06) — worker chỉ là lớp glue.
 *
 * Không dùng `setExactAndAllowWhileIdle` (không có quyền `SCHEDULE_EXACT_ALARM`);
 * sai số do Doze mode và flex window của WorkManager là chấp nhận được.
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    /** Không bao giờ ném: WorkManager sẽ retry vô hạn nếu `doWork()` ném. */
    override suspend fun doWork(): Result = runCatching {
        val container = (applicationContext as WellStrideApp).container
        val now = System.currentTimeMillis()

        val isDemoBypassQuietHours = inputData.getBoolean(KEY_DEMO_BYPASS_QUIET, false)
        val fakeLastRun = inputData.getLong(KEY_FAKE_LAST_RUN_MILLIS, -1L).takeIf { it > 0L }
        // Demo dùng fakeLastRun để thông báo vẫn nổ dù vừa chạy buổi 35 giây trong ngày.
        val lastRunMillis = fakeLastRun ?: container.runRepository.getLatest()?.dateMillis
        val lastNotifiedMillis = container.userPrefs.lastNotifiedMillis
        val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        val isDue = RunCalculator.isReminderDue(
            nowMillis = now,
            lastRunMillis = lastRunMillis,
            lastNotifiedMillis = lastNotifiedMillis,
            hourOfDay = hourOfDay,
            isDemoBypassQuietHours = isDemoBypassQuietHours
        )

        if (isDue && canPostNotifications()) {
            notifyReminder()
            // Ghi SAU khi phát thành công — đây là điều kiện chống spam.
            container.userPrefs.lastNotifiedMillis = now
        }
        Result.success()
    }.getOrElse { Result.success() }

    /** `POST_NOTIFICATIONS` là quyền runtime từ API 33. */
    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    private fun notifyReminder() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                applicationContext,
                0,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_REMINDER)
            // setSmallIcon là bắt buộc, thiếu sẽ ném IllegalArgumentException lúc notify.
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(NOTIFICATION_TITLE)
            .setContentText(NOTIFICATION_BODY)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .apply { contentIntent?.let(::setContentIntent) }
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val UNIQUE_NAME = "wellstride_reminder"
        const val CHANNEL_ID = CHANNEL_REMINDER
        const val KEY_DEMO_BYPASS_QUIET = "demoBypassQuietHours"
        const val KEY_FAKE_LAST_RUN_MILLIS = "fakeLastRunMillis"

        fun buildPeriodicRequest(): PeriodicWorkRequest =
            PeriodicWorkRequestBuilder<ReminderWorker>(PERIOD_HOURS, TimeUnit.HOURS)
                .setInitialDelay(millisUntilNextReminder(), TimeUnit.MILLISECONDS)
                .build()

        /** Dùng cho nút Demo ở T19. */
        fun buildOneTimeDemoRequest(fakeLastRunMillis: Long? = null): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInputData(
                    workDataOf(
                        KEY_DEMO_BYPASS_QUIET to true,
                        KEY_FAKE_LAST_RUN_MILLIS to (
                            fakeLastRunMillis
                                ?: (System.currentTimeMillis() - DEMO_FAKE_DAYS_AGO * MILLIS_PER_DAY)
                            )
                    )
                )
                .build()

        /** Khoảng chờ tới 17:30 gần nhất (nếu đã qua thì là 17:30 ngày mai). */
        private fun millisUntilNextReminder(): Long {
            val now = Calendar.getInstance()
            val target = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
                set(Calendar.MINUTE, REMINDER_MINUTE)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (!target.after(now)) target.add(Calendar.DAY_OF_YEAR, 1)
            return target.timeInMillis - now.timeInMillis
        }
    }
}
