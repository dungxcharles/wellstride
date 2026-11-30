package com.example.wellstride.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.wellstride.R
import com.example.wellstride.domain.GoalType
import com.example.wellstride.service.RunState
import java.util.Locale
import kotlin.math.roundToInt
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline

private const val MAP_ZOOM = 17.0
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val PERCENT_FULL = 100f
private const val PLACEHOLDER_PACE = "--:--"

/** Tâm mặc định khi chưa có điểm GPS nào (Hà Nội) — tránh mở bản đồ giữa Đại Tây Dương. */
private val HANOI_CENTER = OsmGeoPoint(21.0285, 105.8542)

/**
 * TileSourceFactory.MAPNIK bật FLAG_USER_AGENT_NORMALIZED, nên TileDownloader LUÔN gửi
 * "packageName/versionCode" và bỏ qua Configuration.userAgentValue — UA đó bị OpenStreetMap
 * chặn (ảnh 403 "Access blocked"). Giữ nguyên policy của MAPNIK nhưng BỎ cờ chuẩn hoá để UA
 * cấu hình trong WellStrideApp được gửi thật.
 * Tên khác "Mapnik" để không đọc lại cache tile 403 đã lưu (hạn cache 7 ngày).
 */
internal val WELLSTRIDE_MAPNIK = XYTileSource(
    "MapnikWellStride",
    0,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors",
    TileSourcePolicy(
        2,
        TileSourcePolicy.FLAG_NO_BULK or
            TileSourcePolicy.FLAG_NO_PREVENTIVE or
            TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL
    )
)

private val PACE_ON_TARGET_COLOR = Color(0xFF2E7D32)
private val PACE_SLOWER_COLOR = Color(0xFFEF6C00)

/**
 * Nhớ toạ độ đã center lần trước — object thường để không kích hoạt recomposition.
 *
 * Khởi tạo `Double.NaN` chứ **không** `null`: ở lần `update` đầu tiên với `routePoints` rỗng thì
 * `last` = `null`, và `null != null` là `false` nên `setCenter` sẽ không bao giờ chạy — bản đồ
 * kẹt ở tâm mặc định của osmdroid. `NaN != null` là `true` nên lần đầu luôn set; sau đó giá trị
 * được gán lại thành `null` nên các lần sau (vẫn rỗng) không set nữa → pan được.
 */
private class CenterState {
    var lat: Double? = Double.NaN
    var lon: Double? = Double.NaN
}

/** `null`/không hữu hạn/≤ 0 → `--:--`; ngược lại `m:ss`. Không bao giờ trả `0:00`. */
internal fun formatPace(paceMinPerKm: Float?): String {
    if (paceMinPerKm == null || !paceMinPerKm.isFinite() || paceMinPerKm <= 0f) {
        return PLACEHOLDER_PACE
    }
    val totalSeconds = (paceMinPerKm * SECONDS_PER_MINUTE).roundToInt()
    if (totalSeconds <= 0) return PLACEHOLDER_PACE
    return String.format(
        Locale.US,
        "%d:%02d",
        totalSeconds / SECONDS_PER_MINUTE,
        totalSeconds % SECONDS_PER_MINUTE
    )
}

