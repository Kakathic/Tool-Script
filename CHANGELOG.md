# Nhật ký phiên bản

Mỗi lần có cập nhật hoặc sửa lỗi đều ghi vào đây: thêm dòng `- ` vào mục trên cùng, hoặc mở mục mới `## <phiên bản> · <ngày>` ở đầu danh sách (mới nhất nằm trên).
Workflow ghép file này vào mô tả của release; app đọc 3 mục đầu để hiện trong phần Nhật ký khi có bản cập nhật.
Chỉ lưu 10 log mới nhất


## 0.1.0 · 2026-11-27

- Quản lý file, hộp thoại Thông tin: thêm dòng SELinux; nút Sửa cạnh quyền (lưới rwx + octal), chủ sở hữu (uid / gid) và SELinux (chạy chmod / chown / chcon, thư mục có tùy chọn áp dụng cho cả bên trong); nút Checksum (MD5, SHA-1, SHA-256) thay nút Sao chép đường dẫn, nhấn giữ đường dẫn hoặc mã băm để sao chép.
- Quản lý file: dán gặp mục trùng tên thì hỏi từng mục (radio Ghi đè / Đổi tên thêm 1 / Bỏ qua, ô đổi tên tệp bị đè thành `.bak`, ô "Áp dụng cho tất cả", nút Hủy | Xác nhận); thư mục trùng tên thì gộp, tệp trùng bị thay. Thay cho cách cũ tự đặt "tên (1)" (vẫn giữ khi chép vào chính thư mục chứa mục đó).
- Quản lý file: chạm một tệp hiện hộp thoại giữa màn hình gồm Mở nhanh, Chỉnh sửa (mở bằng ứng dụng thứ ba), Thông tin, Chia sẻ, Đổi tên và Chọn nhiều (đánh dấu tệp đã chọn như nhấn giữ). Thẻ hành động khi đang chọn gọn lại còn Sao chép / Di chuyển / Xóa / Khác (Khác chứa Đổi tên và Thông tin). FileProvider thêm `root-path` để mở và chia sẻ tệp ở bộ nhớ ngoài. Thêm icon `bar_share.svg`.
- Quản lý file: menu ba chấm đổi từ hộp thoại sang menu thả xuống (popup; kính thì menu kính phóng ra từ nút) gồm sắp xếp theo tên / ngày / kích thước (mục đang dùng có dấu tick và mũi tên chiều) và Hiện tệp ẩn. "Tạo thư mục" / "Tạo tệp" chuyển sang nút nổi (+) góc dưới phải, bấm hiện menu hai mục; nút ẩn khi đang chọn mục hoặc chờ dán. Thêm icon `fab_add.svg`.
- Sửa thẻ (Card) đôi khi biến mất, chỉ còn tiêu đề group, khi mở lại app từ đa nhiệm: HWUI hủy tài nguyên GPU (mask bo góc của Card) sau frame resume đầu tiên. Nay sau 2 frame kể từ lúc quay lại từ nền, các item trong trang được dựng lại (`resumeEpoch`, `LocalResumeEpoch`, `PageList`). Gỡ bản dự phòng cũ tăng `backdropEpoch` ở `onStart` (chỉ dựng lại lớp blur, không tác dụng với thẻ); phần dựng lại backdrop khi xoay màn hình vẫn giữ.
- Quản lý file: mục mới ở đầu menu 3 gạch (màn hình riêng). Duyệt thư mục, sắp xếp, hiện tệp ẩn, chọn nhiều mục (nhấn giữ), đổi tên, xóa, sao chép, di chuyển, tạo thư mục / tệp, xem thông tin (đường dẫn, loại, dung lượng kể cả thư mục, ngày sửa, quyền rwx, chủ sở hữu, sao chép đường dẫn; chọn nhiều mục thì tổng hợp). Chưa xem / mở tệp, chưa vào thư mục cần root.
- Nhật ký chạy script: lưu 10 log mới nhất và giữ lại sau khi khởi động lại ứng dụng (log khôi phục chỉ còn chữ thuần, mất màu ANSI); log đang chạy lúc app bị tắt thì không được lưu. Menu hiện đủ 10 log.
- Log shell bắt mã thoát của mọi lệnh trong script (không chỉ lệnh cuối): lệnh nào thoát khác 0 thì log chốt là lỗi và nút cuối hiện "Thoát: 1, 2, 3" (các mã khác 0, theo thứ tự, bỏ trùng). Dựa vào bẫy `ERR` của shell (mksh / bash, theo luật `set -e`); shell không hỗ trợ thì chỉ còn mã cuối.
- Type mới `url`: thẻ mở một liên kết web ngay trong app (Custom Tabs, thư viện `androidx.browser`) khi bấm. Khóa `url` bắt buộc, chỉ nhận `http://` hoặc `https://`; không dùng được trong dialog. Xem docs/schema.md và demo ở tab Các type.
- App phụ có thêm hai biến môi trường: `$SUBAPP_ID` (mã app phụ) và `$SUBAPP_DIR` (`no_backup/subapps/<id>`, cạnh `$HOME`, không bị Auto Backup sao lưu, tạo sẵn). App chính không đặt hai biến này; hai tên trở thành id dành riêng.
- Tạo lối tắt app phụ trên Xiaomi (MIUI / HyperOS): kiểm tra quyền "Lối tắt"; thiếu quyền thì hiện hộp thoại dẫn tới màn hình quyền của app để bật (Vẫn tạo / Mở cài đặt). Máy khác Xiaomi không đổi.
- Type mới `subapp`: thẻ mở một app phụ cùng giao diện nhưng đọc `main.toml` riêng (tab, ngôn ngữ, `[app] env`, `$STATE_DIR` và giá trị lưu đều riêng; `init.sh` và `env.sh` dùng chung với app chính). Bấm thẻ hiện menu thả xuống "Mở ứng dụng" / "Tạo lối tắt" (lối tắt cần Android 8+). Mở từ thẻ: Back 2 lần ở trang chính của app phụ quay về trang thẻ; mở từ lối tắt: Back 2 lần thoát hẳn app phụ. App phụ không được chứa app phụ khác (item `subapp` trong app phụ bị bỏ và báo cảnh báo). Xem docs/schema.md mục 7.1 và demo ở tab Các type.
- Khóa `init-sh` trong `[app]` (app chính hoặc app phụ): lệnh khởi động riêng chạy mỗi lần mở app, sau `init.sh` chung; lỗi thì vào app kèm banner cảnh báo.
- App chính: ở trang chính nhấn Back lần đầu hiện toast "Nhấn Back lần nữa để thoát ứng dụng", lần hai trong 2 giây mới thoát.
- Trình quản lý tệp (MT Manager, Files...) xem, đọc, sửa, tạo, xóa, đổi tên, chép, di chuyển được trong thư mục home của app qua mục "Tool Script" (DocumentsProvider); app không cần đang mở. MT Manager hiện đúng liên kết mềm (như `bin/ls` trỏ tới busybox) thay vì như tệp thường. MT Manager chmod, tạo liên kết mềm, đặt giờ sửa được; dòng dưới tên "Tool Script" hiện dung lượng còn trống của máy. Liên kết mềm trong thư mục home là chỉ đọc (chỉ xóa, chép được), tránh ghi nhầm vào tệp đích như `libbusybox.so`.
- Sửa link dialog: nhiều link cùng trỏ một file dialog nhưng khác `script` / `shell` (ví dụ một link `live`, một link `banner`) không còn bị link đầu tiên đè; nút Xác nhận chạy đúng lệnh và kiểu hiển thị của link đã bấm.
- Dialog full màn hình: thanh trên (tiêu đề + nút X) chỉ ẩn khi xoay ngang và đang hiện bàn phím; xoay dọc thì không ẩn nữa.
- Dialog nhỏ giữa màn hình: khi xoay ngang và hiện bàn phím thì ẩn tiêu đề (cùng lúc với hai nút Hủy / Xác nhận); xoay dọc giữ nguyên tiêu đề.
- Trình chọn (select / applist toàn màn hình): khi bật bàn phím để tìm, hàng tiêu đề + mô tả chỉ còn ẩn ở màn hình ngang; màn hình dọc vẫn hiện tiêu đề và mô tả. Hai nút Hủy / Xác nhận và dải mờ đáy vẫn ẩn khi có bàn phím như cũ.
- Cài đặt: mỗi lần mở đều kiểm tra phiên bản mới. Vào app mà có bản mới thì tự mở Cài đặt, mỗi bản mới chỉ tự mở một lần.
- Menu màn hình chính (icon 3 gạch): đổi thành ngăn kéo trượt từ trái sang phải, rộng 80% màn hình, cao hết màn hình (SideDrawer), vuốt ngược sang trái để đóng; nhật ký chạy lệnh chuyển từ Cài đặt sang ngăn này.
- Nhóm nhật ký trong menu đổi tên thành "Nhật ký chạy script" và thu gọn / mở rộng được (bấm tiêu đề; thu gọn thì không hiện gì). Danh sách log không còn khung bao quanh. Bỏ nút "Xóa log đã xong": nhấn giữ một log để hiện menu thả xuống (Mở, Sao chép log, Xóa với log đã xong); chọn Xóa thì hỏi xác nhận trước khi xóa log đó.
- Mở lại log từ Nhật ký: ưu tiên dạng dialog nhỏ (không còn toàn màn hình); dialog nhỏ không blur nền, chỉ chế độ toàn màn hình mới blur.
- Cài đặt: khi có bản cập nhật, nhật ký thay đổi hiện phía trên các mục Tùy chọn / Liên kết, các mục này không còn bị ẩn.
- Cài đặt: dòng dưới tên app chỉ còn phiên bản; tên tác giả chuyển xuống dòng liên kết ("GitHub • Kakathic").
- Sửa dropdown / menu / popup nổi bị lệch vị trí neo sau khi xoay màn hình (kích thước cửa sổ còn của hướng cũ); menu đang mở giữ đúng neo khi xoay, không còn tự đóng.
- Bỏ lựa chọn "Kiểu thanh tab" trong Cài đặt: khi bật giao diện kính, thanh tab luôn là kiểu Kính (gỡ kiểu Gốc và iOS).
- Sửa thanh tab kiểu iOS: viên thuốc ở tab đang chọn không còn bị lệch khi lề 16dp và có nội dung phía sau (giới hạn độ khúc xạ thấu kính ở 16dp).
