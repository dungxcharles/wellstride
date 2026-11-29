package com.example.wellstride.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/**
 * Đọc câu nhắc nhịp bằng tiếng Việt, có đường lui sang banner chữ.
 *
 * `TextToSpeech` khởi tạo **bất đồng bộ**: `speak()` gọi trước khi `onInit` trả
 * `SUCCESS` sẽ im lặng hoàn toàn mà không báo lỗi. Vì vậy mọi lần `speak()` khi
 * chưa init xong — hoặc khi máy thiếu gói giọng `vi-VN` — đều chuyển sang
 * [onBanner] để người dùng vẫn thấy câu nhắc.
 */
class VoiceCoach(
    context: Context,
    private val onBanner: (String) -> Unit
) {

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var languageOk = false
    private var isShutdown = false

    /** `false` khi máy thiếu gói giọng tiếng Việt — khi đó mọi câu nhắc đi qua banner. */
    val isLanguageAvailable: Boolean get() = languageOk

    init {
        // applicationContext để không giữ Activity.
        tts = TextToSpeech(context.applicationContext) { status -> onInit(status) }
    }

    private fun onInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            Log.w(TAG, "TTS khởi tạo thất bại (status=$status) — dùng banner")
            languageOk = false
            isInitialized = true
            return
        }
        // Locale.forLanguageTag thay cho constructor Locale("vi","VN") đã deprecated.
        val viLocale = Locale.forLanguageTag("vi-VN")
        runCatching { engine.language = viLocale }
        val available = runCatching { engine.isLanguageAvailable(viLocale) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        languageOk = available >= TextToSpeech.LANG_AVAILABLE
        if (languageOk) {
            Log.i(TAG, "TTS tiếng Việt sẵn sàng (isLanguageAvailable=$available)")
        } else {
            Log.w(TAG, "Thiếu gói giọng vi-VN (isLanguageAvailable=$available) — dùng banner")
        }
        isInitialized = true
    }

    fun speak(text: String) {
        if (isShutdown) return
        val engine = tts
        if (!isInitialized || !languageOk || engine == null) {
            onBanner(text)
            return
        }
        val result = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            Log.w(TAG, "speak() thất bại (result=$result) — dùng banner")
            onBanner(text)
        }
    }

    /** Gọi đúng 1 lần trong `TrackingService.onDestroy()`. */
    fun shutdown() {
        if (isShutdown) {
            Log.w(TAG, "shutdown() gọi lần 2 — bỏ qua")
            return
        }
        isShutdown = true
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }

    private companion object {
        private const val TAG = "VoiceCoach"
        private const val UTTERANCE_ID = "wellstride_coach"
    }
}
