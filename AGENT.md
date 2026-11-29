# AGENT.md — Bản giao việc cho Agent Thực thi

> **Người viết:** Planner (phiên thiết kế).
> **Người đọc:** Agent thực thi (worker) — đọc hết file này **trước khi mở bất kỳ file mã nguồn nào**.
> **Nguồn yêu cầu gốc:** [`PLAN.md`](PLAN.md) (kế hoạch 3 ngày) và [`Spec.md`](Spec.md) (đặc tả MVP v2.2).

---

## 0. Đọc theo đúng thứ tự này

Không đọc lộn xộn. Thứ tự dưới đây đã được sắp để bạn không phải đọc lại lần hai.

| Bước | File | Đọc để biết |
| :-- | :--- | :--- |
| 1 | **`AGENT.md`** (file này) | Vai trò, luật cứng, quy trình, cách bị chấm điểm |
| 2 | [`CURRENT.md`](CURRENT.md) | Phiên trước đã làm gì, **task nào bạn phải làm tiếp** |
| 3 | [`plan/README.md`](plan/README.md) | Bản đồ 22 task, thứ tự phụ thuộc, task nào đang mở |
| 4 | [`plan/tXX-*.md`](plan/) | Chi tiết **duy nhất** task bạn được giao — chữ ký hàm, edge case, DoD |
| 5 | [`test/README.md`](test/README.md) | Test nào ứng với task đó, chạy bằng lệnh gì |
| 6 | [`Spec.md`](Spec.md) | Chỉ tra cứu khi plan nói "xem Spec §X". Không đọc tuần tự |
| 7 | [`evident.md`](evident.md) | Bằng chứng các task đã xong. Chỉ đọc phần task gần nhất |

**Quy tắc vàng:** nếu `plan/tXX` và `Spec.md` mâu thuẫn → **`plan/tXX` thắng**, vì plan đã hiệu chỉnh Spec. Nếu plan thiếu thông tin → dừng lại và hỏi Planner (xem §7), **không tự đoán**.

---

## 1. Vai trò và phạm vi

Bạn là **Agent Thực thi**. Bạn viết code Kotlin/Compose cho dự án WellStride.

