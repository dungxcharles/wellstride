# Kế hoạch Triển khai Dự án (3 Ngày): WellStride — MVP + SOLID (OCP)

> **Mục tiêu:** Hoàn thành ứng dụng chạy bộ tích hợp AI chạy ổn định trên Android (`minSdk = 24`, `targetSdk = 37`), mã nguồn gọn gàng, dễ hiểu với người mới học lập trình di động, nhưng vẫn đảm bảo tính **Đóng–Mở (Open–Closed Principle)** để mở rộng dễ dàng mà không phải sửa code cũ.

---

## 1. Bối cảnh Kỹ thuật & Kiến trúc Tổng thể

### 1.1. Môi trường khớp Codebase hiện tại
* **Ngôn ngữ & UI:** Kotlin `2.2.10`, Jetpack Compose (BOM `2026.02.01`), Material 3.
* **Gradle & SDK:** AGP `9.5.2`, `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`.
* **Ràng buộc nền tảng bắt buộc:**
  * Bật `buildFeatures { buildConfig = true }` (AGP 8+/9+ tắt mặc định).
  * Dùng **KSP2** tương thích Kotlin `2.2.10` cho Room Compiler.
  * Hỗ trợ **Edge-to-Edge** (mọi màn hình dùng `Scaffold` + `innerPadding`) và **Predictive Back** trên `ActiveRunScreen`.
  * Bảo mật mức MVP: lưu `GEMINI_API_KEY` trong file `secrets.properties` (đã thêm vào `.gitignore`).

### 1.2. Bốn điểm mở rộng áp dụng Nguyên lý Đóng–Mở (OCP)
Thay vì tạo interface tràn lan hoặc dùng Hilt phức tạp, dự án dùng **Manual DI** gọn nhẹ trong `AppContainer.kt` và đặt đúng **4 lớp trừu tượng** tại 4 điểm có khả năng thay đổi/mở rộng cao nhất:

| Điểm mở rộng | Interface / Abstraction | Hiện thực trong bản MVP | Hướng mở rộng sau này (không sửa code cũ) |
| :--- | :--- | :--- | :--- |
| **1. Nguồn dữ liệu chạy** | `interface LocationSource` | `RealGpsSource` (GPS + Step Detector)<br>`DemoSimulationSource` (Giả lập 35s) | Thêm `TreadmillStepSource` (chạy máy trong nhà) hoặc `WearOsSource` mà không sửa `TrackingService`. |
| **2. Bộ não AI Coach** | `interface AiCoachProvider` | `GeminiCoachProvider` (Gemini API)<br>`OfflineRuleCoachProvider` (Fallback)<br>`SafeAiCoachProvider` (Decorator bọc fallback) | Chuyển sang `BackendProxyCoachProvider` (chuẩn công nghiệp) hoặc `GeminiNanoCoachProvider` mà không sửa `RunViewModel`. |
| **3. Loại mục tiêu** | `sealed interface RunGoal` | `DistanceGoal`, `TimeGoal`, `PaceGoal` | Thêm `CalorieGoal` hoặc `StepGoal` mà không sửa logic tính tiến độ trong UI/ViewModel. |
| **4. Kho lưu trữ** | `interface RunRepository` | `LocalRunRepository` (Room 1 bảng, để sẵn cột `routePoints: String? = null`) | Thêm `CloudSyncRunRepository` (Firebase/API) hoặc bật lưu Polyline mà không phải migrate DB hay sửa UI. |

### 1.3. Luồng Dữ liệu Kiến trúc
```text
[LocationSource: RealGpsSource / DemoSimulationSource]
                          │ Flow<TrackPoint>
                          ▼
             [TrackingService (FGS)] ──(ghi)──► [TrackingStateHolder.state: StateFlow]
               │ (dùng RunCalculator + TTS)                     │ (đọc)
               ▼                                                ▼
      [Notification & Audio]                             [RunViewModel]
                                                        /      │       \
                                           [RunRepository] [AiCoachProvider] [Compose UI]
```

