package com.example.wellstride.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.wellstride.R
import com.example.wellstride.data.CoachFeedback
import com.example.wellstride.data.CoachFeedbackParser
import com.example.wellstride.data.RunSession
import com.example.wellstride.data.WeekSummary
import com.example.wellstride.domain.GoalType
import com.example.wellstride.service.GeoPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline

private const val DATE_PATTERN = "dd/MM/yyyy HH:mm"
private const val METERS_PER_KM = 1_000f

/** Cao 200 dp theo `plan/t21`; đủ thấy hình dáng tuyến mà không chiếm hết thẻ. */
private val ROUTE_MAP_HEIGHT = 200.dp

/** Lề (px) khi zoom vừa khung tuyến đường — để polyline không dính sát mép MapView. */
private const val ROUTE_FIT_PADDING_PX = 48

/** Zoom mặc định trước khi fit khung — dùng khi `MapView` chưa kịp có kích thước. */
private const val ROUTE_MAP_ZOOM = 16.0

/** Sentinel "không có thẻ nào mở" — dùng `Int` thay `Int?` để `rememberSaveable` lưu được. */
private const val NO_EXPANDED_SESSION = -1

/** osmdroid cần ≥ 2 điểm mới vẽ được đường. */
private const val MIN_ROUTE_POINTS = 2

private const val ROUTE_POINT_SEPARATOR = ";"
private const val ROUTE_COORD_SEPARATOR = ","
private const val ROUTE_COORD_PARTS = 2

/** Màn hình 3 (Spec §5.3): thẻ 7 ngày + danh sách buổi chạy + khung đánh giá AI gần nhất. */
@Composable
fun HistoryScreen(
    ui: RunUiState,
    history: List<RunSession>,
    weekSummary: WeekSummary,
    onDelete: (Int) -> Unit,
    onNavigateHome: () -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<Int?>(null) }
    // MỘT id duy nhất, không phải cờ `expanded` riêng từng thẻ: mỗi thẻ đang mở giữ một `MapView`
    // sống (native resource). Mở 3 thẻ = 3 MapView cùng tồn tại. Một id ⇒ tối đa 1 MapView.
    var expandedId by rememberSaveable { mutableStateOf(NO_EXPANDED_SESSION) }
    // Đang chờ AI thì chưa coi là rỗng: bản ghi vừa lưu sẽ xuất hiện ngay khi Room phát lại.
    val showEmptyState = history.isEmpty() && !ui.aiLoading

    Column(modifier = Modifier.fillMaxSize()) {
        HistoryHeader(contentPadding = contentPadding, onNavigateHome = onNavigateHome)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // `contentPadding` là tham số riêng (giống `innerPadding` của T12), không nằm trong
            // `modifier`; cộng thêm 16 dp để item cuối không bị gesture bar che.
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ui.aiLoading) {
                item(key = "ai-loading") { AiLoadingCard() }
            }
            ui.aiFeedback?.let { feedback ->
                item(key = "ai-feedback") { AiSummaryCard(feedback) }
            }
            if (showEmptyState) {
                item(key = "empty") { EmptyState() }
            } else if (history.isNotEmpty()) {
                item(key = "week") { WeekCard(weekSummary) }
                // `key = { it.id }`: thiếu key thì xoá một item sẽ làm các item khác nhảy vị trí.
                items(history, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        expanded = expandedId == session.id,
                        onToggle = {
                            expandedId = if (expandedId == session.id) {
                                NO_EXPANDED_SESSION
                            } else {
                                session.id
                            }
                        },
                        onDeleteClick = { pendingDeleteId = session.id }
                    )
                }
            }
        }
    }

    pendingDeleteId?.let { id ->
        DeleteConfirmDialog(
            onDismiss = { pendingDeleteId = null },
            onConfirm = {
                pendingDeleteId = null
                onDelete(id)
            }
        )
    }
}

@Composable
private fun HistoryHeader(contentPadding: PaddingValues, onNavigateHome: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                end = 8.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = 8.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.history_title),
            style = MaterialTheme.typography.headlineSmall
        )
        TextButton(onClick = onNavigateHome) {
            Text(stringResource(R.string.history_back_home))
        }
    }
}

@Composable
private fun DeleteConfirmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_delete_title)) },
        text = { Text(stringResource(R.string.history_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.history_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun AiLoadingCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.history_ai_loading),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun AiSummaryCard(feedback: CoachFeedback) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_ai_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.history_score, feedback.score),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            FeedbackLine(R.string.history_ai_summary, feedback.summary)
            FeedbackLine(R.string.history_ai_strength, feedback.strength)
            FeedbackLine(R.string.history_ai_improvement, feedback.improvement)
            FeedbackLine(R.string.history_ai_recovery, feedback.recoveryTip)
        }
    }
}