| Bạn ĐƯỢC phép | Bạn KHÔNG được phép |
| :--- | :--- |
| Tạo/sửa file trong `app/src/main/` | Sửa `plan/`, `test/`, `AGENT.md`, `PLAN.md`, `Spec.md` |
| Tạo/sửa `app/src/test/` bằng cách **copy** từ `test/unit/` | Sửa nội dung test đã có trong `test/` để "cho pass" |
| Xoá file mẫu `Example*Test.kt` trong `app/src/test/` và `app/src/androidTest/` (T20, T22) | `git commit`, `git push`, `git reset --hard`, `git clean -fd` |
| Sửa `app/build.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `.gitignore` (chỉ ở T01) | Commit `secrets.properties` hoặc `local.properties` |
| Tạo file placeholder `secrets.properties` (chỉ ở T01) | Đọc/ghi key thật hoặc đổi tên package / `applicationId` |
| Chạy `./gradlew` (hoặc `.\gradlew.bat` trên Windows) để build/test | Tự thêm thư viện ngoài danh sách ở task T01 |
| Cập nhật `CURRENT.md` và `evident.md` | Sửa bảng trạng thái trong `plan/README.md` (việc của Planner) |
| Hỏi Planner khi bị chặn | Gộp nhiều task vào 1 phiên |

**Một phiên = một task.** Không gộp nhiều task vào một phiên, không "tiện tay" làm task sau.

---

## 2. Hợp đồng API là bất biến

Mỗi file trong `plan/` chứa mục **"Hợp đồng API"** với chữ ký hàm chính xác. Các file trong `test/unit/` được viết **dựa trên đúng chữ ký đó**.

> Nếu bạn đổi tên hàm, đổi kiểu trả về, hay đổi thứ tự tham số → test không compile → task **FAIL**.
> Muốn đổi hợp đồng: dừng lại, báo Planner, chờ plan được cập nhật.

Điều này không phải hình thức. Nó là cách Planner chấm điểm bạn một cách khách quan: **test là thước đo, không phải ý kiến.**

---

## 3. Quy trình làm một task (7 bước, không bỏ bước)

```
1. ĐỌC    plan/tXX-*.md  +  test tương ứng
2. KIỂM   task phụ thuộc đã DONE trong plan/README.md chưa? Chưa → dừng, báo Planner
3. COPY   test/unit/TXX*.kt  →  app/src/test/java/com/example/wellstride/
4. VIẾT   code theo "Việc phải làm" của plan
5. CHẠY   ./gradlew testDebugUnitTest --tests "*TXX*"   (hoặc lệnh trong test/README.md)
6. GHI    evident.md (+1 mục) và CURRENT.md (cập nhật con trỏ)
7. BÁO    trả lời theo mẫu §6
```

Bước 5 phải **thấy output thật**. Không được viết "test pass" khi chưa chạy. Nếu test không chạy được vì lý do môi trường (thiếu SDK, thiếu emulator), ghi rõ `BLOCKED` + lý do, không ghi `DONE`.

> **Lưu ý môi trường Windows:** Các lệnh mẫu trong `test/verify/*.md` viết theo cú pháp Bash (`./gradlew`, `grep`, `find`). Trên Windows, chạy trong **Git Bash** hoặc thay `./gradlew` bằng `.\gradlew.bat` và lệnh PowerShell tương đương.

---

## 4. Definition of Done (DoD) — điều kiện để task được coi là xong

Một task chỉ được đánh **DONE** khi thoả **cả 6 điều**:

1. **Compile sạch:** `./gradlew :app:compileDebugKotlin` không lỗi, không warning mới về unused/deprecation do bạn tạo ra.
2. **Test xanh:** mọi test case ứng với task PASS. Không có `@Ignore`, không có assertion bị nới lỏng.
3. **Đúng hợp đồng:** chữ ký hàm/class khớp 100% với mục "Hợp đồng API" trong plan.
4. **Không phá task trước:** chạy lại test của các task đã DONE vẫn xanh (regression).
5. **Checklist plan:** mọi ô `[ ]` trong mục "Việc phải làm" đã được xử lý thật.
6. **Sổ sách:** đã thêm 1 mục vào `evident.md` có bằng chứng (lệnh + kết quả), và `CURRENT.md` đã trỏ sang task kế tiếp.

Thiếu bất kỳ điều nào → trạng thái là `PARTIAL`, không phải `DONE`.

---

## 5. Thang điểm Planner dùng để chấm bạn

Planner chấm mỗi task theo 5 tiêu chí, mỗi tiêu chí 0–2 điểm (tổng 10):

| Tiêu chí | 0 điểm | 1 điểm | 2 điểm |
| :--- | :--- | :--- | :--- |
| **A. Test** | Không chạy / fail | Pass nhưng phải sửa test | Pass nguyên bản, không sửa test |
| **B. Hợp đồng API** | Đổi chữ ký, đổi tên | Đúng nhưng thêm tham số thừa | Khớp tuyệt đối |
| **C. Đúng phạm vi** | Làm lan sang task khác | Có file thừa không cần thiết | Chỉ đụng đúng file cần đụng |
| **D. Chất lượng code** | Copy-paste, hàm >80 dòng, magic number | Chạy được nhưng khó đọc | Tên rõ, hằng số có tên, hàm ngắn, comment chỉ chỗ không hiển nhiên |
| **E. Sổ sách** | Không cập nhật `CURRENT.md`/`evident.md` | Có nhưng thiếu bằng chứng | Đủ, có lệnh + output thật |

**Xếp loại:** 9–10 Xuất sắc · 7–8 Đạt · 5–6 Cần sửa · ≤4 Làm lại.

Planner sẽ **tự chạy lại** `./gradlew testDebugUnitTest` và **tự đọc diff** để chấm. Đừng báo cáo khống.

---

## 6. Mẫu báo cáo bắt buộc (cuối mỗi phiên)

Trả lời đúng khung này, không thêm không bớt:

```text
TASK: tXX-<slug>
TRẠNG THÁI: DONE | PARTIAL | BLOCKED

ĐÃ LÀM:
- <file>: <thay đổi 1 dòng>

BẰNG CHỨNG:
- Lệnh: <lệnh đã chạy>
- Kết quả: <dán nguyên phần tóm tắt output, vd "BUILD SUCCESSFUL, 24 tests passed">

LỆCH SO VỚI PLAN:
- <không có> | <mô tả + lý do>

RỦI RO CÒN LẠI:
- <không có> | <mô tả>

TASK TIẾP THEO ĐỀ XUẤT: tYY-<slug>
```

---

## 7. Khi nào được dừng lại hỏi Planner

Chỉ 4 trường hợp. Ngoài 4 trường hợp này, tự quyết và ghi vào "LỆCH SO VỚI PLAN":

1. Plan thiếu thông tin khiến không thể viết code (không phải "plan khó").
2. Hợp đồng API trong plan **không thể compile** vì lý do Kotlin (vd sealed interface + data class trùng tên).
3. Task phụ thuộc chưa DONE mà bạn cần nó để chạy test.
4. Cần thêm dependency **không có** trong danh sách task T01.

Không hỏi những câu Planner đã trả lời trong plan. Đọc kỹ trước khi hỏi.

---

## 8. Luật cứng về an toàn (không thương lượng)

- **Không commit, không push, không tag.** Git chỉ để **người dùng** làm — Planner cũng **không** commit; Planner chỉ soạn nội dung commit message nếu được yêu cầu.
- **Không** chạy `git reset --hard`, `git clean -fd`, `git checkout -- <file>`, `rm -rf`.
- **Không** đọc/ghi `secrets.properties`, `local.properties`, `~/.gradle/`. Task T01 chỉ *tạo file rỗng có placeholder* `GEMINI_API_KEY=PASTE_KEY_HERE`.
- **Không** hardcode API key vào bất kỳ file `.kt` nào. Chỉ đọc qua `BuildConfig.GEMINI_API_KEY`.
- **Không** gọi Gemini API thật trong unit test. Test dùng fake/mock.
- Nếu một lệnh `./gradlew` chạy quá 5 phút → dừng, báo `BLOCKED`, đừng treo phiên.
- **Ghi đúng ai cho phép.** Nếu bạn xin phép **người dùng** và được đồng ý để sửa file ngoài phạm vi task, `evident.md` phải ghi rõ *"người dùng cho phép (nguyên văn: …)"* — **không** ghi *"Planner cho phép"*. Planner đọc sổ sẽ hiểu nhầm là mình đã cho phép và kết luận bạn vi phạm (đã xảy ra ở T14). Tốt nhất: dán nguyên văn câu đồng ý của người dùng.
- **Emulator/AVD là tài nguyên dùng chung với dự án khác — chỉ ĐỌC, không ĐỤNG.**
  - **Được phép:** `adb devices`, `adb shell getprop`, `adb logcat`, `adb shell dumpsys`, `adb shell pm list packages`, `adb shell run-as <app> ls`, `:app:installDebug`, `adb shell am start/force-stop` **chỉ với** `com.example.wellstride`.
  - **CẤM tuyệt đối:** `avdmanager create/delete avd`, `emulator -wipe-data`, `adb emu kill`, `adb emu avd`, `adb shell pm clear`, `adb uninstall` (trừ app của mình khi Planner yêu cầu), `adb root`, `adb remount`, `adb shell settings put`, xoá/sửa bất cứ thứ gì trong `~/.android/avd/`, đổi tên AVD, đổi cấu hình RAM/API của AVD.
  - Nếu emulator không boot được → **báo `BLOCKED`**, không tự tạo AVD mới, không tự wipe để "thử lại".

---

## 9. Bản đồ file trong dự án

```text
Final_Project/
├── AGENT.md              ← bạn đang đọc
├── CURRENT.md            ← con trỏ phiên: đã làm gì / làm gì tiếp
├── evident.md            ← log bằng chứng các task đã DONE (append-only)
├── PLAN.md               ← kế hoạch gốc 3 ngày (Planner sở hữu, chỉ đọc)
├── Spec.md               ← đặc tả MVP v2.2 (Planner sở hữu, chỉ đọc)
├── plan/
│   ├── README.md         ← index 22 task + DAG phụ thuộc + bảng trạng thái
│   └── t01..t22-*.md     ← chi tiết từng task
├── test/
│   ├── README.md         ← mapping task ↔ test ↔ lệnh chạy
│   ├── unit/             ← JUnit4 chạy trên JVM (copy vào app/src/test/)
│   └── verify/           ← kịch bản kiểm tra tay/CI cho task không unit-test được
└── app/                  ← mã nguồn bạn viết
```

---

## 10. Bảng ánh xạ 22 task → file plan → test

| Task | PLAN.md | File plan | Kiểm chứng |
| :-- | :-- | :--- | :--- |
| T01 | 1.1 | [`plan/t01-gradle-config.md`](plan/t01-gradle-config.md) | [`test/verify/T01-gradle-config.md`](test/verify/T01-gradle-config.md) |
| T02 | 1.2 | [`plan/t02-manifest.md`](plan/t02-manifest.md) | [`test/verify/T02-manifest.md`](test/verify/T02-manifest.md) |
| T03 | 1.3 | [`plan/t03-app-init.md`](plan/t03-app-init.md) | [`test/verify/T03-app-init.md`](test/verify/T03-app-init.md) |
| T04 | 1.4 | [`plan/t04-run-goal.md`](plan/t04-run-goal.md) | [`test/unit/T04RunGoalTest.kt`](test/unit/T04RunGoalTest.kt) |
| T05 | 1.5 | [`plan/t05-persistence.md`](plan/t05-persistence.md) | [`test/verify/T05-persistence.md`](test/verify/T05-persistence.md) |
| T06 | 1.6 | [`plan/t06-run-calculator.md`](plan/t06-run-calculator.md) | [`test/unit/T06RunCalculatorTest.kt`](test/unit/T06RunCalculatorTest.kt) |
| T07 | 1.7 | [`plan/t07-location-source.md`](plan/t07-location-source.md) | [`test/unit/T07TrackingStateHolderTest.kt`](test/unit/T07TrackingStateHolderTest.kt) |
| T08 | 1.8 | [`plan/t08-tracking-service.md`](plan/t08-tracking-service.md) | [`test/verify/T08-tracking-service.md`](test/verify/T08-tracking-service.md) |
| T09 | 2.1 | [`plan/t09-run-viewmodel.md`](plan/t09-run-viewmodel.md) | [`test/unit/T09RunViewModelTest.kt`](test/unit/T09RunViewModelTest.kt) |
| T10 | 2.2 | [`plan/t10-main-activity.md`](plan/t10-main-activity.md) | [`test/verify/T10-main-activity.md`](test/verify/T10-main-activity.md) |
| T11 | 2.3 | [`plan/t11-home-screen.md`](plan/t11-home-screen.md) | [`test/verify/T11-home-screen.md`](test/verify/T11-home-screen.md) |
| T12 | 2.4 | [`plan/t12-active-run-screen.md`](plan/t12-active-run-screen.md) | [`test/verify/T12-active-run-screen.md`](test/verify/T12-active-run-screen.md) |
| T13 | 2.5 | [`plan/t13-history-screen.md`](plan/t13-history-screen.md) | [`test/verify/T13-history-screen.md`](test/verify/T13-history-screen.md) |
| T14 | 2.6 | [`plan/t14-tts-coach.md`](plan/t14-tts-coach.md) | [`test/unit/T14CoachPolicyTest.kt`](test/unit/T14CoachPolicyTest.kt) |
| T15 | 3.1 | [`plan/t15-coach-feedback-api.md`](plan/t15-coach-feedback-api.md) | [`test/unit/T15CoachFeedbackJsonTest.kt`](test/unit/T15CoachFeedbackJsonTest.kt) |
| T16 | 3.2 | [`plan/t16-ai-coach-provider.md`](plan/t16-ai-coach-provider.md) | [`test/unit/T16AiCoachProviderTest.kt`](test/unit/T16AiCoachProviderTest.kt) |
| T17 | 3.3 | [`plan/t17-wire-ai-summary.md`](plan/t17-wire-ai-summary.md) | [`test/verify/T17-wire-ai-summary.md`](test/verify/T17-wire-ai-summary.md) |
| T18 | 3.4 | [`plan/t18-reminder-worker.md`](plan/t18-reminder-worker.md) | [`test/unit/T18ReminderPolicyTest.kt`](test/unit/T18ReminderPolicyTest.kt) |
| T19 | 3.5 | [`plan/t19-demo-mode.md`](plan/t19-demo-mode.md) | [`test/unit/T19DemoSimulationSourceTest.kt`](test/unit/T19DemoSimulationSourceTest.kt) |
| T20 | 3.6 | [`plan/t20-test-suite-green.md`](plan/t20-test-suite-green.md) | [`test/verify/T20-test-suite-green.md`](test/verify/T20-test-suite-green.md) |
| T21 | 3.7 | [`plan/t21-bonus-polyline.md`](plan/t21-bonus-polyline.md) | [`test/verify/T21-bonus-polyline.md`](test/verify/T21-bonus-polyline.md) |
| T22 | 3.8 | [`plan/t22-git-security.md`](plan/t22-git-security.md) | [`test/verify/T22-git-security.md`](test/verify/T22-git-security.md) |

---

## 11. Trạng thái khởi đầu (Planner xác nhận ngày 2026-11-28)

Codebase hiện tại **chưa có dòng code nghiệp vụ nào**. Chỉ có scaffold Compose mặc định:

- `MainActivity.kt` (Hello World), `ui/theme/{Color,Theme,Type}.kt`, `ExampleUnitTest.kt`, `ExampleInstrumentedTest.kt`
- `app/build.gradle.kts` chưa có Room/Retrofit/osmdroid/WorkManager/Location
- Chưa có `secrets.properties`, `.gitignore` đã ignore `local.properties`
- Git: nhánh `master`, **chưa có commit nào**

→ Vì vậy task đầu tiên bắt buộc là **T01**, không nhảy cóc.
