# Bảng chuỗi @khóa của app phụ mẫu: mỗi dòng khóa=giá trị, chọn theo $LANGAPP (vi, en). Đổi ngôn ngữ thì có hiệu lực từ lần mở app phụ sau.
# Tránh ký tự ' " $ ` \ trong giá trị nếu chuỗi được dùng trong lệnh shell.
case "$LANGAPP" in
  en*)
    echo "sd_home_title=Demo sub app"
    echo "sd_home_body=Own main.toml, own tabs, own env, own saved values. The tab bar at the bottom shows because this app has 4 tabs."
    echo "sd_lang_title=Own language table"
    echo "sd_lang_body=These texts come from lang/lang.sh of this sub app, chosen by the app language. The main app keeps its own table."
    echo "sd_lang_button=Show current language"
    ;;
  *)
    echo "sd_home_title=App phụ mẫu"
    echo "sd_home_body=Có main.toml riêng, tab riêng, env riêng, giá trị lưu riêng. Thanh tab ở dưới hiện vì app này có 4 tab."
    echo "sd_lang_title=Bảng ngôn ngữ riêng"
    echo "sd_lang_body=Các chữ này lấy từ lang/lang.sh của app phụ, chọn theo ngôn ngữ app. App chính có bảng riêng, không lẫn vào nhau."
    echo "sd_lang_button=Xem ngôn ngữ hiện tại"
    ;;
esac
