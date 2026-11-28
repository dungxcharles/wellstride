# Đặc tả Dự án (MVP v2.2 — Ready-to-Code): WellStride

## 1. Tổng quan Dự án

* **Tên ứng dụng:** WellStride — Ứng dụng Chạy bộ Tích hợp AI
* **Phạm vi:** Đồ án môn Lập trình Thiết bị Di động (2 tín chỉ) — Phiên bản **Minimum Viable Product (MVP)**
* **Thời gian triển khai mục tiêu:** 3 ngày
* **Chi phí vận hành:** 0 VNĐ (thư viện mã nguồn mở & Gemini API Free Tier)
* **Môi trường kỹ thuật (khớp codebase hiện tại):**
  * Ngôn ngữ & UI: Kotlin `2.2.10`, Jetpack Compose (BOM `2026.02.01`), Material 3
  * Build & SDK: AGP `9.5.2`, `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`
  * Yêu cầu bắt buộc của `targetSdk 36+`: Hỗ trợ **Edge-to-Edge** (mọi màn hình dùng `Scaffold` và áp dụng `innerPadding` để thanh trạng thái/thanh điều hướng không đè nội dung) và **Predictive Back** (xử lý nút Back khi đang ở màn hình `ActiveRunScreen` bằng hộp thoại xác nhận thay vì thoát đột ngột).
* **Giới hạn phạm vi & Đánh đổi có chủ đích (Scope Trade-offs):**
  * Tối ưu cho **chạy bộ ngoài trời** có GPS (không tối ưu đo quãng đường cho máy chạy bộ trong nhà).
  * Không lưu danh sách tọa độ (polyline) vào Database để giữ kiến trúc 1 bảng duy nhất; màn hình Lịch sử hiển thị thông số chi tiết, điểm số và đánh giá AI thay vì vẽ lại bản đồ tuyến đường cũ.
  * Không dùng Hilt/Dagger, không chia đa module, không làm Đăng ký/Đăng nhập để giữ mã nguồn gọn và dễ bảo vệ.

---

## 2. Triết lý Giao diện & Chính sách Chống làm phiền

### 2.1. Giao diện Tối giản (Minimalist UI)

* Độ tương phản cao, chữ số lớn dễ đọc khi đang di chuyển.
* Gồm **3 màn hình chính**:
  1. **Home / Setup:** Thiết lập mục tiêu, chỉnh nhanh cân nặng, áp dụng gợi ý 1 chạm từ AI và bấm Start.
  2. **Active Run:** Bản đồ trực tiếp và lưới thông số vận động.
  3. **Summary & History:** Tổng kết buổi chạy kèm đánh giá AI, thẻ tổng kết 7 ngày và danh sách lịch sử (có nút xóa phiên chạy).

* **Trạng thái giao diện (Empty / Loading / Error):**
  * *Lần đầu mở app (chưa có dữ liệu):* Home ẩn thẻ "Gợi ý buổi chạy tới"; History hiển thị thông điệp động viên chạy buổi đầu tiên.
  * *Đang gọi Gemini:* Màn hình Summary hiển thị các chỉ số thực tế ngay lập tức, riêng khung nhận xét AI hiện vòng xoay `CircularProgressIndicator`.
  * *Lỗi mạng / Timeout / JSON hỏng:* Tự động rơi về bộ đánh giá Offline Fallback (cùng cấu trúc JSON), không hiện màn hình trắng hay crash.

### 2.2. Chính sách Chống Spam Thông báo (Anti-Spam Policy)

Chốt hằng số cụ thể trong `RunConfig` để dễ lập trình và viết Unit Test:
* **Trong lúc chạy (Real-time Coaching):**
  * Thời gian nghỉ cố định: `COOLDOWN_SECONDS = 180` (3 phút giữa 2 lần phát giọng nói liên tiếp).
  * Nhắc tăng tốc: Chỉ kích hoạt khi chạy chậm hơn tốc độ mục tiêu trên $15\%$ liên tục ít nhất `SLOW_DURATION_SECONDS = 30` (30 giây).
  * Động viên: Chỉ kích hoạt tại các mốc cụ thể (xem §5.2) và vẫn tuân thủ chung `COOLDOWN_SECONDS = 180`.
