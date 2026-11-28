# T02 — AndroidManifest: quyền, Application, Service

> **PLAN.md:** 1.2 · **Ngày 1 / Sáng** · **Phụ thuộc:** T01 · **Kiểm chứng:** [`test/verify/T02-manifest.md`](../test/verify/T02-manifest.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Manifest khai báo đủ quyền cho GPS + bước chân + foreground service + thông báo, đăng ký `WellStrideApp` và `TrackingService`.

## Đọc trước

- [`Spec.md`](../Spec.md) §8.1 (ma trận quyền)
- [`plan/t03-app-init.md`](t03-app-init.md) (để biết tên class Application)

## Việc phải làm

- [ ] Thêm `<uses-permission>` (đúng 8 quyền, không thừa không thiếu):
  - `android.permission.INTERNET`
  - `android.permission.ACCESS_NETWORK_STATE`
  - `android.permission.ACCESS_FINE_LOCATION`
  - `android.permission.ACCESS_COARSE_LOCATION`
  - `android.permission.FOREGROUND_SERVICE`
  - `android.permission.FOREGROUND_SERVICE_LOCATION`
  - `android.permission.ACTIVITY_RECOGNITION`
  - `android.permission.POST_NOTIFICATIONS`
- [ ] Thẻ `<application>`: thêm `android:name=".WellStrideApp"`
- [ ] Đăng ký service **trước** `</application>`:

```xml
<service
    android:name=".service.TrackingService"
    android:foregroundServiceType="location"
    android:exported="false" />
```

- [ ] Giữ nguyên `MainActivity` hiện có (chưa sửa ở task này)

## Edge case bắt buộc

- `android:exported="false"` là **bắt buộc** — service không được export.
- `foregroundServiceType="location"` phải viết đúng chính tả; sai → Android 14+ ném `MissingForegroundServiceTypeException` lúc chạy.
- Không thêm `ACCESS_BACKGROUND_LOCATION` (không cần cho FGS, và sẽ bị Google Play soi).

## Definition of Done

- [ ] `./gradlew :app:processDebugMainManifest` → `BUILD SUCCESSFUL`
- [ ] File nguồn `app/src/main/AndroidManifest.xml` chứa đúng **8** thẻ `<uses-permission>` (không thừa, không thiếu)
- [ ] `app/build/intermediates/merged_manifests/debug/AndroidManifest.xml` chứa đủ cả 8 quyền + `WellStrideApp` + `TrackingService` có `foregroundServiceType="location"` và `exported="false"` *(lưu ý: merged manifest có thể chứa thêm quyền tự gộp từ WorkManager/osmdroid/AndroidX — điều này bình thường)*

## Ghi chú cho Planner

T02 chỉ xác minh manifest (build/merge), **không** cài mở app ở task này vì `WellStrideApp` được tạo ở **T03** ngay phiên kế tiếp (giữ nguyên luật 1 phiên = 1 task). Việc cài và kiểm tra app không crash thuộc DoD của T03.
