# Truy cập thư mục home từ trình quản lý tệp

App có `HomeDocumentsProvider` (`provider/HomeDocumentsProvider.kt`, authority `com.tool.script.documents`) lộ `$HOME` (`no_backup/home`) qua Storage Access Framework, giống Termux. MT Manager và mọi trình quản lý tệp hỗ trợ SAF đều thấy mục "Tool Script".

## Dùng trong MT Manager

Mở thanh bên, thêm bộ nhớ cục bộ (dấu +), chọn "Tool Script". Từ đó xem, đọc, sửa, tạo, xóa, đổi tên, chép, di chuyển như thư mục thường.

## Cách hoạt động

- `documentId` là đường dẫn thật của tệp. Chỉ nhận đường dẫn nằm trong `$HOME`; đường dẫn có `..` hoặc nằm ngoài bị từ chối.
- Provider khai báo `android:permission="android.permission.MANAGE_DOCUMENTS"` (chỉ hệ thống giữ), nên app khác chỉ vào được khi người dùng tự chọn thư mục trong trình chọn tệp.
- Hệ thống tự dựng tiến trình khi có người gọi, app không cần đang mở. Provider không đi qua splash và không chạy `init.sh`: nếu chưa mở app lần nào thì `$HOME` còn trống.
- Tệp trùng tên khi tạo, chép, di chuyển được đặt thành `ten (1).ext`, không ghi đè.
- Xóa thư mục không đi theo liên kết mềm: liên kết bị xóa, thư mục đích giữ nguyên.

## Giới hạn

- Provider chạy bằng uid của app. Tệp do script root tạo (chủ sở hữu root) hiện ra nhưng không đọc / ghi được; cho script `chown` lại cho app hoặc tạo tệp bằng quyền app.
- SAF không có chmod: tệp tạo từ MT Manager không có quyền chạy; script chạy bằng `sh tệp` thì không ảnh hưởng.
- Chỉ lộ `$HOME`, chưa lộ `files/state` và thư mục `ToolScript/` ở bộ nhớ ngoài (cái sau đã đọc được trực tiếp nếu có quyền bộ nhớ).