* **Ngoài lúc chạy (Habit Reminder):**
  * Tối đa **1 thông báo sau mỗi 3 ngày** không có buổi chạy mới, có lưu mốc `lastNotifiedMillis` để chống nhắc lặp vào ngày thứ 4, 5.
  * Im lặng tuyệt đối trong khung giờ nghỉ ngơi (**22:00 – 07:00**).

---

## 3. Kiến trúc MVP, Dependencies & Luồng Dữ liệu

### 3.1. Bảng Dependencies & Cấu hình Gradle

Cần bổ sung vào `gradle/libs.versions.toml` và `app/build.gradle.kts`:

| Thành phần | Thư viện / Plugin | Mục đích |
| :--- | :--- | :--- |
| **BuildConfig** | `buildFeatures { buildConfig = true }` | Bắt buộc bật trên AGP 8+/9+ để nạp API Key |
| **KSP2** | `com.google.devtools.ksp` (bản tương thích Kotlin `2.2.10`) | Sinh mã biên dịch cho Room |
| **Room DB** | `androidx.room:room-runtime`, `room-ktx`, `room-compiler` | Lưu trữ cục bộ 1 bảng `run_sessions` |
| **Retrofit + Gson** | `com.squareup.retrofit2:retrofit`, `converter-gson` | Gọi Gemini REST API và parse JSON (chốt dùng **Gson**, timeout 15 giây) |
| **Location** | `com.google.android.gms:play-services-location` | `FusedLocationProviderClient` lấy tọa độ GPS |
| **Bản đồ** | `org.osmdroid:osmdroid-android` | Bản đồ OpenStreetMap miễn phí 100% |
| **WorkManager** | `androidx.work:work-runtime-ktx` | Tác vụ kiểm tra nhắc nhở định kỳ |
| **ViewModel** | `androidx.lifecycle:lifecycle-viewmodel-compose` | Kết nối `RunViewModel` với Compose |

### 3.2. Kênh Giao tiếp `TrackingService` ↔ `RunViewModel`

Sử dụng mẫu **Singleton State Holder** (`object TrackingStateHolder`) để tránh sự phức tạp của `BoundService` / `BroadcastReceiver`:

```text
FusedLocationProviderClient + TYPE_STEP_DETECTOR
    │
    ▼
TrackingService (FGS)
    │  ghi
    ▼
TrackingStateHolder.state : StateFlow<TrackingState>
    │  đọc
    ▼
RunViewModel  ──►  Compose UI
    │
    ▼
Room DB  /  GeminiApiService
```

* `ActiveRunScreen` gửi lệnh điều khiển (`START`, `PAUSE`, `RESUME`, `FINISH`, `DISCARD`, `START_DEMO`) tới `TrackingService` thông qua `Intent` action.
* `TrackingService` gọi hàm thuần trong `RunCalculator` để tính toán, cập nhật `TrackingStateHolder` và phát giọng nói `TextToSpeech`.
* `RunViewModel` quan sát `TrackingStateHolder.state`, đồng bộ với Room DB và gọi `GeminiApiService` khi kết thúc buổi chạy.

### 3.3. Khởi tạo toàn cục (`WellStrideApp : Application`)

Khai báo `android:name=".WellStrideApp"` trong `AndroidManifest.xml` để thực hiện 3 việc duy nhất khi ứng dụng khởi động:
1. Khởi tạo cấu hình `osmdroid`: nạp `SharedPreferences` và gán bắt buộc `Configuration.getInstance().userAgentValue = packageName` (tránh lỗi bản đồ lưới xám).
2. Tạo 2 `NotificationChannel` (bắt buộc từ Android 8+):
   * `wellstride_tracking` (`IMPORTANCE_LOW`): dùng cho thông báo đang chạy của `ForegroundService` (không phát chuông ồn).
   * `wellstride_reminder` (`IMPORTANCE_DEFAULT`): dùng cho thông báo nhắc nhở 3 ngày chưa chạy.
3. Đăng ký `PeriodicWorkRequest` cho `ReminderWorker` với chính sách `ExistingPeriodicWorkPolicy.KEEP` để không đăng ký trùng mỗi lần mở app.

### 3.4. Tích hợp Cloud AI (Gemini API Free Tier)