---

## 2. Cấu trúc Mã nguồn Dự án

Tổ chức gọn trong 4 gói (`domain`, `data`, `service`, `ui`) để dễ tìm kiếm và giải thích khi bảo vệ:

```text
app/src/main/java/com/example/wellstride/
├── WellStrideApp.kt                   # Application: init osmdroid User-Agent, 2 NotificationChannel, WorkManager KEEP, AppContainer
├── AppContainer.kt                    # Manual DI đơn giản: khởi tạo và ghép nối 4 abstraction OCP
├── MainActivity.kt                    # Edge-to-Edge Scaffold, điều hướng 3 màn hình & xin Runtime Permissions
├── domain/
│   ├── RunGoal.kt                     # sealed interface RunGoal (DistanceGoal, TimeGoal, PaceGoal)
│   └── RunCalculator.kt               # Hàm thuần (primitive args): Haversine, lọc GPS, chống double-count, MET, Pace, Reminder
├── data/
│   ├── RunSession.kt                  # Room Entity 1 bảng duy nhất (có sẵn cột routePoints: String? = null)
│   ├── RunDao.kt                      # Insert, Delete, GetAll, GetLatest, GetLast7DaysSummary
│   ├── AppDatabase.kt                 # Singleton Room DB (exportSchema = false)
│   ├── RunRepository.kt               # interface RunRepository + LocalRunRepository
│   ├── UserPrefs.kt                   # SharedPreferences: cân nặng (mặc định 60f) & lastNotifiedMillis
│   ├── CoachFeedback.kt               # Data class ánh xạ đúng JSON Schema của Gemini & Fallback + Parser
│   ├── GeminiApiService.kt            # Retrofit + Gson (timeout 15s), endpoint gemini-3.5-flash-lite
│   └── AiCoachProvider.kt             # interface AiCoachProvider + Gemini / OfflineRule / SafeAiCoachProvider
├── service/
│   ├── LocationSource.kt              # interface LocationSource + RealGpsSource + DemoSimulationSource
│   ├── TrackingStateHolder.kt         # Singleton StateFlow kết nối TrackingService <-> RunViewModel
│   ├── TrackingService.kt             # ForegroundService (type="location"): vòng đời 4 trạng thái, TTS Coach
│   └── ReminderWorker.kt              # WorkManager kiểm tra 4 điều kiện nhắc nhở chống spam
└── ui/
    ├── RunViewModel.kt                # StateFlow quản lý UI, gọi RunRepository & AiCoachProvider
    ├── HomeScreen.kt                  # Thiết lập RunGoal, cân nặng, nút 1-chạm AI & menu Demo ẩn
    ├── ActiveRunScreen.kt             # Bản đồ osmdroid vẽ Polyline, lưới thông số, Predictive Back dialog
    └── HistoryScreen.kt               # Tổng kết 7 ngày, thẻ đánh giá AI, nút xóa phiên chạy

app/src/test/java/com/example/wellstride/
└── RunCalculatorTest.kt               # JUnit4 thuần trên JVM: test RunGoal, chia 0, MET, lọc GPS, chống double-count & Reminder
```

---

## 3. Kế hoạch Thực hiện Chi tiết theo 3 Ngày

### NGÀY 1: Cấu hình Dự án, Khung OCP & Lõi Tracking

> **Mục tiêu Ngày 1:** Build sạch dự án trên AGP `9.5.2`, hoàn thiện toàn bộ tầng `domain` + `data` (Room) + `TrackingService` có bản đồ `osmdroid` hiển thị đúng.