/** `hh:mm:ss` khi ≥ 1 giờ, ngược lại `mm:ss`. */
internal fun formatElapsed(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / SECONDS_PER_HOUR
    val minutes = (safe % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = safe % SECONDS_PER_MINUTE
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Màn hình đang chạy: bản đồ osmdroid full-bleed ở nửa trên, lưới thông số ở nửa dưới.
 *
 * [innerPadding] là **tham số riêng** (không nằm trong `modifier`) vì bản đồ phải tràn
 * dưới status bar; chỉ lưới thông số và cụm nút mới nhận padding.
 *
 * [onBackRequest] chỉ được gọi **sau khi** người dùng xác nhận trong hộp thoại — phím
 * Back hệ thống không bao giờ thoát app trực tiếp.
 */
@Composable
fun ActiveRunScreen(
    ui: RunUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onBackRequest: () -> Unit,
    innerPadding: PaddingValues = PaddingValues()
) {
    val tracking = ui.tracking
    val layoutDirection = LocalLayoutDirection.current

    var mapView by remember { mutableStateOf<MapView?>(null) }
    val polyline = remember { Polyline() }
    // Không dùng State: ghi vào đây không được phép gây recomposition.
    val centerState = remember { CenterState() }

    var showBackDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    // Đặt lại khi cờ gợi ý đổi — người dùng bấm "Để sau" thì không hiện lại ngay.
    var suggestDismissed by remember(tracking.runState, ui.suggestDiscard) {
        mutableStateOf(false)
    }

    // osmdroid giữ native resource; Compose không tự gọi onDetach() → phải tự làm khi rời composition.
    DisposableEffect(Unit) {
        onDispose {
            mapView?.onDetach()
            mapView = null
        }
    }

    // MapView cần onResume/onPause theo vòng đời; observer phải được remove, nếu không sẽ tích luỹ.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler { showBackDialog = true }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                // factory chạy MỘT lần cho mỗi composition — không tạo MapView mỗi frame.
                factory = { context ->
                    MapView(context).apply {
                        setTileSource(WELLSTRIDE_MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(MAP_ZOOM)
                        overlays.add(polyline)
                        mapView = this
                    }
                },
                update = { view ->
                    val points = tracking.routePoints
                    // osmdroid cần ≥ 2 điểm mới vẽ được đường.
                    if (points.size >= 2) {
                        polyline.setPoints(points.map { OsmGeoPoint(it.lat, it.lon) })
                    }
                    // MapView mặc định tâm (0,0) → phải set tâm ngay cả khi chưa có điểm nào.
                    // Nhưng chỉ set khi điểm cuối ĐỔI: set mỗi tick 1 Hz sẽ kéo bản đồ về,
                    // người dùng không pan được.
                    val last = points.lastOrNull()
                    if (centerState.lat != last?.lat || centerState.lon != last?.lon) {
                        centerState.lat = last?.lat
                        centerState.lon = last?.lon
                        view.controller.setCenter(
                            if (last != null) OsmGeoPoint(last.lat, last.lon) else HANOI_CENTER
                        )
                    }
                    view.invalidate()
                }
            )

            tracking.coachBanner?.let { banner ->
                Text(
                    text = banner,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding()
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Lưới 2×2 thật: 2 Row × 2 ô, mỗi ô weight(1f) để nhãn dài không bị co.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell(
                    label = stringResource(R.string.active_stat_time),
                    value = formatElapsed(tracking.durationSeconds),
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = stringResource(R.string.active_stat_current_pace),
                    value = formatPace(tracking.currentPaceMinPerKm),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell(
                    label = stringResource(R.string.active_stat_average_pace),
                    value = formatPace(tracking.averagePaceMinPerKm),
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = stringResource(R.string.active_stat_calories),
                    value = tracking.calories.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            GoalProgress(ui = ui)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tracking.runState == RunState.PAUSED) {
                    Button(onClick = onResume) { Text(stringResource(R.string.active_resume)) }
                } else {
                    Button(onClick = onPause) { Text(stringResource(R.string.active_pause)) }
                }
                Button(onClick = onFinish) { Text(stringResource(R.string.active_finish)) }
                OutlinedButton(onClick = { showDiscardDialog = true }) {
                    Text(stringResource(R.string.active_discard))
                }
            }
        }
    }

    if (showBackDialog) {
        AlertDialog(
            onDismissRequest = { showBackDialog = false },
            title = { Text(stringResource(R.string.active_back_title)) },
            text = { Text(stringResource(R.string.active_back_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBackDialog = false
                        onBackRequest()
                    }
                ) { Text(stringResource(R.string.active_back_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showBackDialog = false }) {
                    Text(stringResource(R.string.active_stay))
                }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.active_discard_title)) },
            text = { Text(stringResource(R.string.active_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDiscard()
                    }
                ) { Text(stringResource(R.string.active_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.active_stay))
                }
            }
        )
    }

    if (ui.suggestDiscard && !suggestDismissed) {
        AlertDialog(
            onDismissRequest = { suggestDismissed = true },
            title = { Text(stringResource(R.string.active_suggest_discard_title)) },
            text = { Text(stringResource(R.string.active_suggest_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        suggestDismissed = true
                        onDiscard()
                    }
                ) { Text(stringResource(R.string.active_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { suggestDismissed = true }) {
                    Text(stringResource(R.string.active_suggest_discard_later))
                }
            }
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun GoalProgress(ui: RunUiState) {
    val goal = ui.tracking.goal ?: return
    val distance = ui.tracking.distanceMeters
    val duration = ui.tracking.durationSeconds
    val avgPace = ui.tracking.averagePaceMinPerKm

    if (goal.type == GoalType.PACE) {
        // Pace không có "phần trăm hoàn thành" — chỉ báo trạng thái nhịp.
        val onTarget = goal.isMet(distance, duration, avgPace)
        Text(
            text = goal.statusText(distance, duration, avgPace),
            color = if (onTarget) PACE_ON_TARGET_COLOR else PACE_SLOWER_COLOR,
            style = MaterialTheme.typography.titleMedium
        )
    } else {
        val percent = goal.progressPercent(distance, duration, avgPace)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = goal.statusText(distance, duration, avgPace),
                style = MaterialTheme.typography.bodyMedium
            )
            // Material3 1.4: overload nhận lambda; overload Float đã deprecated.
            LinearProgressIndicator(
                progress = { (percent / PERCENT_FULL).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
