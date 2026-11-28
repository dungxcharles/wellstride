package com.example.wellstride.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Tuỳ chọn người dùng. Là **interface** (khác Spec, cố ý) để `RunViewModel` test được
 * trên JVM không cần Robolectric — ràng buộc #2 của dự án.
 */
interface UserPrefs {
    var weightKg: Float
    var lastNotifiedMillis: Long?
}

class SharedPrefsUserPrefs(context: Context) : UserPrefs {

    // applicationContext để không giữ Activity → không leak.
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var weightKg: Float
        get() = prefs.getFloat(KEY_WEIGHT_KG, DEFAULT_WEIGHT_KG)
        set(value) {
            prefs.edit().putFloat(KEY_WEIGHT_KG, value).apply()
        }

    /** SharedPreferences không lưu được `null` → dùng [NO_NOTIFICATION] làm sentinel. */
    override var lastNotifiedMillis: Long?
        get() = prefs.getLong(KEY_LAST_NOTIFIED, NO_NOTIFICATION).takeIf { it != NO_NOTIFICATION }
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_LAST_NOTIFIED)
            } else {
                editor.putLong(KEY_LAST_NOTIFIED, value)
            }
            editor.apply()
        }

    private companion object {
        const val PREFS_NAME = "wellstride_prefs"
        const val KEY_WEIGHT_KG = "weight_kg"
        const val KEY_LAST_NOTIFIED = "last_notified_millis"
        const val DEFAULT_WEIGHT_KG = 60f
        const val NO_NOTIFICATION = -1L
    }
}
