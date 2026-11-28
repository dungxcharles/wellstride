# T11 — `ui/HomeScreen.kt`

> **PLAN.md:** 2.3 · **Ngày 2 / Chiều** · **Phụ thuộc:** T09, T10 · **Kiểm chứng:** [`test/verify/T11-home-screen.md`](../test/verify/T11-home-screen.md)
> **Trạng thái:** ⬜ TODO

## Mục tiêu

Màn hình thiết lập: chọn mục tiêu, chỉnh cân nặng, áp dụng gợi ý AI 1 chạm, mở Demo Mode ẩn.

## Đọc trước

- [`Spec.md`](../Spec.md) §5.1
- [`plan/t09-run-viewmodel.md`](t09-run-viewmodel.md) — nguồn dữ liệu duy nhất là `RunViewModel.ui`

## Hợp đồng API

```kotlin
package com.example.wellstride.ui

@Composable
fun HomeScreen(
    ui: RunUiState,
    latestSession: RunSession?,
    hasLocationPermission: Boolean,
    isApproximateLocationOnly: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onStart: (RunGoal) -> Unit,
    onWeightChange: (Float) -> Unit,
    onStartDemo: () -> Unit,
    onSimulateReminder: () -> Unit,
    onNavigateHistory: () -> Unit,
    modifier: Modifier = Modifier
)
```

## Việc phải làm

- [ ] Góc trên: hiển thị cân nặng hiện tại + nút chỉnh (mặc định `60 kg`), gọi `onWeightChange`, và nút chuyển sang History (`onNavigateHistory`)
- [ ] Khu vực cảnh báo quyền Location:
  - [ ] Nếu `!hasLocationPermission`: hiện thẻ giải thích cần GPS + nút mở Cài đặt (`onOpenSettings`) / xin quyền (`onRequestPermissions`), **disable nút Bắt đầu chạy**
  - [ ] Nếu `isApproximateLocationOnly`: hiện banner cảnh báo *"Bạn đang bật vị trí gần đúng, quãng đường có thể sai lệch"* + nút nâng cấp quyền (`onRequestPermissions`)
- [ ] Bộ chọn 3 loại mục tiêu (`DISTANCE` / `TIME` / `PACE`) dạng `SegmentedButton` hoặc 3 `FilterChip` (dùng `rememberSaveable` cho loại + giá trị nhập để không mất khi xoay màn hình!)
- [ ] Ô nhập `targetValue` kiểu số, validate theo bảng dưới
- [ ] Thẻ **"Gợi ý buổi chạy tới"**: chỉ hiện khi `latestSession?.nextGoalType != null && latestSession.nextGoalValue != null`; bấm 1 lần → điền sẵn vào form
- [ ] Nút **Bắt đầu chạy**: chỉ enable khi `hasLocationPermission` và `targetValue` hợp lệ; bấm → gọi `onStart(goal)` *(việc gọi `viewModel.startRun(goal)` + `ContextCompat.startForegroundService(ACTION_START)` đã tập trung ở `MainActivity`, xem T10)*
- [ ] Nhấn giữ logo **WellStride** 3 giây (`pointerInput` đo giữ đủ `3000ms` hoặc `detectTapGestures`) → mở `ModalBottomSheet` Demo Mode gồm 2 nút (`onStartDemo` và `onSimulateReminder`, nối hành vi đầy đủ ở T19)

## Validate `targetValue` (bắt buộc)

| Loại | Min | Max | Đơn vị hiển thị |
| :--- | :-: | :-: | :--- |
| `DISTANCE` | 0.5 | 50 | km |
| `TIME` | 5 | 300 | phút |
| `PACE` | 3 | 15 | phút/km |

Ngoài khoảng → disable nút Start + hiện lỗi dưới ô nhập. Không cho nhập chữ.

## Edge case bắt buộc

- DB rỗng → thẻ gợi ý **ẩn hoàn toàn** (không hiện khung trống).
- Bàn phím số: `KeyboardType.Decimal` cho DISTANCE/PACE, `Number` cho TIME.
- Đổi loại mục tiêu → xoá giá trị đã nhập (tránh 5 km thành 5 phút).
- Demo Mode chỉ mở được bằng long-press, không có nút hiển thị.

## Definition of Done

- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] Kiểm chứng tay theo [`test/verify/T11-home-screen.md`](../test/verify/T11-home-screen.md)
- [ ] Không hardcode chuỗi tiếng Việt rải rác — đưa vào `strings.xml`

## Ghi chú cho Planner

Đây là màn hình duy nhất người dùng thấy đầu tiên; ưu tiên độ rõ ràng hơn hiệu ứng.
