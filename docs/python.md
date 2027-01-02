# Termux và Python trong app

Môi trường Termux build riêng cho `com.tool.script`, kho gói: https://github.com/Kakathic/Tool-Script-Packages

## Bố cục

| Đường dẫn | Nội dung |
|---|---|
| `files/home` | `$HOME` |
| `files/usr` | `$PREFIX` (Termux) |
| `files/usr/bin` | `$BIN_DIR`: Termux, busybox, `glog`, `slog`, `killtree` |
| `files/wrappers` | `pkg`, `apt`, `apt-get`, `dpkg` bản hỗ trợ root, đứng trước `$BIN_DIR` trong PATH |
| `files/scripts` | `init.sh`, `env.sh` |
| `assets/lib/<abi>/` | `libbusybox.so`, và `bootstrap.7z` nếu kiến trúc đó có |

## Cách cài

CI tải bootstrap, đóng lại thành `assets/lib/arm64-v8a/bootstrap.7z`. App giải nén khi mở lần đầu. Đã có `usr/bin/bash` thì không ghi đè.
Build ở máy: tự tải `bootstrap-aarch64.zip` vào đường dẫn trên, thiếu thì app chỉ có busybox.

## Dùng

- Tab Python → **Cài Python**. Cài thêm gói: `pkg install <gói>` (chạy bằng root thì tự hạ về quyền app).
- Lệnh chỉ busybox có (ví dụ `wget`): `busybox wget`.
- **Đặt lại môi trường** rồi mở lại app để lấy bootstrap mới trong APK.
- Đổi tên gói app thì phải build lại kho gói. Cần `targetSdk = 28`.
