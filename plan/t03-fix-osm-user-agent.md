# T03-FIX — `userAgentValue` osmdroid (tile OSM 403)

> **PLAN.md:** 2.1 (sửa lỗi của T03) · **Ngày 2 / Chiều** · **Phụ thuộc:** T03, T12 · **Kiểm chứng:** [`test/verify/T12-active-run-screen.md`](../test/verify/T12-active-run-screen.md) bước 1
> **Trạng thái:** ⬜ TODO

## Vì sao có task này

T12 phát hiện mọi tile trả *"403 Access blocked — App is not following the tile usage policy of OpenStreetMap's volunteer-run servers"*. Planner đã kiểm chứng độc lập bằng `curl`:

```text
UA = com.example.wellstride                  -> x-blocked: Access denied…     6 725 B  (ảnh chặn)
UA = WellStride/1.0 (com.example.wellstride) -> X-TileRender: azure-01…       22 049 B (tile Hà Nội thật)
```

Thứ tự `load()` → `userAgentValue` trong `WellStrideApp.kt` **đã đúng**. Lỗi duy nhất là **giá trị** UA: OSM chặn UA chỉ là package name. Không sửa thì Spec §5.2 ("bản đồ osmdroid") coi như không đạt khi bảo vệ.

## Việc phải làm

- [ ] `app/src/main/java/com/example/wellstride/WellStrideApp.kt`, **đúng 1 dòng**:

  ```kotlin
  Configuration.getInstance().userAgentValue = "WellStride/1.0 ($packageName)"
  ```

- [ ] **Không** đổi thứ tự `load()` / `userAgentValue` (vẫn phải set **sau** `load()`).
- [ ] **Không** sửa bất kỳ file nào khác.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL, không warning
- [ ] `./gradlew testDebugUnitTest` → vẫn **151/151**
- [ ] `installDebug` rồi vào `ActiveRunScreen` → **tile bản đồ thật**, không còn ảnh 403, không lưới xám
- [ ] `adb logcat` không có `403` mới khi pan/zoom bản đồ
- [ ] `git status` chỉ có `WellStrideApp.kt` (+ `CURRENT.md`/`evident.md`)

## Ghi chú cho Planner

Đây là task **1 dòng** — nếu worker sửa nhiều hơn 1 dòng trong `WellStrideApp.kt` thì đã lan phạm vi. Planner kiểm bằng `git diff --stat`: phải là `1 insertion(+), 1 deletion(-)`.

Sau khi T03-FIX xong, chạy lại **bước 1** của [`test/verify/T12-active-run-screen.md`](../test/verify/T12-active-run-screen.md) để đóng nốt T12.
