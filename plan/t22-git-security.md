# T22 — Rà soát Git & Bảo mật trước khi nộp

> **PLAN.md:** 3.8 · **Ngày 3 / Tối** · **Phụ thuộc:** tất cả · **Kiểm chứng:** [`test/verify/T22-git-security.md`](../test/verify/T22-git-security.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Không có secret nào lọt vào repo, app chạy đúng khi mất mạng, và không còn file rác.

## Việc phải làm

- [ ] `git status --short` → **không** thấy `secrets.properties`, `local.properties`, `.idea/` *(đã ignore `.idea/` từ T01)*
- [ ] `git check-ignore -v secrets.properties local.properties .idea` → cả 3 đều bị ignore
- [ ] `grep -rniE "api[_-]?key\s*=\s*[\"']?[A-Za-z0-9._-]{20,}" --include="*.kt" --include="*.xml" --include="*.kts" .` → không kết quả
  - **Đừng grep `"AIza"`** — key của dự án này có dạng `AQ.…` (định dạng mới của Google), `grep "AIza"` trả rỗng **dù key có thật** (worker đã bị lừa ở T17).
- [ ] `grep -rn "PASTE_KEY_HERE" app/src/` → không kết quả (chỉ được nằm trong `secrets.properties`)
- [ ] Xoá `ExampleUnitTest.kt` và `ExampleInstrumentedTest.kt` nếu còn
- [ ] Xoá import thừa, `TODO()` còn sót: `grep -rn "TODO()" app/src/main/` → không kết quả
- [ ] Tắt Wi-Fi + 4G, chạy Demo 35 giây → đánh giá offline hiện đúng, không crash
- [ ] Bật lại mạng, chạy Demo → Gemini trả JSON, thẻ gợi ý 1 chạm hiện ở Home

## Edge case bắt buộc

- **Không** chạy `git add -A` khi chưa kiểm `git status`. Nếu `secrets.properties` đã lỡ bị track, báo Planner ngay — **không** tự `git rm --cached` rồi commit.
- **Không** xoá `.gitignore` hiện có.
- **Không** commit. Việc commit thuộc Planner.

## Definition of Done

- [ ] Mọi lệnh grep ở trên trả về rỗng
- [ ] Offline fallback hoạt động
- [ ] Online path hoạt động
- [ ] `./gradlew testDebugUnitTest` vẫn PASS

## Ghi chú cho Planner

Task cuối cùng. Planner sẽ tự kiểm `git status` và `git check-ignore` trước khi commit đầu tiên.
