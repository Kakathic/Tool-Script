# Python trong app

Môi trường Termux build riêng cho `com.tool.script` (`arm64-v8a`), kho gói: https://github.com/Kakathic/Tool-Script-Packages

1. Tab Python → **Cài môi trường**: tải bootstrap, giải nén vào `$FILES_DIR/usr`.
2. **Cài Python**.

Sau khi cài, mọi lệnh của app có `$PREFIX/bin` trong `PATH`.

- Cài thêm gói: `tpkg install <gói>` (gói phải có trong kho).
- Đổi tên gói app thì phải build lại toàn bộ kho.
- Cần `targetSdk = 28`.
