#!/bin/sh
# Chạy tại thư mục gốc dự án: sh xoa_tep.sh
cd "$(dirname "$0")" || exit 1
rm -rf app/src/main/kotlin/com/tool/script/ui/liquid
rm -f app/src/main/kotlin/com/tool/script/ui/main/FloatingIconTabBar.kt
rm -f app/src/main/kotlin/com/tool/script/ui/main/CloseOnLayoutChange.kt
rm -rf app/src/main/kotlin/com/tool/script/ui/debug
rm -rf app/src/main/kotlin/bin
echo "Đã xóa xong."