* **Model ID hợp lệ:** `gemini-3.5-flash-lite` (hoặc alias `gemini-flash-lite-latest`), gọi qua REST endpoint của Google Generative Language API.
* **Khóa phạm vi chạy bộ (3 lớp, không cần Fine-tune):**
  1. `systemInstruction`: Đóng vai huấn luyện viên WellStride, từ chối mọi nội dung ngoài chạy bộ/phục hồi.
  2. Đầu vào JSON đóng gói tự động từ Room DB (không cho người dùng nhập chat tự do).
  3. `Structured Output`: Bật `responseMimeType = "application/json"` kèm `responseSchema` (xem Phụ lục §11).
* **Quản lý API Key (MVP):** Lưu khóa `GEMINI_API_KEY=...` trong file `secrets.properties` (thêm `secrets.properties` vào `.gitignore`, không commit lên GitHub), đọc trong `app/build.gradle.kts` và truyền vào `buildConfigField`. Dùng key Free Tier không gắn thẻ thanh toán nên rủi ro chi phí bằng 0.

---

## 4. Vòng đời Trạng thái Buổi chạy (Run States)

Quản lý đầy đủ 4 trạng thái cùng nhánh kết thúc trực tiếp và nhánh hủy bỏ (`DISCARD`) để không lưu dữ liệu rác khi bấm nhầm:

```text
IDLE ──(Start)──► RUNNING ◄──(Pause / Resume)──► PAUSED
                     │                             │
                  (Finish)                      (Finish)
                     │                             │
                     └─────────► FINISHED ◄────────┘
                                    │
                     (Lưu Room DB & gọi Gemini AI)
```

* Từ `RUNNING` hoặc `PAUSED`: bấm `Discard` + xác nhận → dừng Service, xóa state tạm, quay về `IDLE` (không lưu DB).

* **`IDLE`:** Chưa chạy, đang thiết lập mục tiêu.
* **`RUNNING`:** Đang đếm giờ, ghi GPS, nhận bước chân và cập nhật Pace/Calo.
* **`PAUSED`:** Dừng đồng hồ, ngừng cộng GPS và bỏ qua toàn bộ sự kiện bước chân.
* **`FINISHED`:** Dừng `ForegroundService`, kiểm tra nếu `distanceMeters < 50f` thì gợi ý `DISCARD` thay vì lưu dữ liệu vô nghĩa; nếu hợp lệ thì lưu Room DB và chuyển sang màn hình Summary gọi AI.

---

## 5. Đặc tả Tính năng Chi tiết

### 5.1. Màn hình 1: Home / Setup

* **Cân nặng:** Nút chỉnh nhanh ở góc trên (mặc định `60 kg`, lưu `SharedPreferences`).
* **Thiết lập mục tiêu:** Chọn 1 trong 3 loại (`DISTANCE`, `TIME`, `PACE`) và nhập giá trị dương hợp lệ (`targetValue`).
* **Thẻ "Gợi ý buổi chạy tới" (1 chạm):** Đọc trực tiếp `nextGoalType` và `nextGoalValue` từ buổi chạy gần nhất trong Room DB. Nếu khác `null`, hiển thị thẻ cho phép bấm 1 lần để điền sẵn vào form mục tiêu.

### 5.2. Màn hình 2: Active Run & Định nghĩa Mục tiêu

* **Bố cục:** Nửa trên là bản đồ `osmdroid` vẽ tuyến đường trực tiếp; nửa dưới là lưới thông số lớn (**Time**, **Current Pace**, **Average Pace**, **Calories**), khu vực tiến độ mục tiêu và cụm nút `Pause`/`Resume`, `Finish`, `Discard`.
* **Quy tắc tính Tiến độ và Đạt mục tiêu (`isGoalMet`):**

| `targetType` | Hiển thị tiến độ trên UI | Công thức `isGoalMet` |
| :--- | :--- | :--- |
| `DISTANCE` ($\text{km}$) | Thanh tiến độ $\%$ $= \min\left(100,\; \frac{\text{distanceKm}}{\text{targetValue}} \times 100\right)$ | $\text{distanceKm} \ge \text{targetValue}$ |
| `TIME` ($\text{phút}$) | Thanh tiến độ $\%$ $= \min\left(100,\; \frac{\text{durationMin}}{\text{targetValue}} \times 100\right)$ | $\text{durationMin} \ge \text{targetValue}$ |
| `PACE` ($\text{phút/km}$) | **Chỉ báo trạng thái nhịp** (không dùng thanh $\%$ tuyến tính vì pace càng nhỏ càng nhanh): hiện *"Đạt nhịp"* (xanh) hoặc *"Chậm hơn $X$ giây/km"* (cam) | $\text{distanceMeters} \ge 100\text{ m}$ **và** $\text{avgPace} \le \text{targetValue}$ |

