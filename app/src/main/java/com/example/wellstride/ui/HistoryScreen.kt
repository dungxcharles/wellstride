package com.example.wellstride.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.wellstride.R
import com.example.wellstride.data.CoachFeedback
import com.example.wellstride.data.CoachFeedbackParser
import com.example.wellstride.data.RunSession
import com.example.wellstride.data.WeekSummary
import com.example.wellstride.domain.GoalType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DATE_PATTERN = "dd/MM/yyyy HH:mm"
private const val METERS_PER_KM = 1_000f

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
private fun SessionCard(session: RunSession, onDeleteClick: () -> Unit) {
    var expanded by rememberSaveable(session.id) { mutableStateOf(false) }
    val dateText = remember(session.dateMillis) { formatSessionDate(session.dateMillis) }
    // Chuỗi trong DB có thể do phiên bản cũ ghi → parser trả null thay vì ném, vẫn bọc thêm.
    val feedback = remember(session.aiFeedback) {
        runCatching { CoachFeedbackParser.parse(session.aiFeedback) }.getOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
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
