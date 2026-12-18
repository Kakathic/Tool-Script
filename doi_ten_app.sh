#!/bin/sh
# Đổi tên gói của app từ com.tool.script thành com.tool.tree trong MỘT lần chạy.
# Chạy tại thư mục gốc dự án: sh doi_ten_app.sh
#
# Script làm 3 việc:
#   1. Thay chuỗi trong mọi tệp văn bản: com.tool.script (package, import, namespace, applicationId, action, đường dẫn dữ liệu...),
#      com/tool/script (đường dẫn trong tài liệu, script) và com_tool_script (tên hàm JNI trong mã C).
#   2. Đổi tên thư mục mã nguồn .../com/tool/script thành .../com/tool/tree.
#   3. Kiểm tra lại không còn sót tên cũ.
# Chạy lại lần nữa là an toàn: đã đổi rồi thì script báo và thoát, không làm gì thêm.

cd "$(dirname "$0")" || exit 1

OLD_DOT="com.tool.script"
NEW_DOT="com.tool.tree"
OLD_SLASH="com/tool/script"
NEW_SLASH="com/tool/tree"
OLD_JNI="com_tool_script"
NEW_JNI="com_tool_tree"

SELF="$(basename "$0")"
TMP="$(mktemp 2>/dev/null || echo "./.doi_ten_app.tmp")"
trap 'rm -f "$TMP"' EXIT

# Danh sách thư mục không đụng vào (mã sinh ra, bộ nhớ đệm, kho git).
list_files() {
    find . \( -name .git -o -name build -o -name .gradle -o -name .idea -o -name .cxx \) -prune -o -type f -print
}

list_old_dirs() {
    find . \( -name .git -o -name build -o -name .gradle -o -name .idea -o -name .cxx \) -prune -o \
        -type d -path "*/$OLD_SLASH" -print
}

# Chưa có gì để đổi?
if [ -z "$(list_old_dirs)" ] && ! grep -rIl -e "$OLD_DOT" -e "$OLD_SLASH" -e "$OLD_JNI" . \
        --exclude-dir=.git --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.idea --exclude-dir=.cxx \
        --exclude="$SELF" >/dev/null 2>&1; then
    echo "Không thấy $OLD_DOT trong dự án: có vẻ đã đổi sang $NEW_DOT rồi."
    exit 0
fi

# 1. Thay chuỗi trong tệp văn bản (bỏ qua tệp nhị phân và chính script này).
count=0
list_files | while IFS= read -r f; do
    [ "$(basename "$f")" = "$SELF" ] && continue
    grep -Iq -e "$OLD_DOT" -e "$OLD_SLASH" -e "$OLD_JNI" "$f" 2>/dev/null || continue
    sed -e "s/com\.tool\.script/$NEW_DOT/g" \
        -e "s#$OLD_SLASH#$NEW_SLASH#g" \
        -e "s/$OLD_JNI/$NEW_JNI/g" "$f" > "$TMP" || { echo "Lỗi khi sửa $f"; exit 1; }
    cat "$TMP" > "$f"   # ghi đè qua cat để giữ nguyên quyền của tệp
    echo "  sửa: $f"
done
count=$(list_files | while IFS= read -r f; do
    [ "$(basename "$f")" = "$SELF" ] && continue
    grep -Iq -e "$NEW_DOT" -e "$NEW_SLASH" -e "$NEW_JNI" "$f" 2>/dev/null && echo x
done | wc -l)

# 2. Đổi tên thư mục com/tool/script -> com/tool/tree (mọi nguồn: kotlin, java, test...).
list_old_dirs | while IFS= read -r d; do
    parent="$(dirname "$d")"
    if [ -e "$parent/tree" ]; then
        echo "Lỗi: $parent/tree đã tồn tại, không thể đổi tên $d"
        exit 1
    fi
    mv "$d" "$parent/tree" && echo "  đổi thư mục: $d -> $parent/tree"
done

# 3. Kiểm tra sót.
left=$(grep -rIl -e "$OLD_DOT" -e "$OLD_SLASH" -e "$OLD_JNI" . \
    --exclude-dir=.git --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.idea --exclude-dir=.cxx \
    --exclude="$SELF" 2>/dev/null)
if [ -n "$left" ] || [ -n "$(list_old_dirs)" ]; then
    echo "Cảnh báo: vẫn còn tên cũ ở:"
    echo "$left"
    list_old_dirs
    exit 1
fi

echo "Xong: $OLD_DOT -> $NEW_DOT ($count tệp chứa tên mới)."
echo "Làm tiếp: chạy ./gradlew clean rồi build lại."
echo "Lưu ý: applicationId khác nên Android coi đây là app MỚI, cài song song với app cũ (dữ liệu app cũ không tự chuyển sang)."
