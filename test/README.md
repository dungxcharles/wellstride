# test/ — Kiểm chứng cho 22 Task

> Mỗi task trong [`plan/`](../plan/) có **đúng một** file kiểm chứng ở đây.
> Quy ước đọc: [`AGENT.md`](../AGENT.md) §0.

---

## 1. Hai loại kiểm chứng

| Loại | Thư mục | Dùng khi | Cách chạy |
| :--- | :--- | :--- | :--- |
| **Unit test** | `unit/*.kt` | Logic thuần: domain, state, policy, parser | Copy vào `app/src/test/` → `./gradlew testDebugUnitTest` |
| **Verify spec** | `verify/*.md` | Cần Android runtime: Gradle, Manifest, Service, Compose, Git | Làm theo checklist tay + lệnh trong file |

Không có task nào không có kiểm chứng. 9 task unit-test được, 13 task cần kiểm tay.

---

## 2. Bảng mapping đầy đủ (22/22)

| Task | File plan | Kiểm chứng | Loại |
| :-- | :--- | :--- | :-: |
| T01 | [t01-gradle-config](../plan/t01-gradle-config.md) | [verify/T01-gradle-config](verify/T01-gradle-config.md) | tay |
| T02 | [t02-manifest](../plan/t02-manifest.md) | [verify/T02-manifest](verify/T02-manifest.md) | tay |
| T03 | [t03-app-init](../plan/t03-app-init.md) | [verify/T03-app-init](verify/T03-app-init.md) | tay |
| T04 | [t04-run-goal](../plan/t04-run-goal.md) | [unit/T04RunGoalTest.kt](unit/T04RunGoalTest.kt) | JVM |
| T05 | [t05-persistence](../plan/t05-persistence.md) | [verify/T05-persistence](verify/T05-persistence.md) | tay |
| T06 | [t06-run-calculator](../plan/t06-run-calculator.md) | [unit/T06RunCalculatorTest.kt](unit/T06RunCalculatorTest.kt) | JVM |
| T07 | [t07-location-source](../plan/t07-location-source.md) | [unit/T07TrackingStateHolderTest.kt](unit/T07TrackingStateHolderTest.kt) | JVM |
| T08 | [t08-tracking-service](../plan/t08-tracking-service.md) | [verify/T08-tracking-service](verify/T08-tracking-service.md) | tay |
| T09 | [t09-run-viewmodel](../plan/t09-run-viewmodel.md) | [unit/T09RunViewModelTest.kt](unit/T09RunViewModelTest.kt) | JVM |
| T10 | [t10-main-activity](../plan/t10-main-activity.md) | [verify/T10-main-activity](verify/T10-main-activity.md) | tay |
| T11 | [t11-home-screen](../plan/t11-home-screen.md) | [verify/T11-home-screen](verify/T11-home-screen.md) | tay |
| T12 | [t12-active-run-screen](../plan/t12-active-run-screen.md) | [verify/T12-active-run-screen](verify/T12-active-run-screen.md) | tay |
| T13 | [t13-history-screen](../plan/t13-history-screen.md) | [verify/T13-history-screen](verify/T13-history-screen.md) | tay |
| T14 | [t14-tts-coach](../plan/t14-tts-coach.md) | [unit/T14CoachPolicyTest.kt](unit/T14CoachPolicyTest.kt) | JVM |
| T15 | [t15-coach-feedback-api](../plan/t15-coach-feedback-api.md) | [unit/T15CoachFeedbackJsonTest.kt](unit/T15CoachFeedbackJsonTest.kt) | JVM |
| T16 | [t16-ai-coach-provider](../plan/t16-ai-coach-provider.md) | [unit/T16AiCoachProviderTest.kt](unit/T16AiCoachProviderTest.kt) | JVM |
| T17 | [t17-wire-ai-summary](../plan/t17-wire-ai-summary.md) | [verify/T17-wire-ai-summary](verify/T17-wire-ai-summary.md) | tay |
| T18 | [t18-reminder-worker](../plan/t18-reminder-worker.md) | [unit/T18ReminderPolicyTest.kt](unit/T18ReminderPolicyTest.kt) | JVM |
| T19 | [t19-demo-mode](../plan/t19-demo-mode.md) | [unit/T19DemoSimulationSourceTest.kt](unit/T19DemoSimulationSourceTest.kt) | JVM |
| T20 | [t20-test-suite-green](../plan/t20-test-suite-green.md) | [verify/T20-test-suite-green](verify/T20-test-suite-green.md) | tay |
| T21 | [t21-bonus-polyline](../plan/t21-bonus-polyline.md) | [verify/T21-bonus-polyline](verify/T21-bonus-polyline.md) | tay |
| T22 | [t22-git-security](../plan/t22-git-security.md) | [verify/T22-git-security](verify/T22-git-security.md) | tay |

---

## 3. Cách dùng unit test

```bash
# 1. Copy toàn bộ test vào dự án (làm 1 lần, ở T20; hoặc copy lẻ khi làm từng task)
cp test/unit/*.kt app/src/test/java/com/example/wellstride/

# 2. Chạy một task
./gradlew testDebugUnitTest --tests "*T04RunGoalTest*"

# 3. Chạy tất cả
./gradlew testDebugUnitTest

# 4. Xem báo cáo HTML
#    app/build/reports/tests/testDebugUnitTest/index.html
```

**Luật:** nếu test fail, sửa **code production**. Không sửa file trong `test/unit/`, không thêm `@Ignore`, không nới `delta` trong `assertEquals`.

---

## 4. Cách dùng verify spec

Mỗi file `verify/*.md` có 3 phần: **Điều kiện tiên quyết** → **Các bước** → **Kết quả kỳ vọng**. Làm đúng thứ tự, ghi lại output thật vào [`evident.md`](../evident.md).

Không được ghi "đã kiểm tra, OK" mà không dán output/lệnh.

> **Lưu ý trên Windows:** Các lệnh trong `verify/*.md` dùng cú pháp Bash (`./gradlew`, `find`, `grep`, `cp`). Khi làm việc trên Windows, chạy bằng **Git Bash** (khuyến nghị) hoặc chuyển sang `.\gradlew.bat` và PowerShell tương đương (`Copy-Item`, `Select-String`, `Get-ChildItem`). Với các bước kiểm DB bằng `sqlite3`, nếu thiết bị Android không cài sẵn binary `sqlite3`, dùng **App Inspection → Database Inspector** của Android Studio.

---

## 5. Số lượng test kỳ vọng

| File | Số test case |
| :--- | :-: |
| `T04RunGoalTest.kt` | 22 |
| `T06RunCalculatorTest.kt` | 40 |
| `T07TrackingStateHolderTest.kt` | 15 |
| `T09RunViewModelTest.kt` | 11 |
| `T14CoachPolicyTest.kt` | 16 |
| `T15CoachFeedbackJsonTest.kt` | 13 |
| `T16AiCoachProviderTest.kt` | 18 |
| `T18ReminderPolicyTest.kt` | 15 |
| `T19DemoSimulationSourceTest.kt` | 12 |
| **Tổng** | **162** |

Nếu `./gradlew testDebugUnitTest` báo số test khác đáng kể, đã có file bị sửa hoặc bị bỏ sót.
