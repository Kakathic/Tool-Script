# Truy cập thư mục home từ trình quản lý tệp

App có `HomeDocumentsProvider` (`provider/HomeDocumentsProvider.kt`, authority `com.tool.script.MTDataFilesProvider` (đặt theo chuẩn của MT Manager, xem [L-JINBIN/MTDataFilesProvider](https://github.com/L-JINBIN/MTDataFilesProvider))) lộ `$HOME` (`no_backup/home`) qua Storage Access Framework, giống Termux. MT Manager và mọi trình quản lý tệp hỗ trợ SAF đều thấy mục "Tool Script".

## Dùng trong MT Manager

Mở thanh bên, thêm bộ nhớ cục bộ (dấu +), chọn "Tool Script". Từ đó xem, đọc, sửa, tạo, xóa, đổi tên, chép, di chuyển như thư mục thường.

## Cách hoạt động

- **Authority phải là `<package>.MTDataFilesProvider`**: MT Manager nhận ra provider qua tên này. Đúng tên thì MT hỏi thêm cột `mt_extras`, `mt_path` và dùng các lệnh `mt:` (hiện liên kết mềm, chmod...); tên khác thì MT coi như provider SAF thường, chỉ hỏi 5 cột cơ bản. Đổi authority thì phải thêm lại bộ nhớ cục bộ trong MT. Đi kèm là Activity rỗng `provider/MTDataFilesWakeUpActivity.kt` để MT đánh thức app; manifest có `activity-alias` mang tên gốc của thư viện chính thức (`bin.mt.file.content.MTDataFilesWakeUpActivity`) trỏ về lớp này, nên mã nguồn không có thư mục `bin`. Nếu thử thấy MT vẫn chạy tốt thì có thể bỏ alias.

- `documentId` là đường dẫn thật của tệp. Chỉ nhận đường dẫn nằm trong `$HOME`; đường dẫn có `..` hoặc nằm ngoài bị từ chối.
- Provider khai báo `android:permission="android.permission.MANAGE_DOCUMENTS"` (chỉ hệ thống giữ), nên app khác chỉ vào được khi người dùng tự chọn thư mục trong trình chọn tệp.
- Hệ thống tự dựng tiến trình khi có người gọi, app không cần đang mở. Provider không đi qua splash và không chạy `init.sh`: nếu chưa mở app lần nào thì `$HOME` còn trống.
- Tệp trùng tên khi tạo, chép, di chuyển được đặt thành `ten (1).ext`, không ghi đè.
- Xóa thư mục không đi theo liên kết mềm: liên kết bị xóa, thư mục đích giữ nguyên.
- Liên kết mềm: SAF chỉ có "thư mục" và "tệp", nên không có cách chuẩn để báo liên kết. Provider gửi thêm hai cột riêng của MT Manager: `mt_extras` (`st_mode|uid|gid`, thêm `|đích` nếu là liên kết, lấy bằng `Os.lstat` / `Os.readlink`) và `mt_path` (đường dẫn thật). Trình quản lý tệp khác không hiểu hai cột này nên vẫn thấy liên kết như tệp thường.

## Lệnh mở rộng của MT Manager

Qua `ContentResolver.call`, MT gửi 3 lệnh, provider xử lý trong `call()` (đường dẫn vẫn giới hạn trong `$HOME`):

| Lệnh | Tham số | Việc |
|---|---|---|
| `mt:setPermissions` | `permissions` (int) | `Os.chmod` (chỉ lấy 12 bit quyền) |
| `mt:createSymlink` | `path` (đích) | `Os.symlink` tại documentId, từ chối nếu đã có tệp |
| `mt:setLastModified` | `time` (long) | `File.setLastModified` |

Kết quả trả về: `result` (boolean), `message` (lý do lỗi). Nhờ đó MT đặt được quyền chạy cho tệp. Đích của liên kết mềm không bị giới hạn trong `$HOME`.

Dung lượng còn trống hiện dưới tên "Tool Script" trong trình chọn tệp: provider chỉ gửi cột `available_bytes` (số byte), hệ thống tự ghép chữ theo ngôn ngữ máy. Không đặt `summary` nên không có chuỗi riêng.

Thông báo lỗi trả cho trình quản lý tệp: các lỗi hay gặp (liên kết mềm chỉ đọc, trùng tên, không phải thư mục, tạo / xóa / đổi tên / chép / di chuyển thất bại, chuyển / chép thư mục vào chính nó) lấy từ `strings.xml` (tiền tố `fm_`, có en và vi, theo ngôn ngữ app). Các lỗi hiếm gặp (thiếu tham số, ngoài `no_backup`, thao tác trên thư mục gốc...) để tiếng Anh ngay trong code.

## Giới hạn

- Provider chạy bằng uid của app. Tệp do script root tạo (chủ sở hữu root) hiện ra nhưng không đọc / ghi được; cho script `chown` lại cho app hoặc tạo tệp bằng quyền app.
- Liên kết mềm là chỉ đọc: không ghi, không đổi tên, không di chuyển, không chmod / đặt giờ sửa, không tạo tệp bên trong liên kết thư mục (đều sẽ tác động lên tệp đích, vd `bin/ls` → `libbusybox.so`). Chỉ xóa (xóa chính liên kết) và chép được. Cờ bị ẩn trong danh sách và bị chặn thật ở từng thao tác.
- Tệp nằm bên trong một thư mục đích của liên kết (đi vào qua liên kết thư mục) chưa bị coi là chỉ đọc.
- Chỉ lộ `$HOME`, chưa lộ `files/state` và thư mục `ToolScript/` ở bộ nhớ ngoài (cái sau đã đọc được trực tiếp nếu có quyền bộ nhớ).
