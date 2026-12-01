# Nhật ký phiên bản

Mỗi lần có cập nhật hoặc sửa lỗi đều ghi vào đây: thêm dòng `- ` vào mục trên cùng, hoặc mở mục mới `## <phiên bản> · <ngày>` ở đầu danh sách (mới nhất nằm trên).
Workflow ghép file này vào mô tả của release; app đọc 3 mục đầu để hiện trong phần Nhật ký khi có bản cập nhật.

## 0.1.0 · 2026-11-27

- Menu / dropdown kính đang mở giữ đúng vị trí neo khi xoay màn hình (theo dõi vị trí neo liên tục như Miuix), không còn tự đóng.
- Bỏ lựa chọn "Kiểu thanh tab" trong Cài đặt: khi bật giao diện kính, thanh tab luôn là kiểu Kính (gỡ kiểu Gốc và iOS).
- Sửa thanh tab kiểu iOS: viên thuốc ở tab đang chọn không còn bị lệch khi lề 16dp và có nội dung phía sau (giới hạn độ khúc xạ thấu kính ở 16dp).
