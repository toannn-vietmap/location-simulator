# VietMap Location Simulator

Ứng dụng Android giả lập (mock) GPS của thiết bị thật để phục vụ test SDK navigation.
Khi nhấn **Bắt đầu**, app build route từ vị trí hiện tại tới điểm đến (chọn bằng long-tap trên
bản đồ), giải mã geometry rồi đẩy vị trí giả lần lượt theo từng điểm trên route. Mọi
`LocationEngine` của thiết bị/SDK (GPS, Network, Fused) đều nhận được vị trí giả này.

## Tính năng
- Một màn hình bản đồ duy nhất (VietMap Maps SDK + Jetpack Compose).
- **Long-tap** trên bản đồ để đặt điểm đến.
- Build route qua **VietMap Route API v3**, tự giải mã geometry (Google polyline precision 5).
- Di chuyển **tốc độ không đổi + nội suy** điểm trung gian (chỉnh tốc độ km/h và tần suất cập nhật trên UI).
- Đẩy mock vào **GPS + Network + Fused** provider.
- Vẽ route line + chấm đỏ vị trí hiện tại, camera tự bám theo.
- Bảng điều khiển ở đáy **kéo thả được** để không che điểm vị trí.
- Tự giải phóng test provider khi Kết thúc hoặc thoát app (khôi phục GPS thật).

## Yêu cầu môi trường
- **Android Studio** (bản hỗ trợ AGP 9.x) và **JDK 17+**.
- Thiết bị/emulator chạy **Android 12 (API 31) trở lên** — `addTestProvider` cho Fused provider
  yêu cầu API 31. App vẫn cài được từ minSdk 24 nhưng nút Bắt đầu chỉ hoạt động ở API ≥ 31.
- Build hiện hành: Gradle 9.4.1, Kotlin 2.2.10, compileSdk 36.

## Cấu hình bắt buộc trước khi chạy

### 1. Điền API key vào `local.properties`
File `local.properties` (không commit vào VCS) cần 2 key của VietMap:

```properties
sdk.dir=/đường/dẫn/Android/sdk

# Key dùng cho Route API v3 (build route)
VIETMAP_API_KEY=<api_key_cua_ban>
# Key dùng cho map style / tiles (hiển thị bản đồ)
VIETMAP_TILEMAP_KEY=<tilemap_key_cua_ban>
```

Hai key được nạp vào `BuildConfig.VIETMAP_API_KEY` và `BuildConfig.VIETMAP_TILEMAP_KEY` lúc build
(xem [app/build.gradle.kts](app/build.gradle.kts)). Lấy key tại trang quản trị VietMap:
https://maps.vietmap.vn/

> Chưa điền key thì app vẫn mở được nhưng **bản đồ sẽ không tải tile** và **build route sẽ lỗi**.
> Sau khi sửa `local.properties`, cần **Sync/Rebuild** lại để key mới được nạp vào `BuildConfig`.

### 2. Chọn app làm "Mock location app" trên thiết bị
Đây là yêu cầu bắt buộc của Android để app được phép cung cấp vị trí giả:

1. Bật **Developer Options** (Settings → About phone → bấm *Build number* 7 lần).
2. Vào **Settings → System → Developer options → Select mock location app**.
3. Chọn **LocationSimulator**.

> Thiếu bước này, khi nhấn Bắt đầu app sẽ báo lỗi `SecurityException` kèm hướng dẫn.

### 3. Cấp quyền vị trí
Mở app lần đầu sẽ hỏi quyền **Location** — chọn **Allow**. Quyền này dùng để lấy GPS thật làm
điểm xuất phát của route.

## Build & chạy
Qua Android Studio: mở project, Sync Gradle, chọn thiết bị và **Run**.

Hoặc qua dòng lệnh:
```bash
./gradlew :app:assembleDebug          # build APK debug
./gradlew :app:installDebug           # cài lên thiết bị/emulator đang kết nối
```

## Cách sử dụng
1. Mở app, chờ bản đồ tải.
2. **Long-tap** lên vị trí muốn đến để đặt điểm đến (chấm xanh). Điểm đầu lấy từ GPS thật của thiết bị.
3. (Tuỳ chọn) Kéo slider **Tốc độ** và **Tần suất cập nhật** trong bảng điều khiển.
4. Nhấn **Bắt đầu**: app build route, vẽ đường đi (xanh), rồi chấm đỏ chạy dọc route — đồng thời
   đẩy vị trí giả ra cho toàn hệ thống.
5. Nhấn **Kết thúc** để dừng và gỡ test provider (khôi phục GPS thật).
6. Kéo thanh handle ở bảng điều khiển **xuống** nếu nó che mất điểm vị trí.

## Ghi chú kỹ thuật
- **Điểm đầu** = GPS thật (last-known) tại lúc nhấn Bắt đầu; nếu chưa có fix, dùng mặc định TP.HCM.
- **Mô hình di chuyển**: mỗi tick đi `tốc_độ × Δt` mét dọc polyline rồi nội suy toạ độ giữa hai đỉnh —
  không nhảy giật qua từng vertex. Tần suất cập nhật nhỏ hơn (vd 100ms ≈ 10 Hz) cho chuyển động mượt hơn.
- AGP 9 có **built-in Kotlin**: project không apply `org.jetbrains.kotlin.android` (sẽ xung đột), chỉ
  dùng plugin Compose.

## Cấu trúc chính
| Thành phần | Vai trò |
|---|---|
| [LocationSimulatorEngine.kt](app/src/main/java/com/mapzone/locationsimulator/LocationSimulatorEngine.kt) | Engine mock GPS: install test provider, nội suy theo tốc độ, cleanup |
| [data/RouteRepository.kt](app/src/main/java/com/mapzone/locationsimulator/data/RouteRepository.kt) | Gọi Route API v3 + giải mã geometry |
| [util/PolylineDecoder.kt](app/src/main/java/com/mapzone/locationsimulator/util/PolylineDecoder.kt) | Giải mã polyline (precision 5) → danh sách toạ độ |
| [util/GeoMath.kt](app/src/main/java/com/mapzone/locationsimulator/util/GeoMath.kt) | Haversine, nội suy, bearing |
| [ui/MapScreen.kt](app/src/main/java/com/mapzone/locationsimulator/ui/MapScreen.kt) | MapView + vẽ route/chấm đỏ + camera follow |
| [ui/SimulatorScreen.kt](app/src/main/java/com/mapzone/locationsimulator/ui/SimulatorScreen.kt) | Bảng điều khiển kéo thả (tốc độ, tần suất, Bắt đầu/Kết thúc) |
| [MainViewModel.kt](app/src/main/java/com/mapzone/locationsimulator/MainViewModel.kt) | State + điều phối engine/repository |
