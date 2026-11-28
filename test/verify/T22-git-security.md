# Verify T22 — Rà soát Git & Bảo mật

> Task: [`plan/t22-git-security.md`](../../plan/t22-git-security.md) · Loại: **kiểm tay (chạy lệnh)**

## Điều kiện tiên quyết

- Tất cả task khác đã DONE hoặc SKIPPED

## Các bước

```bash
# 1. Không có secret hay .idea/ nào bị track
git status --short
git check-ignore -v secrets.properties local.properties .idea

# 2. Không có API key trong source
grep -rn "AIza" --include="*.kt" --include="*.xml" --include="*.kts" . && echo "FAIL: co key" || echo "OK: khong co key"

# 3. Placeholder không lọt vào source
grep -rn "PASTE_KEY_HERE" app/src/ && echo "FAIL" || echo "OK"

# 4. Không còn TODO() rỗng
grep -rn "TODO()" app/src/main/ && echo "FAIL" || echo "OK"

# 5. Không còn file test mẫu
find app/src -name "Example*Test.kt"

# 6. Toàn bộ test vẫn xanh
./gradlew testDebugUnitTest
./gradlew :app:assembleDebug
```

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 1 | `git status` không có `secrets.properties`, `local.properties`, `.idea/`; `check-ignore` in ra 3 dòng |
| 2 | `OK: khong co key` |
| 3 | `OK` |
| 4 | `OK` |
| 5 | Không in gì |
| 6 | `BUILD SUCCESSFUL` cả 2 lệnh |

## Kiểm tra offline fallback

| # | Thao tác | Kỳ vọng |
| :-: | :--- | :--- |
| 1 | Tắt Wi-Fi + 4G, chạy Demo 35 giây | Đánh giá offline hiện đủ 5 mục, không crash |
| 2 | Bật mạng, chạy Demo 35 giây | Gemini trả JSON, Home hiện thẻ gợi ý 1 chạm |

## Bằng chứng cần ghi vào `evident.md`

Output của cả 6 lệnh + bảng 2 dòng offline/online.

## Fail nếu

- Bất kỳ bước 1–5 in ra `FAIL` hoặc có kết quả
- `secrets.properties` đã bị track (báo Planner ngay, **không** tự `git rm --cached`)
- Offline crash

## Cấm

- Không `git add -A` trước khi kiểm bước 1
- Không commit — việc commit thuộc Planner
