# T12 — `ui/ActiveRunScreen.kt` (bản đồ + lưới thông số)

> **PLAN.md:** 2.4 · **Ngày 2 / Chiều** · **Phụ thuộc:** T07, T09, T10 · **Kiểm chứng:** [`test/verify/T12-active-run-screen.md`](../test/verify/T12-active-run-screen.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Màn hình đang chạy: bản đồ osmdroid vẽ tuyến đường trực tiếp ở nửa trên, lưới thông số chữ lớn ở nửa dưới, chặn Back an toàn.

## Đọc trước

- [`Spec.md`](../Spec.md) §5.2
- [`plan/t07-location-source.md`](t07-location-source.md) — `TrackingState.routePoints`
- [`plan/t04-run-goal.md`](t04-run-goal.md) — `progressPercent` / `statusText`

## Hợp đồng API

```kotlin
package com.example.wellstride.ui

@Composable
fun ActiveRunScreen(
    ui: RunUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onBackRequest: () -> Unit,
    innerPadding: PaddingValues = PaddingValues()
)
```

## Việc phải làm

- [ ] Nửa trên: `AndroidView` bọc `MapView` (osmdroid) — dùng import alias `import org.osmdroid.util.GeoPoint as OsmGeoPoint` để tránh trùng tên với `com.example.wellstride.service.GeoPoint`
  - [ ] `onResume`/`onPause` của `MapView` gọi đúng vòng đời (qua `LifecycleEventObserver`)
  - [ ] `controller.setZoom(17.0)` + `setCenter` bám vị trí mới nhất
  - [ ] Vẽ `Polyline` từ `ui.tracking.routePoints` (map sang `OsmGeoPoint(it.lat, it.lon)`)
  - [ ] `onDispose { mapView.onDetach() }` — **bắt buộc**, nếu không leak
- [ ] Banner thông báo Coach: nếu `ui.tracking.coachBanner != null`, hiển thị thẻ nổi phía trên lưới thông số (phục vụ fallback khi máy thiếu TTS tiếng Việt ở T14 và thông báo hoàn thành Demo ở T19)
- [ ] Nửa dưới (áp `innerPadding` dưới/ngang): lưới 2×2 chữ lớn — `Time`, `Current Pace`, `Average Pace`, `Calories`
- [ ] Khu vực tiến độ:
  - [ ] `DISTANCE`/`TIME` → `LinearProgressIndicator` theo `goal.progressPercent(...)`
  - [ ] `PACE` → nhãn màu xanh (`Đạt nhịp`) / cam (`Chậm hơn N giây/km`) từ `goal.statusText(...)`
- [ ] Cụm nút: `Pause`/`Resume` (đổi theo `runState`), `Finish`, `Discard` (có `AlertDialog` xác nhận)
- [ ] `BackHandler { onBackRequest() }` → hiện `AlertDialog` xác nhận thay vì thoát

## Định dạng hiển thị (bắt buộc)

| Chỉ số | Khi `null` | Khi có giá trị |
| :--- | :--- | :--- |
| `Current Pace` | `--:--` | `m:ss` (vd `6:05`) |
| `Average Pace` | `--:--` | `m:ss` |
| `Time` | `00:00` | `hh:mm:ss` nếu ≥ 1 giờ, ngược lại `mm:ss` |
| `Calories` | `0` | số nguyên |

Không bao giờ hiển thị `Infinity`, `NaN`, hay `0:00` cho pace.

## Edge case bắt buộc

- `routePoints` rỗng → không vẽ `Polyline` (không crash).
- `ui.suggestDiscard == true` → hiện `AlertDialog` gợi ý `Discard`.
- Bản đồ phải **full-bleed** dưới status bar; chỉ phần lưới thông số nhận `innerPadding`.
- Khi `PAUSED`, nút đổi thành `Resume`; `Finish` và `Discard` vẫn bấm được.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] Kiểm chứng tay theo [`test/verify/T12-active-run-screen.md`](../test/verify/T12-active-run-screen.md)
- [ ] Bản đồ hiện tile, không lưới xám
- [ ] Rời màn hình 10 lần liên tiếp không tăng bộ nhớ bất thường (`onDetach` đã gọi)

## Ghi chú cho Planner

`onDetach()` là lỗi phổ biến nhất với osmdroid trong Compose. Planner sẽ kiểm tra riêng điểm này.