#### Buổi Sáng: Cấu hình Gradle, Quyền & Khởi tạo toàn cục
- [ ] **1.1. Cập nhật `gradle/libs.versions.toml` và `app/build.gradle.kts`:**
  - Khai báo plugin `ksp` (KSP2 khớp Kotlin `2.2.10`).
  - Thêm dependencies: `room-runtime`, `room-ktx`, `room-compiler` (ksp), `retrofit`, `converter-gson`, `play-services-location`, `osmdroid-android`, `work-runtime-ktx`, `lifecycle-viewmodel-compose`.
  - Bật `buildFeatures { buildConfig = true }`.
  - Tạo file `secrets.properties` ở thư mục gốc (`GEMINI_API_KEY=your_key`), thêm `secrets.properties` vào `.gitignore`, đọc vào `buildConfigField("String", "GEMINI_API_KEY", ...)` trong `app/build.gradle.kts`.
- [ ] **1.2. Cấu hình `AndroidManifest.xml`:**
  - Khai báo đầy đủ quyền: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `ACTIVITY_RECOGNITION`, `POST_NOTIFICATIONS`.
  - Đăng ký `android:name=".WellStrideApp"` trong thẻ `<application>`.
  - Đăng ký `<service android:name=".service.TrackingService" android:foregroundServiceType="location" android:exported="false" />`.
- [ ] **1.3. Tạo `WellStrideApp.kt` và `AppContainer.kt`:**
  - Gán `Configuration.getInstance().userAgentValue = packageName` (chống lỗi bản đồ lưới xám).
  - Tạo 2 `NotificationChannel`: `wellstride_tracking` (`IMPORTANCE_LOW`) và `wellstride_reminder` (`IMPORTANCE_DEFAULT`).
  - Lên lịch `PeriodicWorkRequest` cho `ReminderWorker` với `ExistingPeriodicWorkPolicy.KEEP`.