* **Quy tắc chống chia 0:** Khi `distanceMeters < 10f` hoặc `durationSeconds == 0`, hiển thị `Average Pace` và `Current Pace` là `--:--`, không gửi giá trị `Infinity`/`NaN` lên AI.
* **Smart Pacing Coach (Offline — `TextToSpeech`):**
  * **Điều kiện nhắc tăng tốc:** Áp dụng khi có mục tiêu `PACE` (hoặc suy ra pace mục tiêu nếu đặt `DISTANCE` + pace chuẩn mặc định $6.5\text{ phút/km}$). Nếu $\text{currentPace} > \text{targetPace} \times 1.15$ liên tục $\ge 30\text{ giây}$ và đã qua `COOLDOWN_SECONDS = 180` $\rightarrow$ phát câu nhắc tăng tốc.
  * **Điều kiện động viên:**
    * Với `DISTANCE` / `TIME`: kích hoạt duy nhất 1 lần khi vừa vượt mốc $50\%$ và 1 lần khi vượt mốc $80\%$.
    * Với `PACE`: kích hoạt khi hoàn thành mỗi $1\text{ km}$ mà `avgPace <= targetValue`.
    * Mọi lần phát đều kiểm tra `COOLDOWN_SECONDS = 180` để đảm bảo không nói chồng chéo.
  * **Xử lý TTS tiếng Việt:** Thiết lập `Locale("vi", "VN")` và kiểm tra `isLanguageAvailable(...)`. Nếu thiết bị không cài gói giọng tiếng Việt, tự động fallback hiển thị banner nổi + `Toast` trên màn hình. Dùng `TextToSpeech.QUEUE_FLUSH` và gọi `tts.shutdown()` trong `onDestroy()` của Service để tránh rò rỉ bộ nhớ.

### 5.3. Màn hình 3: Summary & History

* **Luồng AI duy nhất sau khi chạy:** Đóng gói kết quả buổi chạy gửi lên Gemini API. Phản hồi JSON (xem §11) được parse qua Gson:
  * Lưu nguyên chuỗi JSON vào `aiFeedback`.
  * Tách riêng `score`, `nextGoalType`, `nextGoalValue` lưu vào các cột tương ứng trong DB.
  * **Lỗi mạng hoặc lỗi parse JSON:** Sinh ngay đối tượng Fallback **theo đúng cùng JSON Schema** (tự động tính `score`, nhận xét dựa trên `isGoalMet` và đề xuất `nextGoal` tăng $5\text{–}10\%$ nếu đạt mục tiêu), đảm bảo UI chỉ cần đọc 1 định dạng duy nhất.
* **Danh sách Lịch sử:** Thẻ tổng kết 7 ngày gần nhất (Tổng $\text{km}$, Tổng calo, Số buổi chạy) và danh sách `LazyColumn` hiển thị từng buổi chạy kèm điểm số, đánh giá AI và nút **Xóa phiên chạy** (giúp người dùng dọn buổi chạy nhầm hoặc xóa dữ liệu thử nghiệm Demo Mode).

### 5.4. Nhắc nhở Tập luyện (`ReminderWorker`)

* Lên lịch `PeriodicWorkRequest` chu kỳ 24 giờ với `setInitialDelay` căn tới mốc 17:30 gần nhất (chấp nhận sai số do Doze mode và flex window của Android).
* Truy vấn `MAX(dateMillis)` từ `run_sessions` (`lastRunMillis`) và đọc `lastNotifiedMillis` từ `SharedPreferences`.
* **Điều kiện phát thông báo (thỏa đồng thời cả 4 điều kiện):**
  1. `lastRunMillis != null` (người mới cài app chưa có buổi chạy nào sẽ **không** bị nhắc ngay ngày đầu).
  2. Giờ thực tế lúc worker chạy nằm ngoài khung giờ im lặng (**22:00 – 07:00**) — bảo vệ trường hợp Doze mode đẩy worker chạy muộn vào ban đêm.
  3. $\text{now} - \text{lastRunMillis} \ge 3\text{ ngày}$.
  4. $\text{now} - \text{lastNotifiedMillis} \ge 3\text{ ngày}$.

