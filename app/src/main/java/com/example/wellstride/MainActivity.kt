package com.example.wellstride

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.wellstride.data.RunSession
import com.example.wellstride.data.WeekSummary
import com.example.wellstride.domain.DistanceGoal
import com.example.wellstride.domain.RunGoal
import com.example.wellstride.service.RunState
import com.example.wellstride.service.TrackingService
import com.example.wellstride.ui.RunUiState
import com.example.wellstride.ui.RunViewModel
import com.example.wellstride.ui.theme.WellStrideTheme
import java.util.Locale

/** Mục tiêu mặc định của nút Start ở placeholder — T11 sẽ thay bằng bộ chọn mục tiêu. */
private const val DEFAULT_GOAL_KM = 5f

/** Khớp `TrackingService.DEMO_GOAL_DISTANCE_KM`; `ACTION_START_DEMO` không cần extra. */
private const val DEMO_GOAL_KM = 0.1f

private enum class Screen { HOME, ACTIVE, HISTORY }

/** Trạng thái 4 quyền runtime, đọc lại mỗi lần `ON_RESUME`. */
private data class PermissionState(
    val fineLocation: Boolean,
    val coarseLocation: Boolean,
    val activityRecognition: Boolean,
    val notifications: Boolean
) {
    /** COARSE cũng đủ để chạy — quãng đường sẽ kém chính xác. */
    val hasLocation: Boolean get() = fineLocation || coarseLocation

    /** Android 12+ cho phép người dùng chỉ cấp vị trí gần đúng. */
    val isApproximateOnly: Boolean get() = coarseLocation && !fineLocation
}

private fun isGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun readPermissions(context: Context): PermissionState = PermissionState(
    fineLocation = isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION),
    coarseLocation = isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION),
    // Dưới API 29 quyền này không tồn tại → coi như đã có.
    activityRecognition = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        isGranted(context, Manifest.permission.ACTIVITY_RECOGNITION),
    // Dưới API 33 thông báo không cần quyền runtime → coi như đã có.
    notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WellStrideTheme {
                WellStrideRoot()
            }
        }
    }
}

