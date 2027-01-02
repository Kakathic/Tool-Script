#!/system/bin/sh

busybox="$BIN_DIR/busybox"
[ -x "$busybox" ] || { echo "Thiếu busybox" >&2; exit 1; }

# Có Termux thì dùng công cụ của Termux, không tạo applet. Kiến trúc chưa có bootstrap mới cài applet của busybox.
if [ ! -x "$BIN_DIR/bash" ] && [ ! -e "$BIN_DIR/ls" ]; then
  "$busybox" --install -s "$BIN_DIR"
fi
