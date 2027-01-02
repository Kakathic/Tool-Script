#!/system/bin/sh

export PACKAGE="@PACKAGE@"
export APP_DIR="@APP_DIR@"
export FILES_DIR="@FILES_DIR@"
export CACHE_DIR="@CACHE_DIR@"
export SCRIPTS_DIR="@SCRIPTS_DIR@"
export STATE_DIR="@STATE_DIR@"
export HOME="@HOME_DIR@"
export BIN_DIR="@BIN_DIR@"
export LIB_DIR="@LIB_DIR@"
export ABI="@ABI@"
export ARCH="@ARCH@"
export EXT_ROOT="@EXT_ROOT@"
export EXT_DIR="@EXT_DIR@"
export LANGUAGE="@LANGUAGE@"
export LANGAPP="@LANGAPP@"
export COUNTRY="@COUNTRY@"

# Đường dẫn PATH ($BIN_DIR = $FILES_DIR/usr/bin: công cụ của app và Termux)
# wrappers đứng trước: pkg / apt / dpkg dùng được cả khi root
export PATH="$FILES_DIR/wrappers:$BIN_DIR:$PATH"

# Môi trường Termux (app tự cài từ APK khi mở lần đầu)
if [ -x "$BIN_DIR/bash" ]; then
  export PREFIX="$FILES_DIR/usr"
  export TMPDIR="$PREFIX/tmp"
fi

# Trang chủ
cd "$HOME"
