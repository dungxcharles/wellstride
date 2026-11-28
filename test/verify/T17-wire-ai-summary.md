# Verify T17 — Nối AI vào ViewModel & Summary

> Task: [`plan/t17-wire-ai-summary.md`](../../plan/t17-wire-ai-summary.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- T09, T16 xong
- `secrets.properties` đã có key Gemini thật (nếu muốn test luồng online)

## Các bước

```bash
# 1. Unit test của T09 phải vẫn xanh (không hồi quy)
./gradlew testDebugUnitTest --tests "*T09RunViewModelTest*"

# 2. Cài app
./gradlew :app:installDebug
```

## Ma trận kiểm tay

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Chạy đủ > 50 m rồi `Finish` (có mạng) | Chỉ số hiện **ngay**; khung AI có `CircularProgressIndicator`; vài giây sau hiện điểm `/10` + 4 mục nhận xét |
| 2 | Tắt Wi-Fi + 4G, chạy > 50 m, `Finish` | Không crash; thẻ đánh giá hiện nội dung từ `OfflineRuleCoachProvider` |
| 3 | Bấm `Finish` 2 lần liên tiếp | Chỉ **1** bản ghi trong History |
| 4 | Chạy 20 m rồi `Finish` | Gợi ý `Discard`, **không** có bản ghi mới |
| 5 | Sau bước 1, về Home | Thẻ "Gợi ý buổi chạy tới" hiện đúng `nextGoal` AI trả |
| 6 | Kiểm tra `aiFeedback` trong DB | Là chuỗi JSON 7 trường, không phải text thô |

## Kiểm tra thứ tự "lưu trước, gọi AI sau"

```bash
# Xoá app, chạy 1 buổi, Finish, rồi ngay lập tức kill app trước khi AI trả về
adb shell am force-stop com.example.wellstride
adb shell run-as com.example.wellstride \
  sqlite3 databases/wellstride.db "SELECT id, distanceMeters, score FROM run_sessions;"
```

**Kỳ vọng:** bản ghi **vẫn tồn tại** (có thể `score` là `NULL`). Nếu bản ghi biến mất → AI được gọi trước khi lưu → sai thứ tự.

## Bằng chứng cần ghi vào `evident.md`

Bảng 6 dòng + output truy vấn SQL ở trên.

## Fail nếu

- UI bị chặn trong lúc chờ AI (không hiện chỉ số ngay)
- Mất bản ghi khi kill app giữa lúc gọi AI
- Bấm Finish 2 lần tạo 2 bản ghi
- `aiFeedback` lưu text thô thay vì JSON
