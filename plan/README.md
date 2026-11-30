# plan/ — 22 Task Chi tiết

> Sinh ra từ [`PLAN.md`](../PLAN.md) (mục 3). Mỗi file là **một task**, tự chứa đủ thông tin để thực thi mà không cần mở `PLAN.md`.
> Quy ước đọc: [`AGENT.md`](../AGENT.md) §0.
> Số T là ID theo PLAN.md không phải thứ tự thực thi.
---

## 1. Bảng trạng thái

Planner cập nhật cột **Trạng thái** sau mỗi phiên. Worker **không sửa file này**.

| Task | Tên | Ngày | Phụ thuộc | Trạng thái |
| :-- | :--- | :-: | :--- | :--- |
| [T01](t01-gradle-config.md) | Gradle, KSP2, secrets, BuildConfig | 1 | — | ✅ DONE |
| [T02](t02-manifest.md) | AndroidManifest: quyền, Application, Service | 1 | T01 | ✅ DONE |
| [T03](t03-app-init.md) | `WellStrideApp` + `AppContainer` | 1 | T02, T05, T07, T16 | ✅ DONE |
| [T03-FIX](t03-fix-osm-user-agent.md) | Sửa `userAgentValue` osmdroid — tile OSM 403 | 2 | T03, T12 | ✅ DONE (9/10) |
| [T04](t04-run-goal.md) | `domain/RunGoal.kt` (OCP #3) | 1 | T01 | ✅ DONE |
| [T05](t05-persistence.md) | Room entity/DAO/DB + `RunRepository` + `UserPrefs` | 1 | T01, T04 | ✅ DONE |
| [T06](t06-run-calculator.md) | `domain/RunCalculator.kt` (thuần, primitive) | 1 | T01 | ✅ DONE |
| [T07](t07-location-source.md) | `LocationSource` (OCP #1) + `TrackingStateHolder` | 1 | T04, T06 | ✅ DONE |
| [T08](t08-tracking-service.md) | `TrackingService` (FGS, 4 trạng thái) | 1 | T03, T05, T06, T07 | ✅ DONE |
| [T09](t09-run-viewmodel.md) | `RunViewModel` | 2 | T05, T07, T15, T16 | ✅ DONE |
| [T10](t10-main-activity.md) | `MainActivity`: Edge-to-Edge & quyền runtime | 2 | T03, T08, T09 | ✅ DONE |
| [T11](t11-home-screen.md) | `HomeScreen` | 2 | T09, T10 | ✅ DONE (9/10) |
| [T12](t12-active-run-screen.md) | `ActiveRunScreen` + osmdroid Polyline | 2 | T07, T09, T10 | ✅ DONE (9/10) |
| [T13](t13-history-screen.md) | `HistoryScreen` + thẻ 7 ngày | 2 | T05, T09, T10, T15 | ✅ DONE (9/10) |
| [T14](t14-voice-coach.md) | TTS Coach tiếng Việt + cooldown | 2 | T06, T08 | ✅ DONE |
| [T15](t15-coach-feedback-api.md) | `CoachFeedback` + `GeminiApiService` | 3 | T01, T04 | ✅ DONE |
| [T16](t16-ai-coach-provider.md) | `AiCoachProvider` ×3 (OCP #2) | 3 | T15 | ✅ DONE |
| [T17](t17-wire-ai-summary.md) | Nối AI vào ViewModel + Summary | 3 | T09, T13, T16 | ✅ DONE (9/10) |
| [T18](t18-reminder-worker.md) | `ReminderWorker` 4 điều kiện | 3 | T03, T05, T06 | ✅ DONE |
| [T19](t19-demo-mode.md) | `DemoSimulationSource` + menu ẩn | 3 | T07, T08, T09, T11, T14, T18 | ✅ DONE (10/10) |
| [T20](t20-test-suite-green.md) | Toàn bộ unit test xanh | 3 | T04–T19 | ✅ DONE (10/10) |
| [T20-FIX](t20-fix-pace-goal.md) | `PACE`: nextGoal phải khó hơn, không dễ hơn | 3 | T17, T20 | ✅ DONE (9/10) |
| [T21](t21-bonus-polyline.md) | *(Bonus)* Xem lại Polyline ở Lịch sử | 3 | T05, T09, T13 | ✅ DONE (10/10) |
| [T22](t22-git-security.md) | Rà soát Git & bảo mật trước khi nộp | 3 | tất cả | ✅ DONE (10/10) |

Ký hiệu: ⬜ TODO · 🟨 ĐANG LÀM · ✅ DONE · 🟥 BLOCKED · ⏭️ BỎ QUA

---

## 2. Đồ thị phụ thuộc

```text
T01 ──┬──► T04 ──┬──► T15 ──► T16 ──────────────────┐
      │          │                                  │
      │          ├──► T05 ──────────────────────────┼──► T03 ──► T08 ──► T14
      │          │                                  │     ▲       │
      ├──► T06 ──┴──► T07 ──────────────────────────┘     │       ▼
      │                                                   │      T10 ──┬──► T11 ──┐
      └──► T02 ───────────────────────────────────────────┘       ▲    ├──► T12   │
                                                                  │    └──► T13 ──┼──► T17
T05, T07, T15, T16 ──► T09 ───────────────────────────────────────┘               │
T03, T05, T06      ──► T18 ───────────────────────────────────────────────────────┼──► T19
T04..T19           ──► T20 ──► T22
T05, T09, T13      ──► T21 (bonus) ──► T22
```

**Đường găng (critical path):** `T01 → T04 → T07 → T03 → T08 → T10 → T12`.
*Ghi chú:* Đưa `T15 → T16` lên Đợt B giúp `AppContainer` (T03), `RunViewModel` (T09) và `HistoryScreen` (T13) biên dịch sạch **không cần tạo stub tạm** và không lỗi phụ thuộc ngược. Nếu trễ, ưu tiên giữ đường găng; T21 (bonus) cắt trước tiên.

---

## 3. Thứ tự thực thi đề xuất

Chia thành **7 đợt** (mỗi đợt gom các task cùng giai đoạn để dễ theo dõi; vẫn tuân thủ nguyên tắc **1 phiên = 1 task** trong `AGENT.md`):

| Đợt | Task (lần lượt từng phiên) | Kết thúc khi |
| :-: | :--- | :--- |
| **A** | T01 | `./gradlew :app:assembleDebug` BUILD SUCCESSFUL, KSP2 + BuildConfig sẵn sàng |
| **B** | T04 → T06 → T15 → T16 | Toàn bộ unit test thuần JVM (`T04`, `T06`, `T15`, `T16`) xanh |
| **C** | T05 → T07 | KSP sinh `RunDao_Impl`, `T07TrackingStateHolderTest` xanh |
| **D** | T02 → T03 → T18 | Manifest chuẩn, `WellStrideApp` + `AppContainer` thật (không stub), `T18ReminderPolicyTest` xanh |
| **E** | T08 → T14 | Foreground Service ổn định + TTS Coach + `T14CoachPolicyTest` xanh |
| **F** | T09 → T10 → T11 → T12 → T13 → T17 | `T09RunViewModelTest` xanh, đủ 3 màn hình + luồng Summary AI |
| **G** | T19 → T20 → T21 (bonus) → T22 | `T19` + toàn bộ unit test xanh 100%, sẵn sàng bảo vệ |

---

## 4. Quy ước chung cho mọi task

- **Package gốc:** `com.example.wellstride` (không đổi).
- **Không dùng Hilt/Dagger.** Manual DI qua `AppContainer`.
- **Không dùng `android.location.Location` trong `domain/`.** Chỉ kiểu nguyên thủy (`Double`, `Float`, `Long`, `Int`).
- **Chuỗi hiển thị tiếng Việt** đặt trong `strings.xml` nếu là UI; nếu là logic thuần (test) thì trả về `String` trực tiếp.
- **Định dạng số** trong test dùng `Locale.US` để không phụ thuộc locale máy.
- Mỗi task xong phải để lại **1 mục trong [`evident.md`](../evident.md)**.
