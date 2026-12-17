# Kế hoạch tính năng Chat (chạy AI agent bằng script)

Làm từng mục một. Xong mục nào thì đánh dấu `[x]`, rồi hỏi xác nhận trước khi sang mục kế tiếp.
Agent đi kèm: `agent_2` (Python, `Ai.py`: Maker / Checker / Keeper). Trang chat không phụ thuộc agent: chỉ chạy một `script`.

## Đã chốt

- Thẻ TOML `type = "chat"` chỉ cần `id`, `title`, `greeting`, `script` (và tùy chọn `fold-stderr`). Không có `cmd`, `cwd`.
- Script nhận biến môi trường: `TASK` (câu hỏi), `CHAT_ID` (10 chữ số ngẫu nhiên), đường dẫn hộp thư của phiên, và giá trị các item của menu.
- Thanh nhập: `[nút menu] [ô nhập] [nút gửi]`.
  - Rảnh: nút trái = Menu (dialog bật/tắt tính năng), nút phải = Gửi (chạy script cho lượt hỏi mới).
  - Đang chạy: nút trái = Hủy script, nút phải = gửi vào hộp thư riêng của phiên.
  - Khi stdout có câu trả lời mà script chưa thoát: khóa tạm cả hai nút (agent còn chạy bước Keeper, tin gửi lúc này sẽ mất).
  - Script thoát: khôi phục hai nút.
  - Đề phòng kẹt: có câu trả lời mà script chạy quá 60 giây thì bật lại nút Hủy.
  - Tin còn sót trong hộp thư khi script thoát thì tự gửi thành lượt hỏi mới.
- Chat có bộ nhớ, hỏi đáp liên tục; phiên chỉ kết thúc khi người dùng đóng.
- Phiên: menu ba chấm trên thanh trên gồm Tạo phiên, Đổi tên phiên, Đóng phiên hiện tại, vạch, danh sách phiên (tick phiên đang mở, icon trạng thái).
- Tên phiên: "Phiên mới", sau tin đầu tự lấy từ câu hỏi (cắt khoảng 24 ký tự), trùng thì thêm "(2)". Phiên hoạt động gần nhất lên đầu.
- Đóng phiên xóa lịch sử trong app và thư mục `<CACHE_DIR>/<CHAT_ID>/`; phiên đang chạy thì hỏi xác nhận, dừng script rồi xóa; đóng phiên cuối thì tự tạo phiên trống.
- Các phiên chạy song song, độc lập; rời trang vẫn chạy nền và báo khi xong.
- Menu kính và thường đều phải có; hỗ trợ dọc và ngang; icon theo bộ Material Icons Rounded.

## Giai đoạn 1

- [x] **1. Khảo sát và nền tảng.** Đọc cách thẻ `terminal` đi từ `Config.kt` (enum loại thẻ) tới `Render.kt` và `TerminalActivity`, cách `ShellExecutor` chạy lệnh. Xác định: executor hiện gộp stdout và stderr vào một pipe, nên cần cách tách (vd. script chạy qua lớp bọc ghi stderr ra tệp riêng rồi app đọc tiếp theo dõi). Chốt cách làm trước khi code.
- [x] **2. Khai báo `type = "chat"` trong TOML.** Thêm loại thẻ vào `Config.kt` và parser (`id`, `title`, `greeting`, `script`, `fold-stderr`, các item của menu); kiểm tra lỗi cấu hình và báo cảnh báo như các thẻ khác. Cập nhật `docs/schema.md`.
- [x] **3. Mô hình dữ liệu và lưu trữ phiên.** `ChatSession` (`chatId` 10 chữ số ngẫu nhiên, tên, danh sách tin, trạng thái, thời điểm hoạt động), lưu bền theo `id` của thẻ (còn sau khi khởi động lại). Tên phiên tự động và xử lý trùng tên.
- [x] **4. Khung trang chat.** Activity hoặc màn riêng mở từ thẻ `chat`; thanh trên, danh sách tin, bong bóng lời chào ban đầu; chế độ thường và kính, dọc và ngang.
- [x] **5. Thanh nhập ba nút (giao diện).** Nút menu, ô nhập, nút gửi; chưa nối logic. Hai chế độ thường và kính, đủ trạng thái hiển thị (rảnh, đang chạy, khóa).
- [x] **6. Chạy script và tách luồng.** Chạy `script` qua trình thực thi hiện có với `TASK`, `CHAT_ID`, đường dẫn hộp thư; stdout thành bong bóng trả lời, stderr vào khối tiến trình. Xử lý `\r` và màu ANSI (dùng lại logic của log shell).
- [x] **7. Máy trạng thái hai nút.** Rảnh → đang chạy → có câu trả lời (khóa tạm) → script thoát (khôi phục); nút Hủy dừng cả cây tiến trình; bật lại Hủy sau 60 giây nếu script kẹt sau khi có câu trả lời.
- [x] **8. Khối tiến trình thu gọn.** `fold-stderr`: thu gọn khi có câu trả lời, mở sẵn khi lỗi; dòng trạng thái khi đang làm (chưa có đồng hồ thời gian đã chạy).
- [x] **9. Hộp thư.** Khi đang chạy, nút gửi ghi tin vào hộp thư riêng của phiên (ghi `.tmp` rồi đổi tên); khi script thoát mà còn tệp sót thì tự gửi thành lượt hỏi mới.
- [x] **10. Menu của nút trái (dialog).** Dùng lại cách khai báo item của dialog: bật/tắt tính năng; giá trị truyền cho script qua biến môi trường; nhớ giá trị theo thẻ.
- [x] **11. Quản lý phiên ở menu ba chấm.** Tạo phiên, đổi tên, đóng phiên (xóa lịch sử và thư mục `<CACHE_DIR>/<CHAT_ID>/`, hỏi xác nhận nếu đang chạy), danh sách phiên có tick và icon trạng thái, sắp theo hoạt động gần nhất, kiểm tra popup kính cuộn được khi nhiều phiên.
- [x] **12. Chạy song song và chạy nền.** Nhiều phiên chạy cùng lúc không đụng nhau; dịch vụ nền giữ tiến trình khi rời trang; thông báo khi xong (xin quyền thông báo khi cần, không xin lúc khởi động).
- [x] **13. Demo và tài liệu.** Thêm thẻ `chat` mẫu cùng script mẫu trong `assets/configs`; cập nhật `docs/toml-app.md`, `docs/schema.md`; ghi `CHANGELOG.md` (đây là tính năng mới).
- [x] **14. Rà soát cuối.** Kiểm tra lại import, luồng trạng thái, hai chế độ giao diện, dọc/ngang; liệt kê các điểm còn phân vân.

## Giai đoạn 2 (sau)

- [ ] Markdown đầy đủ trong câu trả lời, khối code có nút sao chép.
- [ ] Sao chép, chia sẻ, xóa từng tin; làm lại câu trả lời cuối.
- [ ] Tìm kiếm trong lịch sử phiên.

## Giai đoạn 3 (sau)

- [ ] Gửi ảnh cho agent (công cụ `view_image`).
- [ ] Màn cài đặt API key và model (nạp từ tệp ngoài, không ghi trong TOML).
- [ ] Xuất cuộc trò chuyện.