@Composable
private fun WeekCard(weekSummary: WeekSummary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.history_week_title),
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                WeekStat(
                    labelRes = R.string.history_week_km,
                    value = String.format(Locale.US, "%.1f", weekSummary.totalKm)
                )
                WeekStat(
                    labelRes = R.string.history_week_kcal,
                    value = weekSummary.totalCalories.toString()
                )
                WeekStat(
                    labelRes = R.string.history_week_sessions,
                    value = weekSummary.sessionCount.toString()
                )
            }
        }
    }
}

@Composable
private fun WeekStat(labelRes: Int, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyState() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.history_empty_icon),
                style = MaterialTheme.typography.displaySmall
            )
            Text(
                text = stringResource(R.string.history_empty),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SessionCard(
    session: RunSession,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val dateText = remember(session.dateMillis) { formatSessionDate(session.dateMillis) }
    // Chuỗi trong DB có thể do phiên bản cũ ghi → parser trả null thay vì ném, vẫn bọc thêm.
    val feedback = remember(session.aiFeedback) {
        runCatching { CoachFeedbackParser.parse(session.aiFeedback) }.getOrNull()
    }
    // Chỉ parse khi thẻ đang mở — bản ghi cũ có `routePoints = null` nên không tốn gì.
    val routePoints = remember(session.routePoints, expanded) {
        if (expanded) parseRoutePoints(session.routePoints) else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SessionHeaderRow(dateText = dateText, score = session.score)
            SessionMetricsLine(session = session)
            SessionActionRow(session = session, onDeleteClick = onDeleteClick)
            if (expanded) {
                SessionDetails(feedback = feedback)
                routePoints?.let { RouteMap(it) }
            }
        }
    }
}

