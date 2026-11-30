package com.example.wellstride.ui

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.wellstride.R
import com.example.wellstride.data.RunSession
import com.example.wellstride.domain.DistanceGoal
import com.example.wellstride.domain.GoalType
import com.example.wellstride.domain.PaceGoal
import com.example.wellstride.domain.RunGoal
import com.example.wellstride.domain.TimeGoal
import java.util.Locale

/** Nhấn giữ logo đủ lâu mới mở Demo Mode — không có nút hiển thị nào khác. */
private const val DEMO_HOLD_MILLIS = 3_000L

private const val WEIGHT_MIN_KG = 20f
private const val WEIGHT_MAX_KG = 200f

private const val DISTANCE_MIN_KM = 0.5f
private const val DISTANCE_MAX_KM = 50f
private const val TIME_MIN_MINUTES = 5f
private const val TIME_MAX_MINUTES = 300f
private const val PACE_MIN_MIN_PER_KM = 3f
private const val PACE_MAX_MIN_PER_KM = 15f

private fun boundsFor(type: GoalType): ClosedFloatingPointRange<Float> = when (type) {
    GoalType.DISTANCE -> DISTANCE_MIN_KM..DISTANCE_MAX_KM
    GoalType.TIME -> TIME_MIN_MINUTES..TIME_MAX_MINUTES
    GoalType.PACE -> PACE_MIN_MIN_PER_KM..PACE_MAX_MIN_PER_KM
}

private fun targetLabelRes(type: GoalType): Int = when (type) {
    GoalType.DISTANCE -> R.string.home_target_label_distance
    GoalType.TIME -> R.string.home_target_label_time
    GoalType.PACE -> R.string.home_target_label_pace
}

private fun targetErrorRes(type: GoalType): Int = when (type) {
    GoalType.DISTANCE -> R.string.home_target_error_distance
    GoalType.TIME -> R.string.home_target_error_time
    GoalType.PACE -> R.string.home_target_error_pace
}

private fun goalTypeLabelRes(type: GoalType): Int = when (type) {
    GoalType.DISTANCE -> R.string.home_goal_distance
    GoalType.TIME -> R.string.home_goal_time
    GoalType.PACE -> R.string.home_goal_pace
}

private fun goalOf(type: GoalType, value: Float): RunGoal = when (type) {
    GoalType.DISTANCE -> DistanceGoal(value)
    GoalType.TIME -> TimeGoal(value)
    GoalType.PACE -> PaceGoal(value)
}

/** Bỏ mọi ký tự không phải số; chỉ cho tối đa một dấu thập phân. */
private fun sanitizeNumeric(raw: String): String {
    val out = StringBuilder()
    var hasSeparator = false
    for (ch in raw) {
        when {
            ch.isDigit() -> out.append(ch)
            (ch == '.' || ch == ',') && !hasSeparator -> {
                out.append('.')
                hasSeparator = true
            }
        }
    }
    return out.toString()
}

/**
 * `60.0` → `"60"`, `5.5` → `"5.5"` (luôn dùng dấu chấm, không phụ thuộc locale máy).
 *
 * Dưới 1 km phải giữ **2 chữ số thập phân**: gợi ý `0.55` (+10 % của mục tiêu 0.5 km) mà in
 * `"%.1f"` thì thành `0.6` — người dùng thấy và bấm "Áp dụng gợi ý" là thành +20 %, đúng cái
 * `RunViewModel.withSaneNextGoal` vừa kẹp xuống. Hàm này dùng cho CẢ hiển thị và `targetInput`
 * nên sửa một chỗ là cả hai khớp nhau.
 */
private fun formatNumber(value: Float): String = when {
    value == value.toInt().toFloat() -> value.toInt().toString()
    // `toString()` của Float là biểu diễn NGẮN NHẤT mà vẫn round-trip: 0.55 → "0.55",
    // 0.105 → "0.105". Không dùng "%.2f" vì 0.105 in ra "0.10" → người dùng thấy lại đúng
    // mục tiêu cũ (0.1 km) và bấm Áp dụng là mất luôn mức tăng +5 %.
    value < 1f -> value.toString()
    else -> String.format(Locale.US, "%.1f", value)
}