@Composable
private fun WellStrideRoot() {
    val context = LocalContext.current
    // MainActivity là nơi DUY NHẤT giữ Context; RunViewModel cố tình không có.
    val container = remember(context) { (context.applicationContext as WellStrideApp).container }
    val factory = remember(container) {
        viewModelFactory {
            initializer {
                RunViewModel(
                    repository = container.runRepository,
                    coach = container.aiCoachProvider,
                    prefs = container.userPrefs,
                    holder = container.trackingStateHolder
                )
            }
        }
    }
    // viewModel(factory = …) để xoay màn hình không mất state.
    val viewModel: RunViewModel = viewModel(factory = factory)

    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val weekSummary by viewModel.weekSummary.collectAsStateWithLifecycle()

    var permissions by remember { mutableStateOf(readPermissions(context)) }
    // Quay lại từ App Settings phải thấy nút Start mở khoá ngay, không cần restart app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permissions = readPermissions(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions = readPermissions(context) }

    var screen by remember { mutableStateOf(Screen.HOME) }
    LaunchedEffect(ui.tracking.runState, ui.suggestDiscard) {
        when (ui.tracking.runState) {
            // Mở lại từ notification khi đang chạy vẫn vào đúng màn.
            RunState.RUNNING, RunState.PAUSED -> screen = Screen.ACTIVE
            RunState.FINISHED -> if (!ui.suggestDiscard) screen = Screen.HISTORY
            RunState.IDLE -> screen = Screen.HOME
        }
    }

    fun requestMissingPermissions() {
        val wanted = buildList {
            if (!permissions.hasLocation) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !permissions.activityRecognition) {
                add(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.notifications) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (wanted.isNotEmpty()) permissionLauncher.launch(wanted.toTypedArray())
    }

    fun startRun(goal: RunGoal) {
        viewModel.startRun(goal)
        // Thiếu 2 putExtra là service bỏ qua (goalFromIntent trả null) và KHÔNG có gì xảy ra.
        ContextCompat.startForegroundService(
            context,
            Intent(context, TrackingService::class.java)
                .setAction(TrackingService.ACTION_START)
                .putExtra(TrackingService.EXTRA_GOAL_TYPE, goal.type.name)
                .putExtra(TrackingService.EXTRA_GOAL_VALUE, goal.targetValue)
        )
        screen = Screen.ACTIVE
    }

    fun startDemo() {
        viewModel.startRun(DistanceGoal(DEMO_GOAL_KM), isDemo = true)
        ContextCompat.startForegroundService(
            context,
            Intent(context, TrackingService::class.java)
                .setAction(TrackingService.ACTION_START_DEMO)
        )
        screen = Screen.ACTIVE
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        when (screen) {
            Screen.HOME -> PlaceholderHome(
                ui = ui,
                permissions = permissions,
                onStart = ::startRun,
                onStartDemo = ::startDemo,
                onOpenHistory = { screen = Screen.HISTORY },
                onRequestPermissions = ::requestMissingPermissions,
                onOpenAppSettings = { context.openAppSettings() },
                modifier = Modifier.padding(innerPadding)
            )

            Screen.ACTIVE -> PlaceholderActive(
                ui = ui,
                onPause = viewModel::pauseRun,
                onResume = viewModel::resumeRun,
                onFinish = viewModel::finishRun,
                onDiscard = viewModel::discardRun,
                modifier = Modifier.padding(innerPadding)
            )

            Screen.HISTORY -> PlaceholderHistory(
                ui = ui,
                history = history,
                weekSummary = weekSummary,
                onDelete = viewModel::deleteRun,
                onBack = { screen = Screen.HOME },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

// ---------- Placeholder cho 3 màn hình — T11/T12/T13 sẽ thay bằng file riêng ----------

@Composable
private fun PlaceholderHome(
    ui: RunUiState,
    permissions: PermissionState,
    onStart: (RunGoal) -> Unit,
    onStartDemo: () -> Unit,
    onOpenHistory: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("WellStride", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Mục tiêu mặc định: ${DEFAULT_GOAL_KM.toInt()} km",
            style = MaterialTheme.typography.bodyMedium
        )

        // Nhánh 1: từ chối Location hoàn toàn → chặn Start.
        if (!permissions.hasLocation) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "WellStride cần quyền vị trí để đo quãng đường. Hãy cấp quyền trong Cài đặt ứng dụng.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onOpenAppSettings) { Text("Mở Cài đặt ứng dụng") }
                }
            }
        }

        // Nhánh 2: chỉ có COARSE → vẫn chạy, kèm cảnh báo.
        if (permissions.isApproximateOnly) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Bạn đang bật vị trí gần đúng, quãng đường có thể sai lệch",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = onRequestPermissions) {
                        Text("Yêu cầu vị trí chính xác")
                    }
                }
            }
        }

        // Nhánh 3: thiếu ACTIVITY_RECOGNITION → vẫn chạy (số bước = 0).
        if (!permissions.activityRecognition) {
            Text(
                "Chưa cấp quyền nhận diện hoạt động — vẫn chạy được nhưng không đếm bước chân.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = onRequestPermissions) { Text("Cấp quyền nhận diện hoạt động") }
        }

        // Nhánh 4: thiếu POST_NOTIFICATIONS → vẫn chạy, chỉ mất thông báo nhắc nhở.
        if (!permissions.notifications) {
            Text(
                "Chưa cấp quyền thông báo — app vẫn chạy, chỉ không hiện thông báo nhắc nhở.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = onRequestPermissions) { Text("Cấp quyền thông báo") }
        }

        Button(
            onClick = { onStart(DistanceGoal(DEFAULT_GOAL_KM)) },
            enabled = permissions.hasLocation,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Bắt đầu chạy") }

        OutlinedButton(
            onClick = onStartDemo,
            enabled = permissions.hasLocation,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Chạy mô phỏng (Demo)") }

        TextButton(onClick = onOpenHistory) { Text("Lịch sử chạy") }
    }
}

@Composable
private fun PlaceholderActive(
    ui: RunUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Đang chạy", style = MaterialTheme.typography.headlineSmall)
        Text("Trạng thái: ${ui.tracking.runState}")
        Text("Quãng đường: ${String.format(Locale.US, "%.2f", ui.tracking.distanceMeters / 1000f)} km")
        Text("Thời gian: ${formatDuration(ui.tracking.durationSeconds)}")
        Text("Bước chân: ${ui.tracking.steps}")
        Text("Calo: ${ui.tracking.calories}")
        ui.tracking.coachBanner?.let { Text("Coach: $it", style = MaterialTheme.typography.bodyMedium) }

        HorizontalDivider()

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ui.tracking.runState == RunState.PAUSED) {
                Button(onClick = onResume) { Text("Tiếp tục") }
            } else {
                Button(onClick = onPause) { Text("Tạm dừng") }
            }
            Button(onClick = onFinish) { Text("Kết thúc") }
        }
        OutlinedButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) { Text("Huỷ buổi chạy") }
    }
}

@Composable
private fun PlaceholderHistory(
    ui: RunUiState,
    history: List<RunSession>,
    weekSummary: WeekSummary,
    onDelete: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lịch sử chạy", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onBack) { Text("Trang chủ") }
        }

        Text(
            "7 ngày: ${String.format(Locale.US, "%.2f", weekSummary.totalKm)} km · " +
                "${weekSummary.totalCalories} calo · ${weekSummary.sessionCount} buổi",
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodyMedium
        )

        if (ui.aiLoading) {
            Text(
                "Đang phân tích buổi chạy…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        // innerPadding đã nằm trong `modifier` → item cuối không bị gesture bar che.
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(history, key = { it.id }) { session ->
                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${String.format(Locale.US, "%.2f", session.distanceMeters / 1000f)} km · " +
                                "${formatDuration(session.durationSeconds)} · ${session.calories} calo",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "Mục tiêu ${session.targetType} ${session.targetValue} · " +
                                if (session.isGoalMet) "Đạt" else "Chưa đạt",
                            style = MaterialTheme.typography.bodySmall
                        )
                        session.score?.let {
                            Text("Điểm AI: $it", style = MaterialTheme.typography.bodySmall)
                        }
                        if (session.aiFeedback.isNotBlank()) {
                            Text(session.aiFeedback, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onDelete(session.id) }) { Text("Xoá") }
                    }
                }
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