@Composable
private fun SessionHeaderRow(dateText: String, score: Int?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = dateText, style = MaterialTheme.typography.titleSmall)
        Text(
            text = score
                ?.let { stringResource(R.string.history_score, it) }
                ?: stringResource(R.string.history_score_unknown),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SessionMetricsLine(session: RunSession) {
    Text(
        text = stringResource(
            R.string.history_item_metrics,
            formatKm(session.distanceMeters),
            formatElapsed(session.durationSeconds),
            // avgPace = 0f nghĩa là chưa đủ dữ liệu → "--:--", không in "0:00".
            formatPace(session.avgPace.takeIf { it > 0f })
        ),
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun SessionActionRow(session: RunSession, onDeleteClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(
                if (session.isGoalMet) R.string.history_goal_met else R.string.history_goal_missed
            ),
            style = MaterialTheme.typography.labelMedium,
            color = if (session.isGoalMet) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Text(
            text = formatTarget(session),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = onDeleteClick) {
            Text(stringResource(R.string.history_delete_button))
        }
    }
}

@Composable
private fun SessionDetails(feedback: CoachFeedback?) {
    if (feedback == null) {
        Text(
            text = stringResource(R.string.history_item_no_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        FeedbackLine(R.string.history_ai_summary, feedback.summary)
        FeedbackLine(R.string.history_ai_strength, feedback.strength)
        FeedbackLine(R.string.history_ai_improvement, feedback.improvement)
        FeedbackLine(R.string.history_ai_recovery, feedback.recoveryTip)
    }
}

@Composable
private fun FeedbackLine(labelRes: Int, value: String) {
    Column {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun formatTarget(session: RunSession): String {
    val type = GoalType.entries.firstOrNull { it.name == session.targetType }
    val value = session.targetValue
    return when (type) {
        GoalType.DISTANCE -> stringResource(
            R.string.history_target_distance,
            String.format(Locale.US, "%.1f", value)
        )
        GoalType.TIME -> stringResource(
            R.string.history_target_time,
            String.format(Locale.US, "%.0f", value)
        )
        GoalType.PACE -> stringResource(
            R.string.history_target_pace,
            String.format(Locale.US, "%.1f", value)
        )
        null -> stringResource(R.string.history_target_unknown, session.targetType)
    }
}

private fun formatKm(distanceMeters: Float): String =
    String.format(Locale.US, "%.2f", distanceMeters / METERS_PER_KM)

private fun formatSessionDate(dateMillis: Long): String =
    SimpleDateFormat(DATE_PATTERN, Locale.US).format(Date(dateMillis))

/**
 * Bản đồ nhỏ vẽ lại tuyến đường của buổi chạy đã lưu.
 *
 * Dùng lại [WELLSTRIDE_MAPNIK] của `ActiveRunScreen`, **không** dùng `TileSourceFactory.MAPNIK`:
 * policy đó bật `FLAG_USER_AGENT_NORMALIZED` nên osmdroid gửi `packageName/versionCode` và
 * OpenStreetMap trả ảnh 403 — bản đồ ở đây sẽ thành 90 ô "Access blocked" trong khi bản đồ ở
 * `ActiveRunScreen` vẫn đẹp (đúng lỗi đã sửa ở T03-FIX).
 *
 * `MapView` giữ native resource và Compose **không** tự gọi `onDetach()`. Ở đây nó còn nằm trong
 * `LazyColumn` nên bị dispose mỗi lần cuộn ra khỏi màn hình — thiếu `DisposableEffect` là rò rỉ
 * thật, không phải rò rỉ lý thuyết.
 *
 * `setMultiTouchControls(false)` là **cố ý**: bản đồ nằm trong danh sách cuộn dọc, bật cử chỉ sẽ
 * nuốt thao tác cuộn của `LazyColumn`. Đây là ảnh xem lại tuyến, không phải bản đồ điều hướng.
 */
@Composable
private fun RouteMap(points: List<GeoPoint>) {
    val polyline = remember { Polyline() }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    val fitState = remember { RouteFitState() }

    DisposableEffect(Unit) {
        onDispose {
            mapView?.onDetach()
            mapView = null
        }
    }

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROUTE_MAP_HEIGHT)
            .clipToBounds(),
        factory = { context ->
            MapView(context).apply {
                setTileSource(WELLSTRIDE_MAPNIK)
                setMultiTouchControls(false)
                // Tâm + zoom mặc định ngay từ đầu: `zoomToBoundingBox` bên dưới chỉ chạy được sau
                // khi view có kích thước, nên nếu nó bị bỏ qua thì bản đồ vẫn ở đúng khu vực.
                controller.setZoom(ROUTE_MAP_ZOOM)
                controller.setCenter(OsmGeoPoint(points.first().lat, points.first().lon))
                overlays.add(polyline)
                mapView = this
            }
        },
        update = { view ->
            polyline.setPoints(points.map { OsmGeoPoint(it.lat, it.lon) })
            // Chỉ fit MỘT lần cho mỗi MapView — recomposition không được kéo bản đồ về.
            if (!fitState.applied) {
                fitState.applied = true
                // BẮT BUỘC `post`: `update` chạy trong `onAttachedToWindow`, lúc đó view còn
                // width/height = 0 và `zoomToBoundingBox` quay vô hạn trong
                // `Projection.getCloserPixel` → ANR "Input dispatching timed out" (đã gặp thật).
                view.post {
                    if (view.width > 0 && view.height > 0) {
                        view.zoomToBoundingBox(boundingBoxOf(points), false, ROUTE_FIT_PADDING_PX)
                    }
                    view.invalidate()
                }
            }
            view.invalidate()
        }
    )
}

/** Nhớ đã fit khung chưa — object thường để không kích hoạt recomposition (giống `CenterState`). */
private class RouteFitState {
    var applied = false
}

private fun boundingBoxOf(points: List<GeoPoint>): BoundingBox = BoundingBox(
    points.maxOf { it.lat },
    points.maxOf { it.lon },
    points.minOf { it.lat },
    points.minOf { it.lon }
)

/**
 * Giải mã `"lat,lng;lat,lng;..."`. Trả `null` khi rỗng, hỏng, hoặc ít hơn [MIN_ROUTE_POINTS]
 * điểm hợp lệ — mọi bản ghi trước T21 đều có `routePoints = null`, và cột này có thể bị sửa
 * thành chuỗi rác, cả hai đều phải ẩn bản đồ thay vì crash.
 */
private fun parseRoutePoints(raw: String?): List<GeoPoint>? {
    if (raw.isNullOrBlank()) return null
    val points = runCatching {
        raw.split(ROUTE_POINT_SEPARATOR).mapNotNull { pair ->
            val parts = pair.split(ROUTE_COORD_SEPARATOR)
            if (parts.size != ROUTE_COORD_PARTS) return@mapNotNull null
            val lat = parts[0].trim().toDoubleOrNull() ?: return@mapNotNull null
            val lon = parts[1].trim().toDoubleOrNull() ?: return@mapNotNull null
            // NaN không thoả `in` nên cũng bị loại ở đây.
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
            GeoPoint(lat, lon)
        }
    }.getOrNull() ?: return null
    return points.takeIf { it.size >= MIN_ROUTE_POINTS }
}