* Sau khi phát thông báo thành công, cập nhật ngay `lastNotifiedMillis = now`.

---

## 6. Thiết kế Dữ liệu (Room Database)

Sử dụng **1 bảng duy nhất** `run_sessions` (`RunSession.kt`), cấu hình `@Database(..., exportSchema = false)` và `.fallbackToDestructiveMigration()` cho tốc độ phát triển MVP:

| Tên cột | Kiểu dữ liệu | Mô tả |
| :--- | :--- | :--- |
| `id` | `Int` (PK, Auto) | Mã định danh buổi chạy |
| `dateMillis` | `Long` | Thời điểm bắt đầu (Unix timestamp) |
| `distanceMeters` | `Float` | Tổng quãng đường (mét — khớp kiểu trả về của `Location.distanceBetween`) |
| `durationSeconds` | `Long` | Thời gian vận động thực tế (giây, trừ thời gian `PAUSED`) |
| `avgPace` | `Float` | Pace trung bình ($\text{phút/km}$, lưu `0f` nếu không hợp lệ) |
| `calories` | `Int` | Tổng calo đã đốt ($\text{kcal}$) |
| `targetType` | `String` | `"DISTANCE"`, `"TIME"`, hoặc `"PACE"` |
| `targetValue` | `Float` | Giá trị mục tiêu ($\text{km}$, $\text{phút}$, hoặc $\text{phút/km}$) |
| `isGoalMet` | `Boolean` | Trạng thái hoàn thành mục tiêu |
| `score` | `Int?` | Điểm buổi chạy thang 10 (tách riêng để hiển thị nhanh trên History) |
| `aiFeedback` | `String` | Chuỗi JSON theo chuẩn Schema §11 (từ Gemini hoặc Fallback) |
| `nextGoalType` | `String?` | Loại mục tiêu gợi ý cho buổi chạy tới |
| `nextGoalValue` | `Float?` | Giá trị mục tiêu gợi ý cho buổi chạy tới |

---

## 7. Thuật toán Cảm biến & Tính toán Cốt lõi

Toàn bộ công thức toán học đặt trong `RunCalculator.kt` dưới dạng **hàm thuần nhận tham số kiểu nguyên thủy** (`Double`, `Float`, `Long`) — tuyệt đối không truyền trực tiếp `android.location.Location` vào hàm tính để JUnit4 chạy được trực tiếp trên JVM.

### 7.1. Lọc nhiễu GPS, Đếm bước & Chống Cộng trùng (Double-Counting)

* **Tính khoảng cách:** Dùng `Location.distanceBetween()` ở tầng Service hoặc công thức Haversine thuần trong `RunCalculator`.
* **Bộ lọc điểm GPS hợp lệ:** Cập nhật mỗi 2–3 giây (`PRIORITY_HIGH_ACCURACY`). Loại bỏ điểm nếu:
  * Độ chính xác kém: `accuracy > 20f` mét.
  * Nhảy tọa độ bất hợp lý (Velocity Spike Filter): $v = \frac{\Delta d}{\Delta t} > 8.0\text{ m/s}$ ($\approx 28.8\text{ km/h}$).
* **Cổng kiểm duyệt bước chân (`TYPE_STEP_DETECTOR`):**
  * Chỉ tăng đếm bước khi `runState == RUNNING`.
  * Khi có tín hiệu GPS: chỉ cộng $\Delta d$ nếu có ít nhất 1 bước chân trong `4 giây` gần nhất (chống GPS drift khi đứng yên).
* **Cơ chế chuyển đổi Fallback & Chống Cộng trùng (Bắt buộc):**
  * **Ngưỡng mất GPS (`GPS_TIMEOUT_MS = 10_000`):** Nếu quá 10 giây không nhận được điểm GPS hợp lệ, chuyển cờ `isInFallbackMode = true` và bắt đầu cộng quãng đường ước tính theo từng bước chân mới:
    $$\Delta d_{\text{fallback}} = \text{Steps}_{\text{new}} \times \text{StrideLength}$$
    với $\text{StrideLength} = \text{clamp}\left(\frac{\text{GPS Distance}}{\text{Session Steps}},\; 0.6,\; 1.5\right)$ (mặc định $0.9\text{ m}$ nếu chưa có dữ liệu GPS).
  * **Khi GPS phục hồi:** Khi nhận lại điểm GPS hợp lệ đầu tiên trong trạng thái `isInFallbackMode == true`, **chỉ gán `lastValidLocation = newLocation` làm mốc mới và đặt `isInFallbackMode = false`, tuyệt đối KHÔNG cộng $\Delta d$ giữa điểm trước khi mất sóng và điểm vừa bắt lại** để tránh cộng trùng quãng đường đã ước tính bằng bước chân.