/**
 * Màn hình thiết lập: chọn mục tiêu, chỉnh cân nặng, áp dụng gợi ý AI 1 chạm,
 * và mở Demo Mode ẩn bằng cách **nhấn giữ logo đủ 3 giây**.
 *
 * Không gọi `startForegroundService` — việc đó tập trung ở `MainActivity` (T10);
 * màn hình này chỉ phát callback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    ui: RunUiState,
    latestSession: RunSession?,
    hasLocationPermission: Boolean,
    isApproximateLocationOnly: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onStart: (RunGoal) -> Unit,
    onWeightChange: (Float) -> Unit,
    onStartDemo: () -> Unit,
    onSimulateReminder: () -> Unit,
    onNavigateHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Lưu tên enum dạng String để rememberSaveable chắc chắn khôi phục được sau khi xoay.
    var goalTypeName by rememberSaveable { mutableStateOf(GoalType.DISTANCE.name) }
    var targetInput by rememberSaveable { mutableStateOf("") }
    var showWeightDialog by rememberSaveable { mutableStateOf(false) }
    var weightInput by rememberSaveable { mutableStateOf("") }
    var showDemoSheet by rememberSaveable { mutableStateOf(false) }

    val goalType = GoalType.entries.firstOrNull { it.name == goalTypeName } ?: GoalType.DISTANCE
    val targetValue = targetInput.toFloatOrNull()
    val isTargetValid = targetValue != null && targetValue in boundsFor(goalType)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Nhấn giữ đủ 3 giây mới mở Demo Mode (đo thật, không dùng onLongPress ~500ms).
            Text(
                text = stringResource(R.string.home_logo),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val pressedAt = SystemClock.uptimeMillis()
                            val released = tryAwaitRelease()
                            val held = SystemClock.uptimeMillis() - pressedAt
                            if (released && held >= DEMO_HOLD_MILLIS) showDemoSheet = true
                        }
                    )
                }
            )
            OutlinedButton(
                onClick = {
                    weightInput = formatNumber(ui.weightKg)
                    showWeightDialog = true
                }
            ) {
                Text(stringResource(R.string.home_weight_button, formatNumber(ui.weightKg)))
            }
        }

        TextButton(onClick = onNavigateHistory) {
            Text(stringResource(R.string.home_history_button))
        }

        if (!hasLocationPermission) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.home_location_required),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onOpenSettings) {
                        Text(stringResource(R.string.home_open_settings))
                    }
                }
            }
        }

        if (isApproximateLocationOnly) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.home_approximate_warning),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = onRequestPermissions) {
                        Text(stringResource(R.string.home_request_exact_location))
                    }
                }
            }
        }

        // Thẻ gợi ý chỉ hiện khi có ĐỦ cả loại lẫn giá trị — DB rỗng thì ẩn hoàn toàn.
        val suggestedType = latestSession?.nextGoalType
            ?.let { name -> GoalType.entries.firstOrNull { it.name == name } }
        val suggestedValue = latestSession?.nextGoalValue
        if (suggestedType != null && suggestedValue != null) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.home_suggestion_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(
                            R.string.home_suggestion_body,
                            stringResource(goalTypeLabelRes(suggestedType)),
                            formatNumber(suggestedValue)
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(
                        onClick = {
                            goalTypeName = suggestedType.name
                            targetInput = formatNumber(suggestedValue)
                        }
                    ) {
                        Text(stringResource(R.string.home_suggestion_apply))
                    }
                }
            }
        }

        Text(
            stringResource(R.string.home_goal_type_label),
            style = MaterialTheme.typography.titleMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalType.entries.forEach { type ->
                FilterChip(
                    selected = goalType == type,
                    onClick = {
                        // Đổi loại thì XOÁ giá trị đã nhập — tránh "5 km" thành "5 phút".
                        if (goalType != type) {
                            goalTypeName = type.name
                            targetInput = ""
                        }
                    },
                    label = { Text(stringResource(goalTypeLabelRes(type))) }
                )
            }
        }

        OutlinedTextField(
            value = targetInput,
            onValueChange = { targetInput = sanitizeNumeric(it) },
            label = { Text(stringResource(targetLabelRes(goalType))) },
            singleLine = true,
            isError = targetInput.isNotBlank() && !isTargetValid,
            supportingText = {
                if (targetInput.isNotBlank() && !isTargetValid) {
                    Text(stringResource(targetErrorRes(goalType)))
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (goalType == GoalType.TIME) KeyboardType.Number
                else KeyboardType.Decimal
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { targetValue?.let { onStart(goalOf(goalType, it)) } },
            enabled = hasLocationPermission && isTargetValid,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.home_start_button))
        }
    }

    if (showWeightDialog) {
        val newWeight = weightInput.toFloatOrNull()
        val isWeightValid = newWeight != null && newWeight in WEIGHT_MIN_KG..WEIGHT_MAX_KG
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text(stringResource(R.string.home_weight_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = sanitizeNumeric(it) },
                    label = { Text(stringResource(R.string.home_weight_label)) },
                    singleLine = true,
                    isError = weightInput.isNotBlank() && !isWeightValid,
                    supportingText = {
                        if (weightInput.isNotBlank() && !isWeightValid) {
                            Text(stringResource(R.string.home_weight_error))
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        newWeight?.let(onWeightChange)
                        showWeightDialog = false
                    },
                    enabled = isWeightValid
                ) { Text(stringResource(R.string.common_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showWeightDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showDemoSheet) {
        ModalBottomSheet(onDismissRequest = { showDemoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(R.string.home_demo_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Button(
                    onClick = {
                        showDemoSheet = false
                        onStartDemo()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.home_demo_run)) }
                OutlinedButton(
                    onClick = {
                        showDemoSheet = false
                        onSimulateReminder()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.home_demo_reminder)) }
                TextButton(
                    onClick = { showDemoSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.home_demo_close)) }
            }
        }
    }
}
