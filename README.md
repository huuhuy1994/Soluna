# Soluna

Ứng dụng thời tiết, đồng hồ và Lịch Âm Việt Nam cho Android, kèm 9 widget kính lỏng. Viết bằng Kotlin, Jetpack Compose và RemoteViews.

## Tải APK

Tải ở mục **Releases**. Chỉ cần cài một lần, các bản sau Soluna tự cập nhật.

Khi chuyển từ bản 1.x lên 2.0, Android có thể báo xung đột chữ ký. Trong Soluna cũ, mở **Cài đặt → Xuất JSON** để sao lưu, gỡ app cũ, cài bản mới, rồi chọn **Cài đặt → Khôi phục**. Từ bản 2.0 trở đi các APK dùng chung một khoá ký nên cài đè lên nhau được.

## Mở bằng Android Studio

1. Cần JDK 17 và Android Studio Ladybug trở lên.
2. **File → Open**, chọn thư mục dự án, chờ Gradle đồng bộ.
3. Chọn máy rồi bấm **Run**.

## Thiết lập trên máy ColorOS

Mở **Soluna → Cài đặt → Để widget luôn chạy** và cho phép từng mục. Với "Tự khởi chạy", ColorOS không cho app biết đã bật hay chưa, nên hãy kiểm tra trong màn hình cài đặt mở ra.

## Cấu trúc

| Thư mục | Nội dung |
| --- | --- |
| `domain/` | Thuật toán Âm lịch, phân tích thời tiết (không phụ thuộc giao diện, có kiểm thử) |
| `data/` | Gọi API, lưu trữ, đồng bộ Lịch Google |
| `ui/theme`, `ui/components` | Màu trời, thang chữ, mặt kính và các thành phần dùng chung |
| `ui/map` | Bản đồ nền, lớp mưa radar, thao tác kéo và chụm |
| `ui/screens` | Thời tiết, Lịch, Widget, Cài đặt |
| `widget/`, `worker/`, `tile/` | Widget, tác vụ nền, nhắc nhở, ô Cài đặt nhanh |

## Nguồn dữ liệu và giấy phép

- Thời tiết và không khí: [Open-Meteo](https://open-meteo.com) (CC BY 4.0), [WAQI](https://waqi.info) khi có mã riêng
- Radar: [RainViewer](https://www.rainviewer.com), bản miễn phí cho mục đích cá nhân
- Bản đồ nền nhúng sẵn trong app: [Natural Earth](https://www.naturalearthdata.com) (miền công cộng), [GeoNames](https://www.geonames.org) (CC BY 4.0). Dựng bằng `tools/build_basemap.py`
- Phông chữ Be Vietnam Pro (OFL), biểu tượng Material Icons (Apache 2.0), xem thư mục `licenses/`

## Build, phát hành và tự cập nhật

Ứng dụng tự cập nhật, không cần tải và cài lại:

1. Mỗi thay đổi mã trên `main` được GitHub Actions kiểm thử, ký và đăng thành một bản phát hành mới, kèm `update.json` (mã phiên bản, dung lượng, SHA-256). Chỉ sửa tệp `.md` thì không phát hành.
2. Ứng dụng đọc `update.json` khoảng 6 giờ một lần, tự tải bản mới, đối chiếu SHA-256 và chữ ký rồi cài khi bạn không dùng tới. Dữ liệu giữ nguyên.
3. Điều kiện: đã bật “Cho phép cài ứng dụng từ nguồn này” cho ứng dụng (hỏi một lần khi mở), và mọi bản đều ký cùng một khóa.

Muốn tắt hoặc cập nhật ngay: ô “Tự cập nhật” trong phần cài đặt của ứng dụng. Mã nằm ở `AutoUpdate.java`, kịch bản phát hành ở `tools/phat-hanh.sh`.

Khóa ký nằm trong secret `KHOA_KY` (Settings > Secrets and variables > Actions), là một dòng JSON gồm `ks` (tệp khóa dạng base64), `pass`, `alias`. Không đưa tệp khóa hay mật khẩu vào repo.
