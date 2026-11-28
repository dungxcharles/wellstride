# Verify T02 — AndroidManifest

> Task: [`plan/t02-manifest.md`](../../plan/t02-manifest.md) · Loại: **kiểm tay**

## Điều kiện tiên quyết

- Đã sửa `app/src/main/AndroidManifest.xml`

## Các bước

```bash
# 1. Manifest merge không lỗi
./gradlew :app:processDebugMainManifest

# 2. Đếm đúng 8 quyền trong manifest NGUỒN (không đếm trên merged manifest vì WorkManager/osmdroid/AndroidX tự gộp thêm quyền)
grep -c "uses-permission" app/src/main/AndroidManifest.xml

# 3. Kiểm tra từng quyền trong manifest ĐÃ MERGE
MERGED=$(find app/build/intermediates -path "*merged_manifest*debug*" -name "AndroidManifest.xml" | head -1)
echo "$MERGED"
for p in INTERNET ACCESS_NETWORK_STATE ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION \
         FOREGROUND_SERVICE FOREGROUND_SERVICE_LOCATION ACTIVITY_RECOGNITION POST_NOTIFICATIONS; do
  grep -q "android.permission.$p" "$MERGED" && echo "OK   $p" || echo "THIEU $p"
done

# 4. Service khai báo đúng
grep -A3 "TrackingService" "$MERGED"

# 5. Application class
grep "WellStrideApp" "$MERGED"
```

> *Ghi chú:* Không cài/mở app ở T02 vì `WellStrideApp` được tạo ở T03 ngay phiên tiếp theo.

## Kết quả kỳ vọng

| Bước | Kỳ vọng |
| :-: | :--- |
| 1 | `BUILD SUCCESSFUL` |
| 2 | `8` (đúng 8 thẻ `uses-permission` trong `app/src/main/AndroidManifest.xml`) |
| 3 | 8 dòng `OK`, không có `THIEU` trong merged manifest |
| 4 | Thấy `android:foregroundServiceType="location"` và `android:exported="false"` |
| 5 | `android:name="com.example.wellstride.WellStrideApp"` |

## Bằng chứng cần ghi vào `evident.md`

Output bước 2, bước 3 (8 dòng OK), bước 4 và bước 5.

## Fail nếu

- Bước 2 trả về khác `8` (thừa hoặc thiếu quyền trong manifest nguồn)
- Có `THIEU` ở bước 3
- Thiếu `foregroundServiceType="location"` hoặc `exported="false"` ở bước 4
