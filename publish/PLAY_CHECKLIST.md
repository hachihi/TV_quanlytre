# Danh sách việc cần làm để đăng lên Google Play

## A. Chuẩn bị (một lần)
1. Chạy `rebrand.bat` (tên app, applicationId, email, link chính sách quyền riêng tư; thêm `-Logo` để tạo icon).
2. Đăng `publish/privacy-policy.md` lên một trang web công khai (GitHub Pages là đủ) và dán link vào bước 1.
3. Chạy `make-keystore.bat` để tạo khóa ký. **Sao lưu `release.jks` và `keystore.properties` ra nơi an toàn.**
4. Chạy `build-release.bat` → lấy `release\app-release.aab`.
5. Tạo tài khoản nhà phát triển Google Play (phí đăng ký một lần, hiện là 25 USD). Kiểm tra trong Play Console các yêu cầu hiện hành cho tài khoản mới, ví dụ kiểm thử kín với một số người trong khoảng 2 tuần trước khi phát hành công khai.

## B. Khai báo trong Play Console
- **Bật Play App Signing** khi tạo ứng dụng (nếu mất khóa upload vẫn lấy lại được).
- **Chính sách quyền riêng tư:** dán link trang đã đăng.
- **Data safety:** ứng dụng không thu thập dữ liệu gửi về nhà phát triển. Micro: âm thanh do dịch vụ nhận diện của hệ điều hành xử lý, ứng dụng không ghi hay lưu. Hãy đối chiếu lại với bản chính sách và các câu hỏi thực tế trong form.
- **Quyền nhạy cảm cần giải trình:**
  - `RECORD_AUDIO`: điều khiển bằng giọng nói.
  - `FOREGROUND_SERVICE_MEDIA_PLAYBACK`: giữ máy chủ phát tệp lên TV khi màn hình tắt.
  - `WRITE_SETTINGS`: chỉ để đổi hướng xoay khi chiếu màn hình. **Đây là quyền Google xem xét kỹ.** Nếu bị từ chối: xóa dòng `WRITE_SETTINGS` trong `AndroidManifest.xml` và bỏ ba nút xoay trong `ScreenMirrorCard.kt`; chức năng chiếu vẫn dùng được, người dùng xoay bằng thanh cài đặt nhanh.
- **Phân loại nội dung (content rating):** điền bảng câu hỏi, ứng dụng tiện ích, không bạo lực, không quảng cáo.
- **Đối tượng:** người lớn / mọi lứa tuổi, không nhắm tới trẻ em.
- **Quảng cáo:** không có.

## C. Trước khi bấm phát hành
- Cài `app-release.apk` lên ít nhất 2 điện thoại và thử với ít nhất 2 loại TV: ghép nối PIN, bấm phím, phát video, chiếu màn hình, tắt/mở lại app.
- Kiểm tra `update.json` đã đưa lên link https và `versionCode` lớn hơn bản đang cài khi có bản mới.
- Mỗi bản cập nhật: tăng `versionCode` và `versionName` trong `app/build.gradle.kts`, build lại, tải AAB mới.
- Tùy chọn: thử thu nhỏ mã `gradlew bundleRelease -Pminify=true` và kiểm thử lại toàn bộ trước khi dùng.