#### Buổi Chiều: Tầng Domain, Database & Thuật toán Thuần
- [ ] **1.4. Viết `domain/RunGoal.kt` (OCP #3):**
  - Định nghĩa `sealed interface RunGoal` với 3 lớp `DistanceGoal`, `TimeGoal`, `PaceGoal`.
  - Cài đặt quy tắc tiến độ và hoàn thành:
    - `DISTANCE`: tiến độ $\min\left(100,\; \frac{d_{\text{km}}}{\text{target}} \times 100\right)$, đạt khi $d_{\text{km}} \ge \text{target}$.
    - `TIME`: tiến độ $\min\left(100,\; \frac{t_{\text{phút}}}{\text{target}} \times 100\right)$, đạt khi $t_{\text{phút}} \ge \text{target}$.
    - `PACE`: trả về trạng thái lệch nhịp (nhanh/chậm hơn bao nhiêu giây/km), đạt khi $d \ge 100\text{ m}$ và $\text{avgPace} \le \text{target}$.
- [ ] **1.5. Viết `data/RunSession.kt`, `RunDao.kt`, `AppDatabase.kt`, `RunRepository.kt` (OCP #4), `UserPrefs.kt`:**
  - Bảng `run_sessions` gồm đủ các cột: `id`, `dateMillis`, `distanceMeters`, `durationSeconds`, `avgPace`, `calories`, `targetType`, `targetValue`, `isGoalMet`, `score`, `aiFeedback`, `nextGoalType`, `nextGoalValue`, và cột mở rộng sẵn `routePoints: String? = null`.
- [ ] **1.6. Viết `domain/RunCalculator.kt` (Chỉ nhận kiểu nguyên thủy):**
  - Công thức Haversine tính $\Delta d$ giữa 2 tọa độ `(lat1, lon1, lat2, lon2)`.
  - Bộ lọc GPS: loại điểm có `accuracy > 20f` hoặc vận tốc $v = \frac{\Delta d}{\Delta t} > 8.0\text{ m/s}$.
  - Bộ chuyển đổi Fallback & chống Double-Counting: khi mất GPS $> 10\text{ giây}$ thì cộng $\text{Steps}_{\text{new}} \times \text{StrideLength}$ ($\text{clamp}\in [0.6,\; 1.5]$, mặc định $0.9\text{ m}$); khi GPS phục hồi chỉ cập nhật mốc `lastValidLocation`, **không cộng** $\Delta d$ của cú nhảy phục hồi.
  - Tính `Current Pace` theo cửa sổ trượt 10 giây; trả về `null` (hiển thị `--:--`) nếu $d < 10\text{ m}$ hoặc $t = 0$.
  - Tính calo tích lũy theo bảng MET liền mạch ($<4$, $4\text{–}6$, $6\text{–}8$, $8\text{–}10$, $10\text{–}11.5$, $\ge 11.5\text{ km/h}$).

#### Buổi Tối: LocationSource & Foreground Service
- [ ] **1.7. Viết `service/LocationSource.kt` (OCP #1) và `TrackingStateHolder.kt`:**
  - `RealGpsSource`: bọc `FusedLocationProviderClient` (2–3 giây, `PRIORITY_HIGH_ACCURACY`) + `TYPE_STEP_DETECTOR` thành `Flow<TrackPoint>`.
  - `TrackingStateHolder`: giữ `MutableStateFlow<TrackingState>` chứa vòng đời 4 trạng thái (`IDLE`, `RUNNING`, `PAUSED`, `FINISHED`), danh sách `GeoPoint` hiện tại để vẽ bản đồ, và các chỉ số tức thời.
- [ ] **1.8. Viết `service/TrackingService.kt`:**
  - Gọi `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)` trong 5 giây đầu, trả về `START_NOT_STICKY`, bọc `try-catch (SecurityException)`.
  - Hỗ trợ đủ action: `START`, `PAUSE`, `RESUME`, `FINISH`, `DISCARD`, `START_DEMO`.
  - Khi `PAUSED`: dừng đồng hồ, ngừng cộng GPS và bỏ qua sự kiện bước chân.
  - Notification có `PendingIntent` mở app và nút nhanh `Pause` / `Resume`.

> **✅ Checkpoint cuối Ngày 1:** App compile sạch không lỗi KSP/BuildConfig; bấm Start thấy notification chạy nền hiện lên; khóa màn hình 1 phút rồi mở lại đồng hồ vẫn chạy; bấm `PAUSED` đồng hồ đứng yên; bấm `DISCARD` quay về `IDLE` mà không ghi vào DB.

---

### NGÀY 2: Giao diện 3 Màn hình (Compose), Bản đồ & Smart TTS Coach

> **Mục tiêu Ngày 2:** Hoàn thiện trải nghiệm người dùng tối giản 3 màn hình (Edge-to-Edge chuẩn `targetSdk = 37`), vẽ tuyến đường trực tiếp lên bản đồ `osmdroid` và phát giọng nói nhắc nhịp chống spam.

#### Buổi Sáng: ViewModel, Điều hướng & Quyền Runtime
- [ ] **2.1. Viết `ui/RunViewModel.kt`:**
  - Quan sát `TrackingStateHolder.state` và `RunRepository.getAllRuns()`.
  - Xử lý lệnh `startRun(goal, isDemo)`, `pauseRun()`, `resumeRun()`, `finishRun()`, `discardRun()`, `deleteRun(id)`, `updateWeight(kg)`.
  - Kiểm tra quy tắc chống rác: nếu bấm `Finish` khi `distanceMeters < 50f`, hiển thị hộp thoại gợi ý hủy (`DISCARD`) thay vì lưu dữ liệu vô nghĩa.
- [ ] **2.2. Viết `MainActivity.kt`:**
  - Cấu hình `enableEdgeToEdge()`, dùng `Scaffold` + `innerPadding` cho mọi màn hình.
  - Xây dựng bộ xin quyền Runtime đúng ma trận:
    - Chặn Start nếu từ chối toàn bộ Location (có nút mở Settings).
    - Hiện cảnh báo nếu người dùng chỉ cấp Approximate Location (`ACCESS_COARSE_LOCATION`).
    - Tự hạ cấp sang lọc GPS thuần nếu bị từ chối `ACTIVITY_RECOGNITION`.

#### Buổi Chiều: Hoàn thiện 3 Màn hình Compose
- [ ] **2.3. Viết `ui/HomeScreen.kt`:**
  - Góc trên: nút chỉnh nhanh cân nặng (mặc định `60 kg`, lưu `UserPrefs`).
  - Thẻ **"Gợi ý buổi chạy tới" (1 chạm)**: tự hiện khi buổi chạy gần nhất có `nextGoalType`/`nextGoalValue`, ẩn khi DB rỗng.
  - Bộ chọn mục tiêu (`DISTANCE` / `TIME` / `PACE`) + ô nhập giá trị hợp lệ + nút **Bắt đầu chạy**.
  - Gắn thao tác ẩn: nhấn giữ logo **WellStride** 3 giây để mở `ModalBottomSheet` Demo Mode.
- [ ] **2.4. Viết `ui/ActiveRunScreen.kt`:**
  - Nửa trên: nhúng `osmdroid` `MapView` qua `AndroidView`, tự động bám theo vị trí hiện tại và vẽ `Polyline` theo danh sách `GeoPoint` trong `TrackingState`.
  - Nửa dưới: lưới thông số chữ lớn (**Time**, **Current Pace**, **Average Pace**, **Calories**), khu vực hiển thị tiến độ (thanh `%` cho `DISTANCE`/`TIME` hoặc nhãn trạng thái nhịp màu xanh/cam cho `PACE`).
  - Cụm nút điều khiển `Pause`/`Resume`, `Finish`, `Discard` (kèm hộp thoại xác nhận).
  - Bắt nút Back hệ thống (`BackHandler` cho Predictive Back): hiện cảnh báo xác nhận thay vì thoát màn hình đột ngột.
- [ ] **2.5. Viết `ui/HistoryScreen.kt`:**
  - Trạng thái rỗng (Empty state) thân thiện cho lần mở app đầu tiên.
  - Thẻ tổng kết **7 ngày gần nhất**: Tổng $\text{km}$, Tổng $\text{kcal}$, Số buổi chạy.
  - Danh sách `LazyColumn` hiển thị từng `RunSession` (ngày chạy, quãng đường, pace, điểm AI `/10`, chi tiết nhận xét mở rộng khi bấm vào, và nút **Xóa phiên chạy**).

#### Buổi Tối: Smart Pacing Coach (Offline TTS)
- [ ] **2.6. Tích hợp `TextToSpeech` vào `TrackingService.kt`:**
  - Cài đặt `Locale.forLanguageTag("vi-VN")`, kiểm tra `isLanguageAvailable(...)`: nếu máy thiếu gói giọng tiếng Việt thì phát sự kiện hiển thị Banner/Toast chữ trên `ActiveRunScreen`.
  - Hằng số cố định: `COOLDOWN_SECONDS = 180`, `SLOW_DURATION_SECONDS = 30`, lệch tốc độ $> 15\%$.
  - Quy tắc động viên: mốc $50\%$ và $80\%$ (cho `DISTANCE`/`TIME`) hoặc mỗi $1\text{ km}$ đạt nhịp (cho `PACE`), dùng chung cooldown 180 giây.
  - Gọi `TextToSpeech.QUEUE_FLUSH` khi đọc và `tts.shutdown()` trong `onDestroy()` để không leak bộ nhớ.

> **✅ Checkpoint cuối Ngày 2:** Chạy thử trên máy thật hoặc Emulator (mock GPS) thấy bản đồ `osmdroid` tải tile rõ, vẽ đường đi theo từng điểm di chuyển; giao diện không bị thanh trạng thái/gesture bar che khuất; đứng yên hiển thị `--:--`; chạy chậm quá 30 giây nghe app nhắc tăng tốc và không lặp lại trong 3 phút.

---

### NGÀY 3: Tích hợp Gemini AI, WorkManager, Demo Mode & Unit Test

> **Mục tiêu Ngày 3:** Hoàn thiện lớp AI theo OCP (kèm Offline Fallback cùng JSON Schema), nhắc nhở 3 ngày chống spam, Demo Simulation 35 giây mượt mà và pass toàn bộ Unit Test.

#### Buổi Sáng: Tầng AI Coach (OCP #2)
- [ ] **3.1. Viết `data/CoachFeedback.kt` và `data/GeminiApiService.kt`:**
  - Retrofit + `GsonConverterFactory`, cấu hình `OkHttpClient` timeout **15 giây**.
  - Endpoint gọi model hợp lệ `gemini-3.5-flash-lite` (đọc `BuildConfig.GEMINI_API_KEY`).
  - Truyền kèm `systemInstruction` khóa chủ đề chạy bộ + `generationConfig` với `responseMimeType = "application/json"` và `responseSchema` (7 trường bắt buộc: `score`, `summary`, `strength`, `improvement`, `recoveryTip`, `nextGoalType`, `nextGoalValue`).
- [ ] **3.2. Viết `data/AiCoachProvider.kt`:**
  - `GeminiCoachProvider`: đóng gói dữ liệu `RunSession` thành prompt ngắn, gọi API và parse JSON bằng Gson.
  - `OfflineRuleCoachProvider`: chấm điểm và sinh nhận xét + `nextGoal` (tăng $5\text{–}10\%$ nếu đạt mục tiêu) theo **đúng cùng cấu trúc `CoachFeedback` JSON**.
  - `SafeAiCoachProvider`: bọc `primary = GeminiCoachProvider` và `fallback = OfflineRuleCoachProvider` bằng `runCatching` (bắt cả lỗi mạng, timeout lẫn lỗi parse JSON).
- [ ] **3.3. Nối vào `RunViewModel` & màn hình Tổng kết:**
  - Sau khi bấm `Finish`, lưu ngay thông số thực tế vào Room DB, hiển thị trạng thái `Loading` ở khung nhận xét AI, sau đó cập nhật `score`, `aiFeedback`, `nextGoalType`, `nextGoalValue` khi nhận phản hồi.

#### Buổi Chiều: ReminderWorker, Demo Mode & Unit Test
- [ ] **3.4. Viết `service/ReminderWorker.kt`:**
  - Kiểm tra đồng thời **4 điều kiện**:
    1. `lastRunMillis != null` (không nhắc ngày đầu cài app).
    2. Giờ hiện tại ngoài khung im lặng `22:00 – 07:00` (trừ khi có cờ `isDemoBypassQuietHours = true`).
    3. $\text{now} - \text{lastRunMillis} \ge 3\text{ ngày}$.
    4. $\text{now} - \text{lastNotifiedMillis} \ge 3\text{ ngày}$.
  - Khi gửi thông báo thành công, lưu ngay `lastNotifiedMillis = now` vào `UserPrefs`.
- [ ] **3.5. Hoàn thiện `DemoSimulationSource` và Menu Demo ẩn:**
  - **Nút 1 — Chạy mô phỏng 35 giây:** Tự phát chuỗi tọa độ vòng công viên + bước chân mẫu (giây 0–10 chạy chậm để kích hoạt TTS với ngưỡng rút gọn 8 giây riêng cho Demo; giây 11–35 tăng tốc chạm mốc $50\%$, $80\%$ rồi về đích $\rightarrow$ gọi Gemini AI thật).
  - **Nút 2 — Giả lập 3 ngày chưa chạy:** Tạo mốc giả lập cách 4 ngày và chạy `OneTimeWorkRequest` để thông báo nhắc nhở bật lên ngay trên thanh trạng thái.
- [ ] **3.6. Viết và chạy `RunCalculatorTest.kt` (JUnit4 thuần JVM):**
  - Test tính khoảng cách Haversine & lọc điểm nhiễu (`accuracy > 20f`, $v > 8.0\text{ m/s}$).
  - Test cơ chế chống cộng trùng (double-counting) khi mất GPS 15 giây rồi có lại.
  - Test chia `0` (`distance = 0`, `duration = 0` không sinh `Infinity`/`NaN`).
  - Test cả 3 lớp `DistanceGoal`, `TimeGoal`, `PaceGoal`.
  - Test bảng MET không có khoảng trống và điều kiện `ReminderWorker` (`null`, ngày 2, ngày 3, ngày 4 sau khi đã nhắc).

#### Buổi Tối: Đánh bóng & Tùy chọn Bonus
- [ ] **3.7. (Tùy chọn Bonus — nếu dư ~45 phút) Bật xem lại Polyline ở Lịch sử:**
  - Nhờ đã thiết kế sẵn cột `routePoints: String? = null` trong `RunSession` (OCP #4), chỉ cần lưu chuỗi `"lat,lng;..."` lúc bấm `Finish` và hiển thị một `MapView` nhỏ trong hộp thoại chi tiết buổi chạy ở `HistoryScreen`.
- [ ] **3.8. Rà soát Git & Bảo mật trước khi nộp:**
  - Chạy `git status` kiểm tra chắc chắn `secrets.properties` và `local.properties` **không bị track/commit**.
  - Kiểm tra lại app sau khi tắt Wi-Fi để đảm bảo Offline Fallback hoạt động trơn tru.

> **✅ Checkpoint cuối Ngày 3:** Toàn bộ Unit Test xanh 100%; demo trọn vẹn quy trình 35 giây + TTS + Gemini AI + nút gợi ý 1 chạm + thông báo nhắc nhở trong vòng dưới 3 phút không lỗi, không crash.

---

## 4. Checklist Kiểm thử (QA Matrix) trước khi Bảo vệ

| # | Kịch bản kiểm thử | Kết quả kỳ vọng | Đạt |
| :-: | :--- | :--- | :-: |
| 1 | Mới cài app (DB rỗng), mở Home & History | Home ẩn thẻ 1 chạm; History hiện trạng thái trống; Reminder không bắn thông báo. | [ ] |
| 2 | Bấm Start khi từ chối quyền Location | Chặn Start, hiện thông báo giải thích và nút mở Cài đặt. | [ ] |
| 3 | Bấm Start $\rightarrow$ đứng yên 10 giây | `Average Pace` và `Current Pace` hiện `--:--`, quãng đường $= 0\text{ m}$ (không trôi GPS). | [ ] |
| 4 | Đang chạy bấm `PAUSE`, đi lại 20 bước, bấm `RESUME` | Đồng hồ và số bước không tăng trong lúc `PAUSED`. | [ ] |
| 5 | Bấm nút Back hệ thống khi đang ở `ActiveRunScreen` | Hiện hộp thoại xác nhận thay vì thoát app. | [ ] |
| 6 | Bấm `Finish` khi mới chạy $20\text{ m}$ ($< 50\text{ m}$) | Gợi ý `DISCARD` để tránh lưu rác vào DB. | [ ] |
| 7 | Tắt Wi-Fi/4G rồi hoàn thành buổi chạy Demo | App không crash; hiện đánh giá từ `OfflineRuleCoachProvider` đúng giao diện thẻ. | [ ] |
| 8 | Bật Wi-Fi, chạy Demo 35 giây | Bản đồ vẽ đường, nghe TTS nhắc tăng tốc, nhận JSON từ Gemini, Home hiện thẻ gợi ý 1 chạm. | [ ] |
| 9 | Bấm nút "Giả lập 3 ngày chưa chạy" | Thông báo nhắc nhở bật lên trên thanh trạng thái; bấm lại lần 2 không spam (do `lastNotifiedMillis`). | [ ] |
| 10 | Chạy `./gradlew testDebugUnitTest` | Tất cả test case trong `RunCalculatorTest` đều PASS. | [ ] |

---
