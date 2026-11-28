package com.example.wellstride.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val stepDelta: Int = 0,
    val isGpsPoint: Boolean = true
)

interface LocationSource {
    fun track(): Flow<TrackPoint>
}

private const val GPS_INTERVAL_MILLIS = 2_000L
private const val STEP_ACCURACY_SENTINEL = Float.MAX_VALUE
private const val STEP_DELTA_PER_EVENT = 1
private const val TAG = "RealGpsSource"

/**
 * FusedLocation + `TYPE_STEP_DETECTOR`. Sự kiện bước chân phát riêng (không kèm toạ độ)
 * để `TrackingService` vẫn nhận được bước chân khi mất GPS > 10 giây và chạy Fallback.
 *
 * Mọi mốc thời gian dùng `SystemClock.elapsedRealtime()` cho **cả** GPS lẫn step event,
 * để cửa sổ 4 s / 10 s không lệch hệ quy chiếu.
 */
class RealGpsSource(context: Context) : LocationSource {

    private val appContext: Context = context.applicationContext

    override fun track(): Flow<TrackPoint> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(appContext)
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

        val locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    trySend(
                        TrackPoint(
                            lat = location.latitude,
                            lon = location.longitude,
                            accuracyMeters = location.accuracy,
                            timestampMillis = SystemClock.elapsedRealtime(),
                            stepDelta = 0,
                            isGpsPoint = true
                        )
                    )
                }
            }
        }

        val stepListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_STEP_DETECTOR) return
                trySend(
                    TrackPoint(
                        lat = 0.0,
                        lon = 0.0,
                        accuracyMeters = STEP_ACCURACY_SENTINEL,
                        timestampMillis = SystemClock.elapsedRealtime(),
                        stepDelta = STEP_DELTA_PER_EVENT,
                        isGpsPoint = false
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        // Thiếu quyền hoặc thiếu cảm biến không được ném ra ngoài callbackFlow.
        val started = runCatching {
            client.requestLocationUpdates(
                LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, GPS_INTERVAL_MILLIS).build(),
                locationCallback,
                // play-services-location 21.4.0 không nhận null looper nữa: callbackFlow
                // chạy trên Dispatchers.Default (thread không có Looper) nên phải chỉ định rõ.
                Looper.getMainLooper()
            )
            if (stepSensor != null && canReadActivityRecognition()) {
                sensorManager.registerListener(stepListener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        if (started.isFailure) {
            Log.w(TAG, "Không đăng ký được nguồn GPS/bước chân", started.exceptionOrNull())
            close()
        }

        awaitClose {
            runCatching { client.removeLocationUpdates(locationCallback) }
            runCatching { sensorManager?.unregisterListener(stepListener) }
        }
    }

    /** `ACTIVITY_RECOGNITION` chỉ tồn tại từ API 29; dưới đó không cần kiểm. */
    private fun canReadActivityRecognition(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
}