* **Tính `Current Pace`:** Sử dụng cửa sổ trượt **10 giây gần nhất** (lưu danh sách cặp `(timestamp, deltaDistance)` trong 10 giây): nếu tổng quãng đường trong cửa sổ $< 5\text{ m}$ thì hiển thị `--:--`, ngược lại $\text{Current Pace (phút/km)} = \frac{\Delta t_{\text{phút}}}{\Delta d_{\text{km}}}$.

### 7.2. Công thức Tính Calo Tích lũy theo Thời gian (MET)

Cộng dồn năng lượng tiêu thụ sau mỗi bước cập nhật thời gian $\Delta t_{\text{phút}}$ dựa trên vận tốc tức thời $v$ ($\text{km/h}$) và cân nặng người dùng:

$$\Delta \text{Calories} = \frac{\text{MET}(v) \times 3.5 \times \text{Weight (kg)}}{200} \times \Delta t_{\text{phút}}$$

*Bảng ánh xạ MET liền mạch (không có khoảng trống):*

* $v < 4.0\text{ km/h}$ (đứng/đi rất chậm): $\text{MET} = 2.5$
* $4.0 \le v < 6.0\text{ km/h}$ (đi bộ nhanh): $\text{MET} = 3.8$
* $6.0 \le v < 8.0\text{ km/h}$ (chạy rất chậm / jog nhẹ): $\text{MET} = 6.0$
* $8.0 \le v < 10.0\text{ km/h}$ (chạy chậm – trung bình): $\text{MET} = 8.8$
* $10.0 \le v < 11.5\text{ km/h}$ (chạy khá nhanh): $\text{MET} = 10.2$
* $v \ge 11.5\text{ km/h}$ (chạy nhanh): $\text{MET} = 11.5$

---

## 8. Quyền truy cập, Foreground Service & Chế độ Demo

### 8.1. Quyền Bắt buộc & Ma trận Xử lý Từ chối

* **Khai báo `AndroidManifest.xml`:** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `ACTIVITY_RECOGNITION`, `POST_NOTIFICATIONS`, và khai báo `android:foregroundServiceType="location"` cho `<service android:name=".service.TrackingService" />`.
* **Xử lý trạng thái quyền (Runtime):**
  * *Từ chối hoàn toàn Location:* Chặn bấm Start, hiển thị lý do cần GPS và nút mở Cài đặt ứng dụng.
  * *Chỉ cấp Approximate Location (`ACCESS_COARSE_LOCATION`, không có `FINE` trên Android 12+):* Hiện cảnh báo rõ *"Bạn đang bật vị trí gần đúng, quãng đường có thể sai lệch"* kèm nút yêu cầu nâng lên vị trí chính xác.
  * *Từ chối `ACTIVITY_RECOGNITION` (API 29+):* Vẫn cho phép chạy bằng cách tự hạ cấp sang chế độ lọc GPS thuần theo vận tốc và accuracy.
  * *Từ chối `POST_NOTIFICATIONS` (API 33+):* App vẫn chạy bình thường, chỉ bỏ qua hiển thị thông báo nhắc nhở.

### 8.2. Đặc tả `TrackingService` (An toàn trên Android 14–17)

* Gọi `ServiceCompat.startForeground(this, NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)` ngay trong 5 giây đầu của `onStartCommand()`.
* Trả về `START_NOT_STICKY` để tránh hệ thống tự khởi động lại service rỗng nếu app bị kill.
* Bọc thao tác đăng ký location trong `try-catch (SecurityException)` để không crash nếu người dùng thu hồi quyền GPS giữa chừng.
* Notification hiển thị thời gian & quãng đường đang chạy, có `PendingIntent` mở thẳng `MainActivity` và action chuyển nhanh `Pause` / `Resume`.

### 8.3. Chế độ Demo Bảo vệ Đồ án (Hidden Menu)

