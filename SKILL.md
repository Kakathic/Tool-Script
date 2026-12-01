---
name: tool-script
description: Quy tắc làm việc và quy ước giao diện cho dự án Android Tool Script (Kotlin, Jetpack Compose, Miuix). Dùng khi sửa code, thêm tính năng hoặc chỉnh giao diện của ứng dụng này.
---

# Tool Script

Ứng dụng Android viết bằng Kotlin, Jetpack Compose và thư viện Miuix. Mã nguồn nằm trong `app/src/main/kotlin/com/tool/script/`.

## Quy tắc làm việc

1. Sau khi sửa code, luôn liệt kê các chỗ đã thay đổi (file, dòng, giá trị cũ và mới) và các chỗ bị ảnh hưởng gián tiếp.
2. Luôn hỏi người dùng xác nhận thay đổi sau khi giao, nêu rõ những điểm còn phân vân.
3. Chỉ giao các file đã sửa, đóng gói trong một file zip giữ nguyên đường dẫn dự án (ví dụ `app/src/main/kotlin/...`), không gửi file rời.
4. Kiểm tra lại code sau khi sửa tránh build lỗi, tránh thiếu import, người dùng sẽ tự build, nên không cần build project.
5. Chỉ cập nhật CHANGELOG.md khi có thay đổi về tính năng, các thay đổi về ui không cần ghi, tài liệu ghi vào các tệp trong thư mục docs.
6. Trả lời bằng tiếng Việt, ngắn gọn, đi thẳng vào nguyên nhân và cách sửa.

## Quy ước giao diện

- Ưu tiên dùng miuix đã có
- Icon ưu tiên dùng bộ Material Icons dạng bo tròn (Rounded) trên fonts.google.com/icons (icon.set=Material+Icons); chỉ khi bộ này không có thì tham khảo Material Symbols Rounded: SVG đặt trong `assets/configs/icons/` hoặc Vector Drawable trong `res/drawable`, không dùng icon của Miuix
- Hỗ trợ cả màn hình dọc và ngang

### Lề và khoảng cách

- Lề ngang là 16dp tính từ mép ngăn, đáy là 12dp. Tiêu đề, dòng log, vạch kẻ và tiêu đề nhóm đều dùng 16dp.

### Hộp thoại (dialog)

- Thẻ bên trong dialog trong suốt một phần, không đặc, ở cả dialog nhỏ và dialog toàn màn hình.
- Vạch kẻ trong dialog dùng kiểu nhạt, khớp với thẻ trong suốt (`SettingsRowDivider`).
- Dialog nhỏ giãn hết chiều cao khả dụng trước, rồi mới cuộn.
- Giao diện kính: dải làm mờ phía trên phải có chiều cao khớp với màn hình chính, không để phần đen dài hơn phần mờ.
- Góc bo của ô nhập (`TextFieldCornerRadius`, `GlassWidgets.kt`) là 14dp.

## Quy trình đề xuất

1. Đọc đoạn code liên quan và tìm nguyên nhân gốc trước khi sửa.
2. Sửa đúng phần liên quan, giữ phong cách và chú thích tiếng Việt sẵn có trong code.
3. Kiểm tra các nơi dùng chung component để không làm hỏng màn hình khác, ưu tiên dùng chung tính năng nếu có và phải hỏi để xác nhận.
4. Đóng gói file đã sửa vào zip, mỗi lần gửi zip là tên khác nhau hoặc thêm số sau tên.
