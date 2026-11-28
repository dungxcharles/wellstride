# Verify T20 — Toàn bộ Unit Test xanh

> Task: [`plan/t20-test-suite-green.md`](../../plan/t20-test-suite-green.md) · Loại: **kiểm tay (chạy lệnh)**

## Điều kiện tiên quyết

- T04–T19 xong
- Đã copy đủ 9 file từ [`test/unit/`](../unit/) sang `app/src/test/java/com/example/wellstride/`

## Các bước

```bash
# 1. Đủ 9 file test trong dự án
ls app/src/test/java/com/example/wellstride/

# 2. Không có test bị bỏ qua
grep -rn "@Ignore" app/src/test/ && echo "CO @Ignore -> FAIL" || echo "OK: khong co @Ignore"

# 3. Không có test mặc định còn sót
ls app/src/test/java/com/example/wellstride/ExampleUnitTest.kt 2>/dev/null && echo "CAN XOA ExampleUnitTest" || echo "OK"

# 4. Chạy toàn bộ
./gradlew testDebugUnitTest

# 5. Đếm test đã chạy
grep -o 'tests="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml | sort | uniq -c
```

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 1 | 9 file: `T04…`, `T06…`, `T07…`, `T09…`, `T14…`, `T15…`, `T16…`, `T18…`, `T19…` |
| 2 | `OK: khong co @Ignore` |
| 3 | `OK` |
| 4 | `BUILD SUCCESSFUL`, `0 failed` |
| 5 | Tổng **162** test |

## Đối chiếu số test từng file

| File | Kỳ vọng |
| :--- | :-: |
| `T04RunGoalTest` | 22 |
| `T06RunCalculatorTest` | 40 |
| `T07TrackingStateHolderTest` | 15 |
| `T09RunViewModelTest` | 11 |
| `T14CoachPolicyTest` | 16 |
| `T15CoachFeedbackJsonTest` | 13 |
| `T16AiCoachProviderTest` | 18 |
| `T18ReminderPolicyTest` | 15 |
| `T19DemoSimulationSourceTest` | 12 |

## Bằng chứng cần ghi vào `evident.md`

Dán nguyên dòng cuối của `./gradlew testDebugUnitTest` và output bước 5.

## Fail nếu

- Có `@Ignore`
- Số test ít hơn 162 (đã bỏ sót file hoặc xoá test)
- Test fail mà nguyên nhân là test bị sửa (so `diff` với `test/unit/`)
- `ExampleUnitTest.kt` vẫn còn