Nhấn giữ logo WellStride 3 giây ở màn hình Home để mở bảng công cụ Demo gồm 2 nút:
1. **Chạy mô phỏng 35 giây:** Tự bơm chuỗi tọa độ + bước chân mẫu vào `TrackingService` (có đoạn chạy chậm 10 giây — rút ngắn ngưỡng `SLOW_DURATION` riêng trong Demo Mode — để kích hoạt `TextToSpeech` nhắc tăng tốc, rồi tăng tốc về đích và gọi Gemini AI thật ngay trên lớp). Sau khi demo xong, có thể bấm nút Xóa ngay trên màn hình History để không làm lệch thống kê thật.
2. **Giả lập 3 ngày chưa chạy:** Đặt mốc `lastRunMillis` giả lập lùi về 4 ngày trước và kích hoạt `OneTimeWorkRequest` cho `ReminderWorker` (có cờ bỏ qua kiểm tra khung giờ đêm nếu bảo vệ vào buổi tối) để giảng viên thấy thông báo hiển thị ngay lập tức.

---

## 9. Cấu trúc Mã nguồn (13 File Kotlin + 1 File Unit Test)

```text
app/src/main/java/com/example/wellstride/
├── WellStrideApp.kt               # Application: init osmdroid User-Agent, 2 NotificationChannel, WorkManager KEEP
├── MainActivity.kt                # Edge-to-Edge Scaffold, điều hướng 3 màn hình & xin Runtime Permissions
├── data/
│   ├── RunSession.kt              # Room Entity 1 bảng duy nhất (có targetType, targetValue, score, nextGoal)
│   ├── RunDao.kt                  # Insert, Delete, GetAll, GetLatest, GetLast7DaysSummary
│   ├── AppDatabase.kt             # Singleton Room DB (exportSchema = false)
│   ├── UserPrefs.kt               # SharedPreferences: cân nặng (mặc định 60f) & lastNotifiedMillis
│   └── GeminiApiService.kt        # Retrofit + Gson (timeout 15s), System Prompt, JSON Schema & Offline Fallback
├── logic/
│   └── RunCalculator.kt           # Hàm thuần (primitive args): Haversine, lọc GPS, MET, Pace, tiến độ, điều kiện Reminder
├── service/
│   ├── TrackingStateHolder.kt     # Singleton StateFlow kết nối TrackingService <-> RunViewModel
│   ├── TrackingService.kt         # ForegroundService (type="location"): GPS, Step Detector, TTS & Demo Simulation
│   └── ReminderWorker.kt          # WorkManager kiểm tra 4 điều kiện nhắc nhở chống spam
└── ui/
    ├── RunViewModel.kt            # Quan sát TrackingStateHolder, lưu Room DB, gọi Gemini & quản lý UI state
    ├── HomeScreen.kt              # Nhập mục tiêu, cân nặng, nút 1-chạm AI & menu Demo ẩn
    ├── ActiveRunScreen.kt         # Bản đồ osmdroid, lưới thông số, Predictive Back dialog
    └── HistoryScreen.kt           # Thẻ tổng kết 7 ngày, chi tiết đánh giá AI & nút xóa phiên chạy

app/src/test/java/com/example/wellstride/
└── RunCalculatorTest.kt           # JUnit4 thuần trên JVM: test Pace, chia 0, MET, lọc GPS, chống double-count & Reminder
```

---

## 10. Lộ trình Thực hiện trong 3 Ngày

