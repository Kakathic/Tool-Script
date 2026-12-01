#!/system/bin/sh

libbusybox="$HOME/lib/$ABI/libbusybox.so"
if [ ! -e "$BIN_DIR/busybox" ]; then
  chmod 777 "$libbusybox"
  ln -sf "$libbusybox" "$BIN_DIR/busybox"
  "$BIN_DIR/busybox" --install -s "$BIN_DIR"
fi
