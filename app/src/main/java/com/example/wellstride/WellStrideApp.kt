package com.example.wellstride

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.WorkManager
import com.example.wellstride.service.ReminderWorker
import org.osmdroid.config.Configuration

private const val OSMDROID_PREFS = "osmdroid"

const val CHANNEL_TRACKING = "wellstride_tracking"
const val CHANNEL_REMINDER = "wellstride_reminder"

private const val CHANNEL_TRACKING_NAME = "Đang chạy"
private const val CHANNEL_REMINDER_NAME = "Nhắc nhở tập luyện"

class WellStrideApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()

        // load() ghi đè userAgentValue, nên phải set SAU khi load xong.
        Configuration.getInstance().load(
            this,
            getSharedPreferences(OSMDROID_PREFS, Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = "WellStride/1.0 ($packageName)"

        createNotificationChannels()
        container = AppContainer(applicationContext)

        // KEEP (không UPDATE) để không reset lịch 17:30 mỗi lần mở app.
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            ReminderWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            ReminderWorker.buildPeriodicRequest()
        )
    }

    /** minSdk = 24 nên NotificationChannel chỉ tồn tại từ API 26. */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_TRACKING, CHANNEL_TRACKING_NAME, NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, CHANNEL_REMINDER_NAME, NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
}