| Ngày | Mục tiêu chính | Hạng mục kỹ thuật cần hoàn thành | Kiểm thử (Checkpoint) |
| :--- | :--- | :--- | :--- |
| **Ngày 1** | **Cấu hình, Dữ liệu & Lõi Tracking** | Cấu hình `libs.versions.toml` (KSP2, Room, Retrofit/Gson, osmdroid, WorkManager, Location) + `buildConfig = true` + `secrets.properties`; viết `WellStrideApp`, `RunSession`, `RunDao`, `AppDatabase`, `RunCalculator`, `TrackingStateHolder`, `TrackingService` (đủ quyền Android 14–17) và nhúng bản đồ `osmdroid`. | Biên dịch sạch không lỗi KSP/BuildConfig; bản đồ hiển thị rõ; khóa màn hình vẫn đo được quãng đường; bấm `PAUSED` không cộng giờ/bước; `DISCARD` không lưu DB; `FINISHED` lưu thành công vào Room. |
| **Ngày 2** | **UI 3 Màn hình & TTS Coach** | Hoàn thiện `HomeScreen` (3 loại mục tiêu + cân nặng), `ActiveRunScreen` (Edge-to-Edge, thanh tiến độ/nhịp pace, chặn nút Back), `HistoryScreen` (tổng kết 7 ngày + nút xóa); tích hợp `TextToSpeech` tiếng Việt (có fallback chữ) kèm bộ lọc Cooldown 180s. | Giao diện không bị thanh trạng thái đè; chọn đủ 3 loại mục tiêu (`DISTANCE`/`TIME`/`PACE`); hiển thị `--:--` khi chưa di chuyển; chạy chậm hơn $15\%$ liên tục 30s thấy app phát nhắc nhở đúng lúc. |
| **Ngày 3** | **Tích hợp AI, WorkManager, Test & Demo** | Viết `GeminiApiService` (model `gemini-3.5-flash-lite`, JSON Schema + Offline Fallback); viết `ReminderWorker` (đủ 4 điều kiện); hoàn thiện 2 nút Demo Mode; viết và chạy `RunCalculatorTest.kt`. | Pass toàn bộ Unit Test trên JVM; tắt Wi-Fi chạy xong vẫn hiện đánh giá Fallback không crash; demo trọn vẹn luồng 35 giây + AI đánh giá + nút 1-chạm + thông báo nhắc nhở trong 2 phút. |

---

## 11. Phụ lục: System Prompt & JSON Schema Chuẩn cho Gemini

Cả phản hồi từ **Gemini API** lẫn **Offline Fallback** đều tuân thủ đúng 1 định dạng JSON dưới đây để parse trực tiếp bằng Gson:

### 11.1. `systemInstruction`

> Bạn là WellStride Coach — huấn luyện viên chạy bộ cá nhân. Nhiệm vụ duy nhất của bạn là phân tích dữ liệu buổi chạy, đưa ra lời khuyên phục hồi an toàn và đề xuất mục tiêu vừa sức cho buổi chạy kế tiếp. Tuyệt đối từ chối mọi nội dung không liên quan đến chạy bộ hoặc thể dục. Trả lời bằng tiếng Việt ngắn gọn, tích cực và tuân thủ nghiêm ngặt JSON Schema đã quy định.

### 11.2. Cấu trúc `responseSchema` (`AiFeedbackResponse`)

```json
{
  "type": "OBJECT",
  "properties": {
    "score": { "type": "INTEGER", "description": "Điểm đánh giá buổi chạy từ 1 đến 10" },
    "summary": { "type": "STRING", "description": "Nhận xét tổng quan ngắn gọn trong 1-2 câu" },
    "strength": { "type": "STRING", "description": "1 điểm làm tốt nổi bật" },
    "improvement": { "type": "STRING", "description": "1 điểm cần cải thiện ở buổi tới" },
    "recoveryTip": { "type": "STRING", "description": "Gợi ý giãn cơ hoặc bù nước phù hợp lượng calo" },
    "nextGoalType": { "type": "STRING", "enum": ["DISTANCE", "TIME", "PACE"] },
    "nextGoalValue": { "type": "NUMBER", "description": "Giá trị mục tiêu cụ thể cho buổi chạy tới" }
  },
  "required": ["score", "summary", "strength", "improvement", "recoveryTip", "nextGoalType", "nextGoalValue"]
}
```

---

## 12. Định hướng Phát triển (Chuẩn Công nghiệp — Dùng cho Báo cáo)

* **Bảo mật API Key:** Chuyển toàn bộ lời gọi Gemini API qua Backend trung gian (API Gateway kết hợp JWT Auth và Rate Limiting) thay vì đóng gói key trong APK.
* **Tối ưu chi phí LLM:** Áp dụng **Context Caching** cho System Prompt và giới hạn tần suất gọi AI theo ngày cho mỗi tài khoản.
* **Lưu trữ tuyến đường & Phân tích sâu:** Nén tọa độ GPS thành Google Encoded Polyline lưu vào cơ sở dữ liệu chuỗi thời gian (TimescaleDB) để xem lại bản đồ lịch sử.
* **On-Device Machine Learning:** Tích hợp **LiteRT (TensorFlow Lite)** chạy mô hình nhẹ trên thiết bị để phân loại dáng chạy, chống gian lận lắc máy và hỗ trợ đo quãng đường chạy máy trong nhà.