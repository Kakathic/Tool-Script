# Tool Script – Schema TOML (bản nháp v0.6)

## 1. Backend thực thi (Executor)

Thứ tự ưu tiên khi app chọn backend:

| Ưu tiên | Backend | Giá trị `ROOT_MODE` |
|---|---|---|
| 1 | su (root) | `root` |
| 2 | ROM (lệnh tích hợp hệ thống) | `system` |
| 3 | adb (Wireless Debugging) | `adb` |
| 4 | Không root | `any` |

Backend hiện tại có sẵn dưới dạng biến `ROOT_MODE`, dùng trong `visible`, `readonly` và
`lock` (xem mục 8, 9).

**Tiến trình nền:** lệnh `cmd &` không chuyển hướng đầu ra thì tiến trình nền vẫn giữ đường ống đọc kết quả. App chỉ chờ đọc nốt khoảng 1 giây sau khi lệnh chính thoát rồi coi là xong; đầu ra đến muộn vẫn hiện trong log nhưng không nằm trong kết quả cuối. Nên viết `cmd > /dev/null 2>&1 &` (hoặc ghi vào tệp) để tiến trình nền không in vào log. Nút Hủy giết cả cây tiến trình, kể cả tiến trình nền.

## 2. Cấu trúc file

```
assets/configs/
├─ main.toml          # danh sách tab
└─ pages/
   └─ <ten>.toml      # nội dung từng trang
```

## 3. main.toml

```toml
[app]
name    = "Tool Script"   # hiện làm tiêu đề thanh trên cùng
env     = "export PATH=$PATH:/data/adb/bin"   # tùy chọn, xem bên dưới

[[tab]]
id    = "switches"
title = "Công tắc"              # bắt buộc, tên tab
icon  = "icons/home.svg"        # bắt buộc, đường dẫn icon tab
file  = "pages/switches.toml"
```

- **Đường dẫn trang** (`file` của tab, `page` của link, `lang`, `lang-sh`): không bắt đầu bằng `/` thì tính từ `assets/configs`; bắt đầu bằng `/` thì đọc thẳng file ngoài APK, ví dụ `file = "/sdcard/ToolScript/pages/extra.toml"`.
  - App chỉ đọc được nơi nó có quyền: thư mục riêng của app, hoặc nơi đã cấp quyền bộ nhớ. File không tồn tại hoặc không đọc được thì trang hiện lỗi "không đọc được file" (riêng `main.toml` luôn đọc từ assets).
  - `main.toml` vẫn nằm trong assets, nên chỉ trang con và tab mới trỏ ra ngoài được. Chưa có reload nóng.

- `[app] env` (tùy chọn): đoạn shell chạy **đầu tiên** trước mọi lệnh của app: `script`, `get`, lệnh của link dialog và lệnh khởi động lại máy. Dùng để đặt `PATH`, nạp hàm dùng chung, v.v.
  - Được ghép vào đầu mỗi lệnh (cách bằng xuống dòng), trước cả các biến `export` của item, nên không dùng được `$id` của item trong `env`.
  - Biến dựng sẵn (`SDK`, `ABI`, `ARCH`, `ROOT_MODE`, `DARK_MODE`) cũng chưa có khi `env` chạy.
  - Script khởi động `assets/scripts/init.sh` chạy trước khi nạp TOML nên không áp dụng `env` (nhưng có áp dụng `env.sh`, xem bên dưới).
  - Thứ tự: `env.sh` → `[app] env` → các biến `export` của item → lệnh.
- `[app] init-sh` (tùy chọn): lệnh khởi động riêng của app, chạy **một lần mỗi lần mở app**, sau khi nạp TOML (sau `init.sh` chung, `env.sh` và `[app] env`, nên dùng được các biến đó). Hợp để app phụ chuẩn bị thêm thư mục, tệp cấu hình... Dòng `@progress N` làm thanh tiến trình, tối đa 60 giây như `init.sh`; lỗi, hết giờ hoặc thoát khác 0 thì app vẫn vào, kèm banner cảnh báo. Bản `init.sh` chung của app chính và app phụ chỉ chạy một lần cho cả tiến trình; `init-sh` thì chạy riêng cho từng app. Dùng chuỗi ba nháy `'''...'''` để viết nhiều dòng.
  - `env` lỗi cú pháp sẽ làm mọi lệnh lỗi theo; viết nhiều dòng bằng chuỗi ba nháy `"""..."""`.
- Mỗi `[[tab]]` là một tab ở thanh dưới. `title` và `icon` bắt buộc.
- Thiếu `title` hoặc `icon`: bỏ tab đó và ghi cảnh báo vào log.
- `icon` là đường dẫn tới file icon:
  - Trong assets: `icons/home.svg` (tính từ thư mục configs).
  - Đường dẫn ngoài: `/sdcard/ToolScript/icons/home.png`.
- Thanh tab hiện tối đa 5 tab ở chế độ dọc (màn hình rộng, chế độ ngang: tự tính theo chiều ngang), tối thiểu 2 (xem mục 5).

### Ngôn ngữ (`@khóa`)

Chuỗi hiển thị trong TOML có thể viết `@khóa`; app thay bằng văn bản lấy từ bảng chuỗi được nạp từ `[app]`:

```toml
[app]
lang           = "lang/vi.txt"       # tệp khóa=văn bản
lang-sh        = "lang/lang.sh"      # tệp shell: những gì nó in ra là khóa=văn bản
load-string    = "wifi_title=Wi-Fi"  # khóa=văn bản nhập thẳng, để bổ sung vài khóa nhỏ
load-string-sh = "echo wifi_desc=Bật hoặc tắt"   # lệnh shell nhập thẳng (ví dụ echo)
```

- Cả bốn khóa đều tùy chọn và dùng cùng lúc được. Khóa nào xuất hiện sau thì **đè** khóa trước theo thứ tự `lang` < `lang-sh` < `load-string` < `load-string-sh`. `load-string` chủ yếu để thêm vài khóa lẻ mà không phải sửa tệp ngôn ngữ.
- **Định dạng** (giống bash, dùng cho cả tệp, đầu ra shell và chuỗi nhập thẳng): mỗi dòng `khóa=giá trị`.
  - Bỏ dòng trống và dòng bắt đầu bằng `#`; chấp nhận tiền tố `export ` và khoảng trắng quanh `=` (nên tệp TOML phẳng `khóa = "văn bản"` cũng đọc được).
  - Giá trị không nháy chạy đến hết dòng (hoặc đến ` #` bắt đầu ghi chú). Nháy đơn: nguyên văn. Nháy kép: hiểu `\n` (xuống dòng), `\t`, `\"`, `\\`, `\$`.
  - Khóa gồm chữ, số, gạch dưới, không bắt đầu bằng số. Khóa trùng thì dòng sau thắng. Dòng sai dạng chỉ bị bỏ qua kèm cảnh báo.
- `lang` và `lang-sh` là đường dẫn tính từ thư mục configs (assets), hoặc đường dẫn tuyệt đối bắt đầu bằng `/` để đọc file ngoài (xem mục 3). Đường dẫn theo ngôn ngữ chưa hỗ trợ.
- `lang-sh` và `load-string-sh` chạy bằng chính shell của app, sau `env.sh` và `[app] env`, tối đa **5 giây**; lỗi, hết giờ hoặc thoát khác 0 thì cảnh báo và bỏ nguồn đó. Chỉ stdout được đọc (stderr bị bỏ). Script chọn chuỗi theo ngôn ngữ bằng biến `$LANGAPP` (ngôn ngữ app đang dùng), `$LANGUAGE` (ngôn ngữ thiết bị) và `$COUNTRY` từ `env.sh`, ví dụ `lang-sh = "lang/lang.sh"` với `case "$LANGAPP" in vi) echo wifi_title=Wi-Fi ;; esac`.
- **Cách thay:** ở bất cứ chuỗi nào, nếu có `@khóa` mà **khóa đó có trong bảng** thì thay; không có thì giữ nguyên (nên `user@host`, `@progress` không bị đụng).
  - `@` không được đứng ngay sau chữ, số, gạch dưới hay `@` khác; `@khóa` nhận trọn một định danh ("Xin chào @ten." giữ dấu chấm). Cần viết liền chữ phía sau thì dùng `@{khóa}`.
  - Không thay lồng nhau: văn bản vừa thay vào không bị quét lại.
  - **Không thay** ở các khóa kỹ thuật: `id`, `type`, `icon`, `icon_size`, `icon_tint`, `divider`, `shell`, `columns`, `input_type`, `style`, `tab`, `page`, `file`, `visible`, `readonly`, `lock`, `timeout`, `min`, `max`, `step`, `default`, `separator`, `secrets`. Trong `options` chỉ phần **nhãn** được thay, giá trị (sau `|`) giữ nguyên.
  - Các khóa còn lại thay được, kể cả lệnh `script`, `get` và `[app] env`; bản dịch nằm trong lệnh shell nên tránh ký tự `'`, `"`, `$`, `` ` ``, `\` nếu lệnh đặt nó trong dấu nháy.
- **Đổi ngôn ngữ:** bảng chuỗi chỉ nạp lúc mở app (cùng lúc nạp TOML). Đổi `app_language` thì app đổi ngay, còn chuỗi `@khóa` chọn theo `$LANGAPP` (`lang-sh`, `load-string-sh`) chỉ đổi theo từ lần mở app sau.
- **Demo:** `main.toml` khai báo `lang-sh = "lang/lang.sh"`; script chọn chuỗi `vi` / `en` theo `$LANGAPP`. Xem nhóm "Trang đa ngôn ngữ" ở tab Tính năng mới (`pages/news.toml`): `@demo_lang_title`, `@demo_lang_body`, `@demo_lang_button`, `@demo_lang_echo`.
- Output của lệnh, nội dung log và biến không đi qua bước thay này.
- **Khóa lạ:** mọi khóa TOML không có trong code (thường là gõ sai, kể cả trong `[app]`, `[[tab]]`, `[[item]]`, `[[group]]`) đều hiện cảnh báo cấu hình. Khóa `lang` cũ (mã ngôn ngữ như `"vi"`) không còn nghĩa đó: giờ nó là đường dẫn tệp.

### env.sh (biến dùng chung cho mọi lệnh)

`assets/scripts/env.sh` (tùy chọn) chứa các biến dùng chung. Mỗi lần mở app, các key dạng `@KEY@` được thay bằng đường dẫn thật rồi ghi ra `no_backup/scripts/env.sh` (cùng thư mục với `init.sh`, nằm cạnh `$HOME`); **mọi lệnh shell chạy qua app đều nạp file này trước** (`script`, `on`, `off`, `get`, lệnh dialog, khởi động lại máy, và cả `init.sh`).

| Key | Giá trị |
|---|---|
| `@PACKAGE@` | tên gói của app |
| `@APP_DIR@` | thư mục dữ liệu của app |
| `@FILES_DIR@` | thư mục `files` của app |
| `@CACHE_DIR@` | thư mục cache của app |
| `@HOME_DIR@` | `$HOME` của app: `no_backup/home`, nơi app chép assets `bin`, `lib` ra; env.sh dùng nó làm `$HOME` (shell `cd` vào đây) |
| `@SCRIPTS_DIR@` | `no_backup/scripts` (cạnh `$HOME`): chứa `init.sh` (chép từ assets) và `env.sh` đã thay key |
| `@STATE_DIR@` | thư mục lưu trạng thái các tính năng (`files/state`, app tạo sẵn) |
| `@NOBACKUP_DIR@` | thư mục `no_backup` của app (không bị Auto Backup sao lưu), chứa `home` và `scripts` |
| `@BIN_DIR@` | thư mục lệnh dựng sẵn (`$HOME/bin`, nằm trong `PATH`, xem "Lệnh dựng sẵn" bên dưới) |
| `@LIB_DIR@` | thư mục thư viện native của app |
| `@ABI@` | ABI chính thức mà app đang chạy, một giá trị (vd `arm64-v8a`); `init.sh` dùng để chọn bản busybox |
| `@ARCH@` | kiến trúc CPU, lấy từ `Os.uname().machine` của Android (như `uname -m`): `aarch64`, `armv7l`, `x86_64`, `i686`... |
| `@EXT_ROOT@` | gốc bộ nhớ trong (thường `/storage/emulated/0`) |
| `@EXT_DIR@` | thư mục làm việc ngoài của app (`@EXT_ROOT@/ToolScript`) |
| `@LANGUAGE@` | ngôn ngữ của thiết bị (mã hai chữ thường, vd `vi`, `en`), không bị ngôn ngữ riêng của app ảnh hưởng |
| `@LANGAPP@` | ngôn ngữ app đang dùng (`vi` hoặc `en`): lựa chọn trong Cài đặt của app, hoặc ngôn ngữ thiết bị nếu app hỗ trợ (không thì `en`). Đổi ngôn ngữ trong Cài đặt thì app ghi lại `env.sh`, lệnh chạy sau đó thấy giá trị mới |
| `@COUNTRY@` | quốc gia của thiết bị (mã hai chữ hoa, vd `VN`, `US`); rỗng nếu ngôn ngữ hệ thống không kèm quốc gia |

```sh
export FILES_DIR="@FILES_DIR@"
export EXT_DIR="@EXT_DIR@"
export PATH="$FILES_DIR/bin:$PATH"
```

- Hai lệnh dựng sẵn `slog` và `glog` để script tự ghi / đọc cùng thư mục `$STATE_DIR` mà app dùng để lưu giá trị item (xem "Lưu giá trị theo id", mục 7):
  `slog <id> <giá trị>` ghi, `slog <id>` tạo file rỗng, `slog -d <id>` xóa; `glog <id>` đọc (chưa có file thì in giá trị app truyền vào biến `$id`, tức mặc định hoặc giá trị hiện tại, không tạo file; không có biến đó thì **không in gì**), `glog <id> <giá trị>` ghi nếu chưa có file rồi in giá trị.
  Khác `state_get` cũ: không có giá trị mặc định `0`. Item không cần dùng chúng: app tự lưu và tự đọc lại giá trị.

### Chép assets và lệnh dựng sẵn (bin)

**Chép assets.** Lúc khởi động (trước `init.sh`), app chép **các thư mục cần thiết trong assets** (`scripts`, `bin`, `lib`) ra `no_backup` (không bị Auto Backup sao lưu), giữ nguyên đường dẫn: `assets/scripts/init.sh` -> `no_backup/scripts/init.sh` (cạnh `$HOME`), `assets/bin/glog` -> `$HOME/bin/glog`, `assets/lib/<abi>/libbusybox.so` -> `$HOME/lib/<abi>/libbusybox.so`.

- Chỉ chép thư mục trong danh sách `INCLUDED` của `util/AssetInstaller.kt` (thêm tên vào đó khi cần thêm thư mục); các thư mục khác như `configs` (app đọc thẳng từ assets) không chép. Trong đó `scripts/env.sh` cũng không chép (có key `@KEY@`, app tự ghi bản đã thay key, xem trên). Trong `lib/` chỉ chép thư mục của ABI đang chạy (`$ABI`).
- Tệp trong `bin/` được `chmod 755`. Tệp được ghi ra tệp tạm rồi đổi tên nên không bị lỗi "text file busy".
- Không có tệp đánh dấu: tệp đã chép mang `lastModified` = thời điểm cập nhật app, trùng thì bỏ qua, lệch hoặc mất thì chép lại. Tệp đã chép mà nay không còn trong assets không bị xóa.

**Lệnh dựng sẵn.** `$HOME/bin` (`$BIN_DIR`) nằm trong `PATH` (xem env.sh), nên:

- `assets/bin/<tên>`: script dùng chung mọi ABI (glog, slog, killtree), chép là gọi được ngay. Script nên có dòng `#!/system/bin/sh`.
- `assets/lib/<abi>/libbusybox.so` (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`): file ELF theo ABI. `init.sh` lấy bản của `$ABI`, chép thành `$BIN_DIR/busybox` rồi `chmod 755` và chạy thử. Thêm lệnh ELF mới: bỏ `lib<tên>.so` vào đủ các thư mục ABI rồi thêm đoạn cài tương tự vào `init.sh`.

Chạy trực tiếp được vì app target SDK 28 (xem README); file ELF phải liên kết tĩnh, không dùng `linker` dự phòng.

| Lệnh | Nội dung |
|---|---|
| `busybox` | BusyBox 1.36.1 (bản NDK của osm0sis, qua Magisk-Modules-Repo/busybox-ndk), biên dịch tĩnh. Gọi applet: `busybox ls`, `busybox wget`... (chưa tạo symlink applet để không đè lệnh hệ thống) |
| `glog`, `slog` | Đọc / ghi giá trị trong `$STATE_DIR` (xem env.sh ở trên) |
| `killtree` | Giết toàn bộ tiến trình con cháu (và cả tiến trình gốc): `killtree [thông báo] [tệp / thư mục cần xóa]`. Gốc là `$shell_progres`: số = PID, chữ = mẫu cho `pgrep -f`. Nút Hủy của app dùng lệnh này (xem mục 10) |

- Trang `pages/news.toml` có nhóm nút "Biến env.sh, lệnh dựng sẵn, lưu giá trị" để kiểm tra.
- Chưa thử trên máy thật: cần kiểm tra chạy được ở chế độ không root.
- Key lạ (không có trong bảng) giữ nguyên và ghi một dòng vào log khởi động.
- Giữ nháy kép quanh `@KEY@` để đường dẫn có khoảng trắng vẫn đúng.
- Không có `env.sh` trong assets thì bỏ qua. File lỗi cú pháp không chặn lệnh, nhưng các biến sau chỗ lỗi sẽ thiếu.
- Biến trong `env.sh` có thể bị ghi đè bởi biến cùng tên của item (cùng `id`).

## 4. File trang (pages/*.toml)

```toml
[[item]]
type  = "switch"
id    = "game_mode"
title = "Chế độ game"
desc  = "Tăng xung CPU/GPU"
script = "echo $game_mode > /sys/xxx"
get   = "cat /sys/xxx"       # tùy chọn: đọc trạng thái thật bằng shell lúc item xuất hiện
shell = "live"               # chế độ hiển thị khi chạy (mặc định live)
readonly = "ROOT_MODE != root"
```

## 5. Bố cục

- Thanh trên cùng: tiêu đề là tên app (`[app] name`), lúc mở rộng hiện chữ lớn kiểu Miuix bên dưới hàng icon; vuốt lên thì thu thành chữ nhỏ căn trái, vuốt xuống tới đầu danh sách thì mở rộng lại (một trạng thái chung cho mọi tab).
  Bên phải có 2 icon riêng biệt: Thông tin (menu thả xuống tùy chỉnh chủ đề: một hàng ngang chọn Hệ thống / Sáng / Tối, kèm các ô tích Màu động (Monet) của Miuix,
  Rung khi chạm và Làm mờ nền; lựa chọn được lưu lại) và Nguồn (menu: khởi động lại ứng dụng, hoặc khởi động lại máy bằng `reboot`, cần root).
- Lề ngoài thẻ 16dp (trái, phải, trên, dưới), khoảng cách giữa các thẻ 16dp, đệm bên trong thẻ: trái, phải 16dp, trên và dưới 12dp. Tiêu đề group nằm ngoài thẻ, dính sát thẻ của nó.
- Thanh tab dưới cùng, mỗi trang một tab (icon + title).
- Cửa sổ tab trượt: hiện tối đa 5 tab ở chế độ dọc; màn hình rộng từ 600dp (chế độ ngang) tự tính theo
  chiều ngang (mỗi ô 88dp), tab ít hơn số ô vừa thì hiện hết và không trượt. Khi số tab vượt cửa sổ, vuốt tới tab cuối
  của cửa sổ thì tab kế tiếp hiện ra bên phải và tab đầu ẩn đi; vuốt ngược
  về tab đầu của cửa sổ thì tab trước đó hiện lại.
- Chỉ có 1 tab: ẩn thanh tab, hiện trang toàn màn hình.

### 5.1 Nút nổi (`[fab]`)

Nút tròn ở góc dưới phải của **file tab và file trang con** (nằm trên thanh tab). Không dùng được trong `main.toml` (bị bỏ qua, có cảnh báo) và không hiện ở trang dialog.

`[fab]` chỉ để đổi icon của nút và bọc các mục; các mục khai báo bằng `[[fab.item]]`.

```toml
[fab]
icon = "icons/fab_menu.svg"   # tùy chọn: icon của nút

[[fab.item]]
type  = "refresh"
title = "Làm mới"

[[fab.item]]
type  = "top"
title = "Lên đầu trang"

[[fab.item]]
type   = "button"
title  = "Chạy script"
script = "echo xong"

[[fab.item]]
type   = "file"
id     = "picked_file"
title  = "Chọn tệp"
script = 'echo "$picked_file"'
```

| Khóa | Ở đâu | Mô tả |
|---|---|---|
| `icon` | `[fab]` | Icon của nút. Mặc định theo type nếu chỉ có một mục, icon menu nếu nhiều mục |
| `type` | `[[fab.item]]` | `refresh`, `top`, `button`, `file`, `folder` (bảng dưới) |
| `title` | `[[fab.item]]` | Nhãn trong danh sách; dùng được `@khóa`. `refresh` / `top` mặc định "Làm mới" / "Lên đầu trang"; `button` / `file` / `folder` bắt buộc có (hoặc `title-sh`, nhãn lấy dòng đầu của kết quả) |
| `visible` / `visible-sh`, `readonly` / `readonly-sh`, `lock` / `lock-sh` | `[fab]` và `[[fab.item]]` | Giống item thường (mục 8, 9). Ở `[fab]` áp cho cả nút; ở `[[fab.item]]` áp cho từng mục |

| type của mục | Hành vi | Khóa riêng |
|---|---|---|
| `refresh` | Làm mới trang hiện tại: đọc lại `get`, chạy lại `-sh` của mọi item trong trang (và điều kiện của chính nút nổi) | không có |
| `top` | Kéo trang lên đầu | không có |
| `button` | Chọn là chạy `script` ngay | đọc như item `button`: `script`, `shell`, `confirm`, `timeout`, `refresh`, `title-sh` |
| `file` / `folder` | Mở trình chọn tệp / thư mục; chọn xong chạy `script` với `$id` là đường dẫn | đọc như item cùng tên: `id` (bắt buộc), `multi`, `ext`, `start`, `separator`, `hint`, `default`, `script`, `shell`, `confirm`, `timeout`, `refresh` |

- `[fab]` không nhận `type` / `title` (bị bỏ qua, báo khóa lạ).
- Mục `button` / `file` / `folder` được kiểm tra như item thường: thiếu `title`, thiếu hoặc trùng `id` (chung với item cùng trang) thì bỏ mục và báo cảnh báo. `id` của `file` / `folder` là biến như mọi item, được lưu và truyền cho lệnh khác. `refresh` của mục chỉ có tác dụng trong cùng trang.
- Danh sách chỉ vẽ chữ: `desc`, `icon` của mục không được dùng.
- Giao diện kính, từ hai mục đang hiện: bấm nút thì menu kính phóng ra từ chính nút nổi và thu lại tại chỗ (Miuix `GlassIconDropdownMenu`). Giao diện thường: popup Miuix neo theo nút.
- Nút tự ẩn khi danh sách cuộn chạm đáy (và thật sự cuộn được), hiện lại khi cuộn ngược lên; menu đang mở thì nút không ẩn. Không có khóa TOML để tắt. Giao diện thường: nút nền màu chính có bóng; giao diện kính: viên tròn kính.
- `[fab]` ẩn (`visible` sai): mất nút. `readonly` đúng: nút mờ, không bấm được. `lock` đúng: bấm nút hiện snackbar lý do. `readonly` thắng `lock`.
- `[[fab.item]]` ẩn: mất khỏi danh sách. `readonly`: dòng mờ, không chọn được. `lock`: chọn thì hiện lý do.
- Chỉ tính các mục đang hiện: còn một mục thì không hiện danh sách, bấm nút là chạy luôn (điều kiện `readonly` / `lock` của mục đó áp lên nút); từ hai mục: hiện danh sách; không còn mục nào hiện: mất nút.
- Khóa lạ, `type` thiếu hoặc không hợp lệ: bỏ qua mục đó và báo cảnh báo; không có mục hợp lệ nào thì không hiện nút.
- Các type khác (link, page, input, select...) sẽ bổ sung sau.

### 5.2 Menu ba chấm (`[menu]`)

Nút ba chấm ở góc phải thanh trên, **chỉ của file trang con** (trang mở từ item `link` có `page`). File tab và `main.toml` khai báo `[menu]` thì bị bỏ qua và có cảnh báo; trang dialog cũng không hiện.

Cú pháp, các type của mục (`refresh`, `top`, `button`, `file`, `folder`), khóa riêng và điều kiện `visible` / `readonly` / `lock` giống hệt `[fab]` (mục 5.1), chỉ khác:

- Mục khai báo bằng `[[menu.item]]`.
- `[menu]` không có `icon`: nút luôn là ba chấm (khóa này bị báo khóa lạ).
- Luôn mở danh sách khi bấm, kể cả chỉ còn một mục đang hiện.
- Giao diện kính: nút ba chấm là viên kính, bấm thì menu kính phóng ra từ chính nút và thu lại tại chỗ (Miuix `GlassIconDropdownMenu`, một cấp, không có menu con). Giao diện thường: popup Miuix neo theo nút.
- `id` của mục `file` / `folder` dùng chung phạm vi với item và `[[fab.item]]` cùng trang (trùng id thì bỏ mục và báo cảnh báo).

```toml
[menu]

[[menu.item]]
type  = "refresh"
title = "Làm mới trang"

[[menu.item]]
type   = "button"
title  = "Chạy script"
script = 'echo "xong"'
shell  = "banner"
```

Demo: `pages/types/menu.toml` (mở từ trang "Các type" > menu).

### 5.3 Quản lý file (menu 3 gạch)

Mục đầu của ngăn menu 3 gạch mở **Quản lý file** (Activity riêng, `FileManagerActivity`, cùng chủ đề / ngôn ngữ / giao diện kính của app). Không cấu hình bằng TOML.

- Mở ở `ToolScript` trong bộ nhớ trong (`@EXT_DIR@`, tự tạo nếu chưa có). Thanh đường dẫn bấm được ở đầu danh sách, dòng `..` để lên thư mục cha. Back lùi lên thư mục cha (giống trình chọn tệp) tới thư mục mở đầu hoặc `/` rồi đóng.
- Danh sách: thư mục trước tệp; sắp xếp theo tên / ngày sửa / kích thước (chọn lại mục đang dùng thì đảo chiều), bật tắt hiện tệp ẩn; lựa chọn được nhớ.
- Nhấn giữ một mục để vào chế độ chọn nhiều (chạm để chọn thêm; X ở góc trái hoặc Back để thoát; nút tích ở góc phải là chọn tất cả). Thanh nút ở đáy: Đổi tên (chỉ khi chọn một mục), Sao chép, Di chuyển, Xóa (hỏi xác nhận, xóa hẳn, không có thùng rác).
- Sao chép / Di chuyển: mở thư mục đích rồi bấm "Dán vào đây". Mục đích đã có mục trùng tên thì hỏi từng mục: một hàng radio Ghi đè (thư mục thì gộp, tệp trùng bị thay) / Đổi tên (thêm 1, giữ cả hai: "tên (1).đuôi") / Bỏ qua, ô "Đổi tên tệp bị đè thành .bak" (chỉ với Ghi đè; đã có `tên.bak` thì bị thay), ô "Áp dụng cho tất cả" (dùng lựa chọn đó cho các mục trùng còn lại), rồi Hủy (dừng cả thao tác) | Xác nhận. Chép vào chính thư mục chứa mục đó thì tự đặt tên mới ("tên (1).đuôi"). Không chép / chuyển một thư mục vào chính nó. Có hộp thoại tiến trình, bấm Hủy để dừng (phần đã chép dở của mục đang làm bị dọn).
- Thông tin (một mục): đường dẫn, loại, dung lượng, ngày sửa, quyền, chủ sở hữu (uid / gid) và SELinux (đọc bằng `ls -dZ`, không đọc được thì ẩn dòng). Nhấn giữ đường dẫn hoặc mã băm để sao chép. Nút Checksum (chỉ với một tệp) chuyển hộp thoại sang màn hình mã băm: tự tính MD5, SHA-1, SHA-256; Hủy / Đóng / Back quay lại Thông tin (đang tính thì dừng). Nút Sửa cạnh quyền / chủ sở hữu / SELinux chạy `chmod` / `chown` / `chcon` qua trình thực thi của app (cần root cho tệp không thuộc app); thư mục có ô áp dụng cho cả bên trong (`-R`).
- Menu Tùy chọn (icon ba chấm): sắp xếp, hiện tệp ẩn, tạo thư mục, tạo tệp.
- Chạm vào tệp chưa làm gì (xem / mở tệp để bản sau). Chưa vào được thư mục cần root (dùng quyền "Truy cập tất cả tệp" của app).

### 5.4 Terminal (menu 3 gạch và `type = "terminal"`)

Mục thứ hai của ngăn menu 3 gạch (sau Quản lý file) mở **Terminal** (Activity riêng, `TerminalActivity`, cùng chủ đề / ngôn ngữ / giao diện kính). Thẻ `type = "terminal"` trong TOML mở cùng trang đó.

- Shell thật trong PTY (như Termux): có `su` thì chạy shell root, không thì `sh` thường; chạy được `read`, `vim`, `nano`, `top`, `htop`, `less`, `python` (REPL), lệnh hỏi mật khẩu, job nền... Bộ giả lập xterm viết bằng Kotlin (`ui/terminal/emu`: màu 16 / 256 / truecolor, in đậm / nghiêng / gạch chân, vẽ khung DEC, ký tự rộng, màn hình phụ, vùng cuộn, chuột, dán an toàn), phần PTY là mã C nhỏ `app/src/main/cpp/pty.c` (cần NDK + CMake khi build).
- Bàn phím mềm gõ thẳng vào shell (Enter, Backspace, Tab của bàn phím), phím cứng đầy đủ (mũi tên, F1-F12, Ctrl / Alt + chữ). Vol- là Ctrl dính; giữ Vol+ rồi bấm `w a s d` (mũi tên), `p` / `n` (PgUp / PgDn), `t` (Tab), `e` (Esc), `x` (Del), `1`-`9` `0` (F1-F10), `h` `u` `l` (`~` `_` `|`).
- Hàng phím phụ ghim trên bàn phím (hai hàng bảy phím): `ESC` `SYM` `MSG` `HOME` `↑` `END` `PGUP` và `TAB` `CTRL` `ALT` `←` `↓` `→` `PGDN`. `SYM` đổi hàng phím sang trang ký tự đặc biệt (`/ - | ~ \ _ " ' & * ; $ >`), bấm một ký tự thì gõ rồi tự quay về trang chính. `MSG` mở thanh soạn văn bản nhiều dòng thay cho hàng phím: nút đóng, ô nhập (Enter xuống dòng), nút gửi (gửi từng dòng như gõ Enter, kèm Enter cuối; thanh vẫn mở để trả lời tiếp, bấm đóng để quay về hàng phím). CTRL, ALT là phím dính (sáng khi bật, áp cho chữ / phím kế tiếp); mũi tên giữ để lặp. Ở dòng lệnh, CTRL / ALT + ← / → nhảy theo từ, các phím di chuyển khác gửi như phím thường (shell không in chữ lạ); trong vim, htop... gửi mã chỉnh đầy đủ. F1-F12 gõ bằng phím cứng hoặc giữ Vol+ rồi bấm `1`-`9` `0`.
- Cử chỉ: vuốt dọc cuộn lịch sử, nhấc tay nhanh thì cuộn tiếp có đà (màn hình phụ như vim thì gửi mũi tên, chương trình bật chuột thì gửi lăn chuột); chạm để hiện bàn phím (và bấm chuột nếu chương trình bật chuột); nhấn giữ vào chữ để chọn cả từ, kéo hai tay cầm để chỉnh vùng chọn, thanh nổi trên vùng chọn có Sao chép / Dán; nhấn giữ vào chỗ trống hiện Dán (dán không tự chạy: phải bấm Enter; nhiều dòng thì cả đoạn chạy như một lệnh); chạm ra ngoài để bỏ chọn; chụm hai ngón đổi cỡ chữ (hiện phần trăm, 100% là mặc định; nhớ lại cho lần sau).
- Thanh trên: nút `+` (Phiên mới); từ hai phiên trở lên nút này thành nút chọn phiên (danh sách phiên, dấu tick ở phiên đang mở, dòng cuối là Phiên mới); bên cạnh là menu ba chấm: Sao chép tất cả, Chia sẻ đầu ra, Xóa màn hình, Toàn màn hình, Giữ màn hình sáng, Phím phụ (ẩn / hiện hàng phím), Đóng phiên, Khởi động lại shell (khi shell đã chết), Đóng tất cả phiên. Mục Toàn màn hình (có dấu tick) ẩn thanh trên và thanh điều hướng của hệ thống (thanh trạng thái vẫn hiện để xem đồng hồ); thoát bằng bấm Back hệ thống hai lần liên tiếp (lần đầu hiện thông báo nhắc). Shell thoát với mã 0 (`exit`, Ctrl+D) thì đóng phiên ngay (hết phiên thì thoát trang); thoát với mã khác 0 thì giữ đầu ra, in `[Process completed (code N) - press Enter]` và chờ Enter (từ bàn phím hoặc hộp MSG) để đóng phiên. Menu ba chấm có thêm Khởi động lại shell (chỉ hiện khi shell đã chết) và Đóng tất cả phiên (thoát trang).
- Mỗi phiên mới in lời chào ngắn (kiểu Termux: chạy với quyền root hay thường, mã nguồn, vài mẹo) trước lời nhắc đầu tiên; khởi động lại shell thì không in lại.
- Phiên nằm ở bộ nhớ app: đóng trang rồi mở lại vẫn còn (chương trình đang chạy chạy tiếp), mất khi tắt app. Menu 3 gạch có một nhóm phiên riêng; mỗi thẻ `terminal` một nhóm riêng theo `id` (không có `id` thì theo `title`).
- Shell nạp env.sh và `[app] env` của app (biến được export) rồi chạy `init` qua tệp khởi tạo `ENV`; lời nhắc kiểu Termux (`~ $` ở home, `~/a/b $` trong home, ngoài home là đường dẫn đủ; sâu quá hai cấp thì rút thành `.../cha/con $`; `#` khi root). Chế độ ROM / adb chưa có nên dùng shell thường.
- Thẻ `terminal`: `cwd` là thư mục mở đầu (phải bắt đầu bằng `/`, sai thì báo cảnh báo và dùng gốc bộ nhớ trong), `init` là lệnh chạy sẵn khi shell của phiên đầu tiên khởi động. Cả hai chỉ dùng khi nhóm phiên chưa có. Không lưu giá trị, không dùng được trong dialog.

```toml
[[item]]
type  = "terminal"
id    = "dev_shell"
title = "Terminal"
desc  = "Gõ lệnh trực tiếp"
cwd   = "/storage/emulated/0/ToolScript"
init  = "echo Xin chào"
```

### 5.5 Chat (`type = "chat"`)

Thẻ mở trang chat (Activity riêng `ChatActivity`, cùng chủ đề / ngôn ngữ / giao diện kính). Mỗi lượt hỏi chạy `script` một lần; stdout là câu trả lời, stderr là tiến trình.

- Khóa của thẻ: `id`, `title`, `desc`, `script` (bắt buộc, thiếu thì bỏ thẻ và báo cảnh báo), `greeting` (lời chào hiện đầu phiên), `greeting-sh` (lệnh shell in lời chào, chạy mỗi lần mở trang; thành công và có đầu ra thì thay `greeting`, không thì dùng `greeting`), `close-sh` (lệnh shell chạy khi đóng một phiên, sau khi script của phiên đã dừng và trước khi xóa thư mục phiên; nhận `CHAT_ID`, `CACHE_DIR`, `CHAT_DIR`, `CHAT_INBOX` và giá trị các item của trang menu; tối đa 30 giây), `name` (tên hiện trên bong bóng của chat, mặc định là `title`; tin của người dùng luôn ghi "Bạn"), `fold-stderr` (mặc định `true`: khối tiến trình thu gọn; `false` mở sẵn). Không có `cmd` / `cwd`. Không dùng được trong dialog.
- Menu: `page` trỏ tới một file trang (như link dialog) và luôn mở dạng dialog, không cần `style`; có thể dùng mọi item của dialog (`switch`, `checkbox`, `select`, `input`, `slider`...). Dialog có Hủy / Xác nhận: Hủy hoặc chạm ra ngoài thì khôi phục giá trị như lúc mở. Giá trị lưu chung với trang chính (theo `id`) và script chat nhận giá trị của mọi `id` trong trang menu qua biến môi trường cùng tên. Không khai báo `page` thì nút Menu bị khóa. Menu chỉ có khi mở chat từ thẻ trong trang chính (mở lại từ thông báo sau khi app bị tắt thì nút Menu bị khóa tới khi mở lại từ thẻ).
- Biến môi trường của script: `TASK` (câu hỏi), `CHAT_ID` (10 chữ số ngẫu nhiên, mỗi phiên một số), `CACHE_DIR` (thư mục dữ liệu của cả thẻ, nằm trong bộ nhớ ngoài riêng của app), `CHAT_DIR` (`CACHE_DIR/CHAT_ID`, xóa khi đóng phiên), `CHAT_INBOX` (`CHAT_DIR/inbox`).
- Thanh nhập `[menu | ô nhập | gửi]`: rảnh thì nút trái là Menu và nút phải chạy script; đang chạy thì nút trái thành Hủy (giết cả cây tiến trình) và nút phải ghi tin vào `CHAT_INBOX` (tệp `msg_*.txt`, ghi `.tmp` rồi đổi tên) để script tự đọc. Khi stdout bắt đầu có chữ mà script chưa thoát, cả hai nút bị khóa tới khi script thoát (Hủy bật lại nếu script kẹt quá 60 giây). Tệp trong hộp thư còn sót khi script thoát được gửi lại thành lượt hỏi mới.
- Phiên: menu ba chấm gồm Tạo phiên, Đổi tên phiên, Đóng phiên hiện tại (chạy `close-sh` nếu có, rồi xóa lịch sử và `CHAT_DIR`; đang chạy thì hỏi xác nhận), rồi danh sách phiên (tick phiên đang mở, icon chạy). Tên tự đặt từ câu hỏi đầu (khoảng 24 ký tự), trùng thì thêm `(2)`. Các phiên chạy song song; rời trang script vẫn chạy nền (thông báo giữ nền) và có thông báo khi xong nếu người dùng cho phép.
- Lịch sử lưu ra tệp nên còn sau khi khởi động lại app (khối tiến trình lưu tối đa ~20000 ký tự, mất màu ANSI).

```toml
[[item]]
type     = "chat"
id       = "ai_chat"
title    = "Trợ lý"
greeting = "Xin chào, bạn cần gì?"
script   = "python3 $HOME/agent/Ai.py"
page     = "pages/ai_menu.toml"   # trang menu (các item bật / tắt), tự mở dạng dialog
```

#### Chat cố định trong nhóm "Công cụ" (thư mục `tools/`)

Muốn một mục Chat luôn có trong nhóm "Công cụ" của menu 3 gạch (cạnh Quản lý file và Terminal) mà không đặt thẻ vào trang nào: đặt file `*.toml` vào thư mục `tools/`.

- Nguồn đọc, theo thứ tự: `tools/` cạnh `main.toml` (assets, hoặc đường dẫn ngoài nếu app phụ nạp từ ngoài) rồi `$HOME/tools/` (thư mục home của app, `no_backup/home/tools`, chỉ app chính). Trong mỗi nguồn xếp theo tên file; trùng `id` thì bản ở `$HOME` đè bản trước. Thêm hoặc sửa file ở `$HOME/tools` có hiệu lực từ lần mở app sau, không cần build lại.
- Mỗi file là một trang TOML thường (`[[item]]`) và chỉ nhận `type = "chat"`; type khác bị bỏ qua kèm cảnh báo. Khóa dùng như thẻ chat ở trên, thêm `icon` (tùy chọn) cho icon của dòng trong menu, mặc định icon gửi.
- Bấm mục: đóng menu rồi mở trang chat (mỗi `id` một nhóm phiên, riêng với các thẻ chat khác). Có `page` thì nút Menu của thanh nhập dùng trang đó; đường dẫn `page` tính từ `assets/configs` hoặc là đường dẫn tuyệt đối.
- Không có thư mục `tools/` hoặc thư mục trống thì nhóm Công cụ giữ nguyên hai mục dựng sẵn.

```toml
# $HOME/tools/chat.toml
[[item]]
type   = "chat"
id     = "menu_chat"
title  = "Chat"
script = "python3 $HOME/agent/Ai.py"
```

## 6. Các trường chung của item

| Trường | Bắt buộc | Mô tả |
|---|---|---|
| `type` | có | Loại thành phần |
| `id` | tùy loại | Định danh, dùng làm tên biến |
| `title` | có (`[[group]]` không bắt buộc; `text` có thể bỏ nếu có `desc`) | Tiêu đề hiển thị |
| `desc` | không | Mô tả phụ |
| `icon` | không | Icon bên trái tiêu đề, đường dẫn như icon tab (`icons/x.svg` trong configs, hoặc `/sdcard/...`). Mặc định tô màu theo theme (xem `icon_tint`). Dùng được cho mọi type trừ `text` (bị bỏ qua); `group` chưa hỗ trợ |
| `icon_size` | không | Kích thước icon (dp), số dương, mặc định `24` |
| `icon_tint` | không | `true` (mặc định): tô icon theo màu theme; `false`: giữ nguyên màu của ảnh (PNG / SVG nhiều màu) |
| `divider` | không | Chỉ có tác dụng với item con của `[[group]]`. `true`: vẽ đường kẻ ngăn cách ngay dưới item này (giữa nó và item hiện kế tiếp). Mặc định `false`. Không vẽ ở item cuối của group (kể cả khi các item sau bị ẩn) và group chỉ có một item; item đứng ngoài group bỏ qua khóa này |
| `visible` / `visible-sh` | không | Điều kiện hiện item, sai thì ẩn hẳn (mục 8, 9) |
| `readonly` / `readonly-sh` | không | Điều kiện làm mờ item, không bấm được (mục 9) |
| `lock` / `lock-sh` | không | Điều kiện khóa: bấm vào thì hiện snackbar lý do (mục 9) |
| `title-sh` / `desc-sh` | không | Lệnh shell in tiêu đề / mô tả động; `title` / `desc` là giá trị tạm và dự phòng (mục 9.2) |
| `refresh` | không | `true` làm mới cả trang, hoặc `"id1,id2"` làm mới các item đó (chỉ trong cùng trang), sau khi lệnh của item xong thành công (mục 9.1) |
| `shell` | không | Chế độ hiển thị khi chạy lệnh (mục 10), mặc định `live` |
| `confirm` | không | Nội dung hộp thoại xác nhận trước khi chạy |
| `secrets` | không | `"id1,id2"`: các `password` mà `script` của thẻ này được đọc, thành biến môi trường `$id1`, `$id2` của lệnh (mục 7.0). Không khai báo thì không đọc được bí mật nào (trừ thẻ `password` đọc chính nó) |
| `timeout` | không | Giây. Không khai báo thì lệnh `script` chạy **không giới hạn thời gian**; có khai báo thì quá số giây đó bị dừng và báo hết giờ. Riêng lệnh `get` không khai báo vẫn giới hạn 30 giây để không treo giao diện |

## 7. Các loại item (type)

| type | Trường riêng |
|---|---|
| `text` | `style` (`normal` mặc định, `info`, `warning`, `error`; đoạn chữ viết ở `desc`) |
| `button` | `script` |
| `switch` | `script` (chạy khi đổi, `$id` = `1` bật / `0` tắt), `get` |
| `input` | `hint`, `default`, `script`, `input_type` (`text`/`number`) |
| `password` | `id` (bắt buộc), `hint`, `script`; ô nhập bí mật lưu mã hóa theo `id`, xem mục 7.0 |
| `slider` | `min`, `max`, `step`, `default`, `script` |
| `link` | `tab` (id của một `[[tab]]`, chuyển tab) hoặc `page` (đường dẫn file trang con, mở trang mới) |
| `url` | `url` (bắt buộc, chỉ `http://` hoặc `https://`); bấm thẻ mở liên kết ngay trong app bằng Custom Tabs, xem bên dưới |
| `download` | `id`, `script` (bắt buộc), `url` (chỉ `https://`) hoặc `url-sh`; tải tệp rồi chạy `script`, xem mục 7.2 |
| `webpage` | `file` hoặc `html` (nội dung HTML), `fullscreen`, `shell`, `timeout`; bấm thẻ mở trang HTML toàn màn hình có cầu nối `ToolScript` chạy shell, xem mục `webpage` / `html` bên dưới |
| `html` | `file` hoặc `html`, `height` (dp), `shell`, `timeout`; thẻ HTML nhúng ngay trong trang, xem mục `webpage` / `html` bên dưới |
| `terminal` | `cwd` (thư mục mở đầu, đường dẫn tuyệt đối), `init` (lệnh chạy sẵn khi mở phiên lần đầu); bấm thẻ mở trang Terminal, xem mục 5.4 |
| `chat` | `script` (bắt buộc), `greeting`, `greeting-sh`, `close-sh`, `name`, `fold-stderr`; `page` = trang menu dạng dialog của nút Menu; bấm thẻ mở trang chat, xem mục 5.5 |
| `subapp` | `id` (mã app phụ), `config` (đường dẫn `main.toml` của app phụ); mở app phụ có cấu hình riêng, xem mục 7.1 |
| `checkbox` | `script`, `get` (giống `switch`, hiện ô tick) |
| `radio` | `options`, `default`, `script` (hiện sẵn mọi lựa chọn, mỗi dòng một nút tròn) |
| `dropdown` | `options`, `default`, `script` (chọn bằng menu thả xuống) |
| `select` | `options`, `multi`, `default`, `script`, `columns`, `separator` (chọn trong danh sách: `multi = true` mặc định chọn nhiều, `multi = false` chọn một; xem bên dưới) |
| `file` / `folder` | `start`, `ext` (chỉ `file`), `multi` (mặc định `false`), `hint`, `default`, `script`, `separator` (ô đường dẫn và trình quản lý tệp, xem bên dưới) |
| `applist` | `options-sh` (bắt buộc, lệnh in danh sách app), `multi`, `default`, `script`, `separator` (chọn app trên máy, xem bên dưới) |
| `progress` | `min`, `max`, `default`, `get` (chỉ để xem, không có lệnh chạy) |

`slider`: `max < min` thì hai giá trị được đổi chỗ; `min = max` thì `max` được đặt lại thành `min + step`; `step` không chia hết `max - min` thì thanh trượt không tới được `max`. Cả ba trường hợp đều hiện cảnh báo cấu hình ở đầu trang.

`group` không phải một `type`: nhóm khai báo bằng `[[group]]` riêng, item con
nằm trong `[[group.item]]`.

```toml
[[item]]                      # item đứng ngoài nhóm
type    = "text"
title   = "Chào mừng"
desc    = "Nội dung"

[[group]]
title = "Công tắc"            # tùy chọn; hiện sát phía trên thẻ. Bỏ trống thì group chỉ có thẻ, không có tiêu đề

[[group.item]]
type  = "switch"
id    = "game_mode"
title = "Chế độ game"
```

- `[[group]]` dùng được `title` (không bắt buộc), `visible`, `readonly`, `lock` (và các bản `-sh`); không có `type`. `readonly` của group làm mờ mọi item con; `lock` của group khiến bấm vào item con nào cũng hiện lý do.
- Thứ tự `[[item]]` và `[[group]]` trên trang theo thứ tự xuất hiện trong file.
- Các item con trong một `[[group]]` nằm chung trong một thẻ lớn. `[[item]]` đứng ngoài group thì mỗi item một thẻ riêng.
- Muốn kẻ ngang giữa các item con, đặt `divider = true` ở item đứng trên đường kẻ (ví dụ `divider = true` ở item một thì đường kẻ nằm giữa item một và item hai). Đường kẻ không vẽ sau item cuối đang hiện của group.
- Group mà mọi item con đều bị ẩn (`visible` / `visible-sh`) thì ẩn luôn cả group (kể cả tiêu đề nếu có).
- Chưa hỗ trợ group lồng group (`[[group.group]]`).

### 7.0 Bí mật (`type = "password"` và `secrets`)

- `password` là ô nhập bí mật (token, mật khẩu, khóa API...). Cần `id` (tên biến hợp lệ, không trùng id khác và không thuộc id dành riêng). Là **ô nhập một dòng ngay trong thẻ**, dùng được cả ngoài lẫn trong dialog của `link`: trông giống `input` (khai báo `script` thì có nút Chạy trong ô; `input` cũng vậy, không có `script` thì ẩn nút), chữ bị che, nút con mắt để hiện / ẩn. Gõ tới đâu lưu tới đó, chữ vẫn nằm trong ô và mở lại vẫn còn; xóa hết chữ thì xóa giá trị đã lưu. `hint` là nhãn ô. Không có `default`.
- Lưu: AES-256-GCM, khóa trong Android Keystore (không xuất ra được), file theo `id` ở `no_backup/secrets/` (không vào sao lưu tự động). App phụ có kho riêng, không đọc được bí mật của app chính. Gỡ app hoặc đổi máy thì không giải mã lại được, phải nhập lại.
- Giá trị **không nằm trong kho biến**: không vào `$id` của các lệnh khác, không lưu ở `STATE_DIR`; chỉ có trong lệnh của chính thẻ `password` đó và thẻ khai báo `secrets`.
- Đọc bí mật: thẻ `password` tự đọc được giá trị của chính nó trong `script` của nó (không cần khai báo). Thẻ khác khai báo `secrets = "id1,id2"` (chuỗi, cách nhau dấu phẩy). **Chỉ `script` của thẻ đó** nhận `$id1`, `$id2` (không áp cho `get`, `desc-sh`, `visible-sh`... hay thẻ khác). Chúng được **export** như biến môi trường của lệnh, nên script con (`sh file.sh`, `python`...) cũng đọc được; chạy `env` thì dòng của chúng hiện `***` vì đầu ra đã bị lọc. Mục tiêu là **không in bí mật ra màn hình**, không phải giấu khỏi tiến trình khác: `ps` (nếu đưa vào tham số) và `/proc/<pid>/environ` của lệnh vẫn thấy với cùng uid hoặc root.
- Cách chạy: trước script, app giải mã các id đã khai báo vào thư mục tạm quyền riêng tư (tên ngẫu nhiên), đoạn mở đầu đọc vào biến, export rồi xóa thư mục ngay; app xóa lại khi lệnh kết thúc (kể cả lỗi / hủy). Id chưa đặt giá trị thì biến để trống.
- Mọi đầu ra của lệnh (log, banner, thông báo, kết quả) bị thay giá trị bí mật bằng `***`. Chỉ lọc giá trị nguyên bản dài từ 4 ký tự; dạng đã biến đổi (base64, băm, cắt một phần) không lọc được.
- Giới hạn: root và tiến trình cùng uid với app vẫn đọc được trong lúc lệnh chạy; trong dialog của `link` giá trị lưu ngay khi gõ (Hủy của dialog không hoàn tác), và thẻ `link` đó khai báo `secrets` thì `script` chạy khi bấm Xác nhận đọc được, terminal và chat chưa nhận `secrets`.

### 7.1 App phụ (`type = "subapp"`)

Thẻ mở một app phụ: cùng giao diện với app chính nhưng đọc `main.toml` riêng, nên tab, trang, `[app] env`, ngôn ngữ (`lang` / `lang-sh`) đều của riêng nó.

```toml
[[item]]
type   = "subapp"
id     = "abc"                       # bắt buộc: chữ, số, _ . - ; không được trùng giữa các app phụ
title  = "Tool ABC"
desc   = "Cấu hình riêng"
icon   = "icons/abc.svg"
config = "apps/abc/main.toml"        # bắt buộc: tương đối `assets/configs`, hoặc tuyệt đối bắt đầu bằng /
```

- Bấm thẻ hiện menu thả xuống: **Mở ứng dụng** hoặc **Tạo lối tắt** (ghim ra màn hình chính, cần Android 8 trở lên; icon lối tắt là icon của app, tên lối tắt là `title`).
- Đường dẫn tương đối trong `main.toml` của app phụ (`file`, `page`, `icon`, `lang`, `lang-sh`) tính từ **thư mục chứa `main.toml` đó**, không phải `assets/configs`. Đường dẫn tuyệt đối giữ nguyên. Ví dụ `config = "apps/abc/main.toml"` thì `file = "pages/home.toml"` là `assets/configs/apps/abc/pages/home.toml`.
- Thanh tab: `main.toml` của app phụ có từ 2 `[[tab]]` thì hiện thanh tab ở dưới như app chính (cửa sổ trượt, giao diện kính, `[fab]` đều dùng được); chỉ 1 tab thì ẩn thanh tab. Bộ demo `apps/demo/` có 4 tab (Trang chủ, Điều khiển, Dữ liệu, Hướng dẫn), `lang/lang.sh` riêng, `init-sh` đếm số lần mở, trang con có `[menu]` và một dialog.
- Quyền "Lối tắt" (ROM Xiaomi: MIUI / HyperOS): quyền này mặc định tắt và không xin được bằng hộp thoại; thiếu quyền thì lối tắt không xuất hiện dù app đã gửi yêu cầu. Bấm "Tạo lối tắt" thì app đọc app-op `10017` (API nội bộ, qua reflection); thiếu quyền thì hiện hộp thoại hai nút: Vẫn tạo (gửi yêu cầu như thường, phòng khi đọc quyền sai) và Mở cài đặt (trình sửa quyền của Bảo mật Xiaomi, không có thì màn hình Thông tin ứng dụng). Máy không phải Xiaomi hoặc không đọc được quyền thì tạo lối tắt luôn như cũ.
- Biến riêng của app phụ: `$SUBAPP_ID` (mã `id` của app phụ) và `$SUBAPP_DIR` (`no_backup/subapps/<id>`, cạnh `$HOME` và `scripts`, không bị Auto Backup sao lưu; app tự tạo sẵn thư mục). `$SUBAPP_DIR` để tệp tải về, cache... của app phụ, tách khỏi `$STATE_DIR` (`files/subapps/<id>/state`, giá trị item). App chính không đặt hai biến này, nên script kiểm tra app phụ bằng `[ -n "$SUBAPP_ID" ]`. Dùng được trong `script`, `get`, `*-sh`, `[app] env` và `init-sh` của app phụ; chỉ có trong shell nên không viết được trong điều kiện `visible` / `readonly` / `lock`. Hai tên này là id dành riêng (item không đặt `id` trùng được). `$SUBAPP_DIR` không nằm trong `$HOME` nên MT Manager (DocumentsProvider) không thấy.
- Dùng chung khâu khởi động: `init.sh`, chép assets, `env.sh` (và mọi biến trong đó) dùng chung với app chính, chạy một lần. Cần biến khác thì khai báo trong `[app] env` của `main.toml` app phụ; phần này chỉ chạy trước lệnh của app phụ.
- Dữ liệu tách riêng: giá trị item lưu ở `files/subapps/<id>/state`; app tự đặt lại `$STATE_DIR` trỏ tới đó (trước `[app] env` của app phụ) nên `glog` / `slog` ghi đúng chỗ.
- **App phụ không được chứa app phụ**: item `subapp` nằm trong `main.toml` hay trang của một app phụ bị bỏ kèm cảnh báo.
- Nút Back: ở màn hình chính của app (không còn trang con, hộp thoại, menu nào đang mở), Back lần đầu hiện toast, Back lần hai trong 2 giây mới thoát. App phụ mở từ thẻ thì Back lần hai quay về trang thẻ; mở từ lối tắt thì thoát hẳn (tác vụ riêng trong Recents). App chính cũng áp dụng, Back lần hai đóng app.
- Mục Nguồn trong app phụ: "Khởi động lại" mở lại chính app phụ (nạp lại TOML), "Đóng" chỉ đóng app phụ, không thoát tiến trình nên app chính vẫn chạy.
- Phiên bản hiện tại: các app phụ cùng chạy trong một tiến trình với app chính, dùng chung backend (root / thường), Nhật ký chạy script và chủ đề / ngôn ngữ. Mở cùng một app phụ từ thẻ lẫn lối tắt thì có hai bản chạy song song (chung thư mục dữ liệu).

### 7.2 Tải tệp (`type = "download"`)

```toml
[[item]]
type   = "download"
id     = "rom_file"
title  = "Tải module"
url    = "https://example.com/module.zip"
script = '''echo "Đã tải: $rom_file"'''
```

- `id` và `script` bắt buộc. Cần `url` (chỉ `https://`) hoặc `url-sh`; có cả hai thì dùng `url`.
- `url-sh`: lệnh shell, dòng đầu tiên có chữ là địa chỉ tải (phải là `https://`). Giới hạn 20 giây, đổi bằng `timeout`.
- Tệp lưu ở cache của app với tên ngẫu nhiên, giữ đuôi tệp lấy từ địa chỉ (nếu có). `$id` là đường dẫn đầy đủ, chỉ dùng được trong `script`, không được lưu.
- `script` chạy xong (thành công, lỗi hoặc bị hủy) thì tệp bị xóa. Cần giữ lại thì `script` phải tự chép đi. Lệnh chạy nền (`&`) có thể không còn thấy tệp.
- Đang tải có phần trăm, thanh tiến trình và nút Hủy. Lỗi thì hàng hiện "Thử lại". `confirm` được hỏi trước khi tải.
- Không tải tiếp khi đứt mạng, không tải nền bằng thông báo. App bị tắt thì tệp dở được xóa ở lần mở sau.
- Không dùng được trong dialog.

### Lưu giá trị theo id

Mọi item có `id` và có giá trị (`switch`, `checkbox`, `input`, `radio`, `dropdown`, `select`, `applist`, `file`, `folder`, `slider`, `progress`) được lưu tự động:

- Mỗi `id` một file, **tên file = id**, nằm trong `$STATE_DIR` (`files/state`). Nội dung là giá trị kèm xuống dòng, cùng định dạng với `slog`
  (`switch` / `checkbox` lưu `1` hoặc `0`).
- Mỗi lần giá trị đổi (với `switch`, `checkbox`, `radio`, `dropdown`: sau khi lệnh chạy thành công) app ghi lại file.
- File chỉ được tạo khi giá trị đổi. Lúc mở app: chưa có file thì dùng giá trị mặc định trong bộ nhớ (`default`, hoặc `0`, `min`, lựa chọn đầu), không tạo file; có file thì lấy giá trị trong đó.
  File có giá trị không hợp lệ (vd lựa chọn không còn trong `options`, không phải số) thì bị xóa, dùng mặc định.
- Item không có `id`, và `text` / `button` / `link` / `url` / `subapp`, không lưu gì (`id` của `subapp` là mã app phụ, không phải biến).
- `id` chỉ gồm chữ, số, `_`, `.`, `-` (tối đa 128 ký tự, không bắt đầu bằng `.` hoặc `-`); id khác không được lưu.
- `get` (switch, checkbox, progress) vẫn dùng được nhưng là tùy chọn: có khai báo thì lúc item xuất hiện app chạy `get` và lấy kết quả thay cho
  giá trị đã lưu (rồi lưu lại). Dùng khi trạng thái thật nằm ở hệ thống (vd `cat /sys/xxx`).
- Script đọc được giá trị bằng `glog <id>`; lệnh chạy qua app còn dùng thẳng `$id` (app truyền sẵn mọi giá trị item, cả mặc định, nếu `id` là tên biến hợp lệ: chữ, số, `_`).

Cách khai báo `options` (dùng cho `radio`, `dropdown`, `select`):

```toml
[[item]]
type  = "radio"
id    = "governor"
title = "Governor"
script = "echo $governor > /sys/yyy"
options = [
  "Hiệu năng|performance",   # "nhãn|giá trị"
  "Tiết kiệm|powersave",
  "schedutil",               # không có | thì nhãn = giá trị
]
```

- `columns` (tùy chọn, chỉ với `select`): số cột lựa chọn trong hộp thoại, `1` (mặc định, mỗi lựa chọn một dòng) hoặc `2` (hai lựa chọn mỗi hàng). Giá trị khác thì cảnh báo và dùng `1`. `columns` chỉ có tác dụng với hộp thoại nhỏ (dưới 6 mục), chế độ toàn màn hình luôn một cột.
- Mỗi phần tử là một chuỗi `"nhãn|giá trị"`, tách ở dấu `|` đầu tiên.
- Nhãn hiện trên giao diện, giá trị được truyền vào lệnh qua `$id`.
- Phần tử có giá trị rỗng bị bỏ qua và ghi cảnh báo.

`link` – chuyển tab hoặc mở trang con:

```toml
[[item]]
type  = "link"
title = "Đến tab Công cụ"
tab   = "tools"                  # id của một [[tab]]; từ trang con thì đóng trang con rồi chuyển tab

[[item]]
type  = "link"
title = "Cài đặt nâng cao"
page  = "pages/advanced.toml"    # file trang con, tính từ thư mục configs

[[item]]
type  = "link"
title = "Nhập nhanh"
page  = "pages/quick.toml"
style = "dialog"                 # dialog: dưới 5 mục thì nhỏ gọn giữa màn hình, từ 5 mục thì full màn hình
script = 'echo "$ten"'            # chạy khi bấm Xác nhận
```

- Trang con là màn hình mới có nút quay lại ở thanh trên (và nút Back của máy); tiêu đề lấy từ `title` của item link.
  Mở trang con: trang mới trượt vào từ bên phải, trang bên dưới lùi nhẹ sang trái; đóng thì ngược lại (dialog vẫn trượt từ dưới lên).
- `style` (chỉ với `page`): `page` (mặc định) hoặc `dialog`. `dialog` mở trang dưới dạng hộp thoại; chế độ tự chọn **theo số mục hiển thị** (mục trong `group` tính riêng từng mục con, bản thân `group` không tính), chốt một lần lúc mở:
  - **Dưới 5 mục: dialog nhỏ gọn** ở giữa màn hình, có tiêu đề, các mục (cuộn nếu cao) và hai nút **Hủy** / **Xác nhận**. Chạm ra ngoài hoặc Back là Hủy.
  - **Từ 5 mục: full màn hình**, trượt từ dưới lên, thanh trên có nút đóng (X) ở góc trái, hai nút **Hủy** / **Xác nhận** cố định ở đáy. Không kéo thu gọn, không có dấu tích.
- Dialog có hai nút ở cuối: **Hủy** và **Xác nhận**.
  - Item trong dialog chỉ để truyền biến: đổi giá trị chỉ cập nhật biến, không chạy lệnh (`script`, `confirm` của item bị bỏ qua, nút "Chạy" của `input` ẩn).
  - **Xác nhận**: đóng dialog rồi chạy `script` của item link đã mở dialog, với các biến vừa chọn. `shell`, `timeout`, `confirm` của link áp dụng như button. Link không có `script` thì chỉ lưu biến. Nhiều link có thể trỏ cùng một file dialog: mỗi link chạy `script` / `shell` / `timeout` / `confirm` của chính nó (các link giống hệt nhau về bốn khóa này được coi là một).
  - **Hủy**, nút X hoặc Back của máy: đóng dialog và khôi phục biến về giá trị lúc mở.
- `button`, `link`, `url`, `subapp`, `webpage` và `html` không dùng được trong dialog (đã có Hủy / Xác nhận): bị bỏ qua kèm cảnh báo.
- `select` trong dialog không có Xác nhận riêng (dialog ngoài đã có): `multi = false` chạm mục là chọn luôn và đóng; `multi = true` đổi là ghi vào biến ngay, đóng hộp bằng chạm ra ngoài, Back hoặc nút Đóng (màn hình chọn toàn màn hình). Hủy của dialog ngoài khôi phục lại các giá trị này.
- `text` cũng có khóa `style` nhưng khác nghĩa: mức nhấn mạnh `normal` / `info` / `warning` / `error` (xem bảng type). Có style khác `normal` thì chỉ đổi màu nền của thẻ (info: màu chủ đạo, warning: hổ phách, error: đỏ), chữ giữ nguyên màu; giá trị lạ bị cảnh báo và dùng `normal`. Trong `group` chỉ tô riêng hàng đó. Hoạt động ở cả giao diện thường và kính; `icon` của `text` vẫn bị bỏ qua.
- Cùng một file trang con được nhiều link trỏ tới thì dùng `title` và `style` của link đầu tiên.
- File trang con viết như file trang thường (mục 4); trong đó có thể có link tới trang con khác.
- Có cả `tab` và `page` thì dùng `tab`. Thiếu cả hai: bỏ item. `tab` không tồn tại: ghi cảnh báo.
- Biến (`id`) của trang con dùng chung kho biến với các tab.

`url` – mở liên kết web ngay trong app:

```toml
[[item]]
type  = "url"
title = "Trang chủ"
desc  = "Mở ngay trong app"
icon  = "icons/bar_link.svg"
url   = "https://example.com"
```

- Bấm thẻ mở `url` bằng Custom Tabs (thư viện `androidx.browser`): trang web hiện ngay trên app, đóng thì quay về app. Máy không có trình duyệt hỗ trợ Custom Tabs thì mở bằng trình duyệt mặc định; không có trình duyệt nào thì hiện toast báo lỗi.
- `url` bắt buộc và chỉ nhận `http://` hoặc `https://` (phải có host). Thiếu hoặc sai thì bỏ item và ghi cảnh báo.
- Không lưu giá trị, không có `script`; có `id` cũng không thành biến. Bên phải thẻ là icon mở liên kết ngoài thay cho mũi tên của `link`.
- `visible` / `readonly` / `lock` áp dụng như các item khác. Không dùng được trong dialog (như `link`).

`webpage` và `html` – trang HTML chạy được lệnh shell:

```toml
# Bấm thẻ mở trang HTML toàn màn hình
[[item]]
type  = "webpage"
title = "Bảng điều khiển"
desc  = "Mở trang HTML"
icon  = "icons/info.svg"
file  = "pages/html/panel.html"     # tương đối: assets/configs (hoặc thư mục của app phụ); bắt đầu bằng "/": file ngoài APK
fullscreen = false                   # tùy chọn: true = mở sẵn toàn màn hình (Back hai lần để thoát toàn màn hình)

# Thẻ HTML hiện ngay trong trang
[[item]]
type   = "html"
title  = "Trạng thái"                # tùy chọn: có thì hiện tiêu đề phía trên thẻ
height = 160                          # tùy chọn (dp): cố định chiều cao; bỏ trống thì tự co theo nội dung
html   = '''
<h3>Máy</h3>
<pre data-sh="getprop ro.product.model" data-interval="5000"></pre>
'''
```

- Dùng `file` (đường dẫn tới file `.html`) hoặc `html` (nội dung viết thẳng trong TOML, nên dùng chuỗi `'''...'''`). Có cả hai thì dùng `file` và ghi cảnh báo; thiếu cả hai thì bỏ item. `webpage` bắt buộc `title` (hiện ở thanh trên của trang); `html` thì `title` tùy chọn. Nội dung `html` không bị thay `@khóa`.
- Là WebView với JavaScript, DOM storage và truy cập file luôn bật (không có tùy chọn tắt). Tài nguyên đi kèm (CSS, JS, ảnh, `fetch()` file cạnh trang) nạp được: trang chạy ở `https://app.local/`, thư mục `assets/configs` hoặc thư mục ngoài APK chứa file là gốc để tính đường dẫn tương đối. `html` viết trong TOML tính tương đối từ thư mục của file TOML (thư mục cấu hình). File HTML phải mã hóa UTF-8.
- Link `http` / `https` trỏ ra ngoài mở bằng Custom Tabs; scheme khác (`tel:`, `mailto:`...) mở bằng ứng dụng tương ứng. `alert()`, `confirm()`, `prompt()` hiện hộp thoại của hệ thống.
- Biến CSS theo giao diện sáng / tối của app: `--bg`, `--fg`, `--accent`; chữ mặc định của trang dùng `--fg` (trang `webpage` còn có nền `--bg`). Trang có CSS riêng thì ghi đè được.
- `webpage`: nút X ở thanh trên đóng trang; nút Back lùi lịch sử trang, hết lịch sử thì đóng (trừ khi `ToolScript.onBack` đã xử lý). Menu ba chấm ở thanh trên có mục **Toàn màn hình**: ẩn thanh trên và thanh điều hướng (giữ thanh trạng thái); thoát bằng bấm Back hai lần liên tiếp trong 2 giây (lần đầu hiện toast nhắc), trong lúc toàn màn hình Back không chuyển cho trang. `fullscreen = true` (mặc định `false`) mở trang sẵn ở chế độ toàn màn hình, lúc đó Back hai lần **đóng luôn trang** (vì thanh trên đã ẩn, không có menu để quay lại chế độ thường); chỉ dùng cho `webpage`, giá trị khác `true` / `false` thì cảnh báo và dùng `false`. `html`: không `height` thì thẻ đo chiều cao `body` và tự co giãn theo nội dung (trang đặt `height: 100%` cho `body` thì nên đặt `height` cho thẻ); có `height` thì cuộn bên trong thẻ.
- `shell` (tùy chọn, `live` / `full` / `banner` / `notice` / `snackbar` / `hidden`): chế độ hiển thị mặc định cho lệnh chạy bằng `ToolScript.run` và `data-run`. Thẻ `html` dùng đúng hệ thống của nút bấm thường (log live và toàn màn hình có nút Hủy, banner có tiến trình `@progress N`, thông báo, snackbar, lưu vào lịch sử log). Trang `webpage` mở Activity riêng nên hiển thị gọn hơn: `live` và `full` hiện hộp log chạy trực tiếp có nút Hủy (không có lịch sử log), `banner`, `notice`, `snackbar` hiện Toast lúc bắt đầu và lúc xong, `hidden` im lặng.
- Thẻ `html` không nhận focus (tránh lỗi gỡ WebView đang giữ focus khỏi trang), nên ô nhập liệu trong thẻ không bật được bàn phím: form nhập dùng `webpage`.
- `visible` / `readonly` / `lock` và `timeout` áp dụng như item khác. Không lưu giá trị, không dùng được trong dialog.

**Cầu nối `window.ToolScript`** (có sẵn trước script của trang):

| Hàm | Ý nghĩa |
|---|---|
| `await ToolScript.exec(lệnh, {timeout})` | Chạy lệnh bằng bộ chạy lệnh của app (root / ROM / adb / thường như nút bấm). Trả về `{code, output, ok, timedOut, canceled}`. `timeout` tính bằng giây; bỏ trống thì dùng `timeout` của item (nếu có), không thì không giới hạn. Promise có thuộc tính `.id` để hủy |
| `ToolScript.execStream(lệnh, onChunk, onDone, {timeout})` | Như `exec` nhưng `onChunk(text)` nhận từng đoạn đầu ra ngay khi lệnh in; `onDone(kết quả)` khi xong. Trả về `id` |
| `await ToolScript.run(lệnh, {shell, title, timeout})` | Chạy lệnh **và để app hiển thị** theo chế độ `shell` (`live`, `full`, `banner`, `notice`, `snackbar`, `hidden`; bỏ trống thì dùng `shell` của item, không có nữa thì `live`). `title` là tên hiện trên log / banner (mặc định `title` của item). Trả về `{code, output, ok, timedOut, canceled}` khi xong. Khác `exec` / `execStream`: các hàm đó chạy im lặng, kết quả tự hiển thị trong trang |
| `ToolScript.cancel(id)` | Dừng lệnh đang chạy (kill cả cây tiến trình); `exec` / `onDone` nhận `canceled: true` |
| `ToolScript.get(id)` / `ToolScript.set(id, giá trị)` / `ToolScript.vars()` | Đọc / ghi biến của item trong TOML (dùng chung kho biến với trang đã mở nó, ghi `id` có lưu thì được lưu); `vars()` trả về đối tượng chứa mọi biến |
| `ToolScript.onBack(fn)` | Đăng ký hàm xử lý nút Back của `webpage`; trả `true` là đã xử lý, không thì lùi lịch sử hoặc đóng trang |
| `ToolScript.close()` | Đóng trang `webpage` |

- Lệnh chạy với các biến hiện có (`$id` của item, `ROOT_MODE`...), giống `script` của button.
- Chỉ dùng được khi trang do app mở; không có hàm hiện log, banner hay thông báo (kết quả tự hiển thị trong trang).

**Thuộc tính HTML (không cần viết JS):**

```html
<button data-run="reboot" data-confirm="Khởi động lại?" data-out="#kq">Reboot</button>
<pre id="kq"></pre>
<pre data-sh="cat /proc/meminfo | head -3" data-interval="2000"></pre>
```

- `data-run="lệnh"`: bấm phần tử thì chạy lệnh. Thêm `data-confirm="câu hỏi"` để hỏi trước, `data-timeout="giây"`, `data-out="#bộ-chọn"` để đổ đầu ra vào phần tử đó (bằng `textContent`): đầu ra hiện **từng dòng ngay khi lệnh in** (xóa nội dung cũ khi bắt đầu), không phải đợi lệnh chạy xong. Khi lệnh đang chạy phần tử có lớp `ts-running`; xong phát sự kiện `ts-done` (`event.detail` là kết quả).
- `data-shell="live|full|banner|notice|snackbar|hidden"` (trên phần tử có `data-run`): chạy lệnh qua `ToolScript.run` để app hiển thị (log, banner...), kèm `data-title="tên"`. Không có `data-shell` mà item có khóa `shell` thì dùng `shell` của item; cả hai đều không có thì chạy im lặng và chỉ đổ đầu ra live vào `data-out`. Có `data-out` thì đầu ra cuối vẫn được ghi vào đó.
- `data-sh="lệnh"`: chạy lệnh khi phần tử xuất hiện và đổ đầu ra vào chính nó. `data-interval="ms"` lặp lại (bỏ qua khi trang ẩn, không chồng lượt); `data-timeout="giây"`. Phần tử thêm vào sau bằng JS cũng được nhận.

`select` với `multi = true` (mặc định) – chọn nhiều mục:

```toml
[[item]]
type      = "select"
multi     = true             # tùy chọn: true (mặc định) chọn nhiều, false chọn một
id        = "features"
title     = "Tính năng bật"
options   = ["Âm thanh|audio", "Mạng|net", "Màn hình|screen"]
default   = "audio\nnet"     # tùy chọn: các giá trị chọn sẵn, cách nhau bằng separator (kiểu cũ "audio,net" vẫn đọc được khi separator là xuống dòng)
columns   = 2                # tùy chọn: 1 (mặc định) hoặc 2 cột trong hộp thoại
separator = ","              # tùy chọn: dấu phân tách trong $id, mặc định là xuống dòng (mỗi giá trị một dòng)
script    = 'echo "Đã chọn: $features"'
```

- `options` khai báo như mục 7. Hàng hiện số mục đã chọn dạng `Đã chọn n` (không có thì "Chưa chọn"); bấm mở hộp thoại, mỗi mục là một thẻ bo góc không viền (chưa chọn: nền xám nhạt; đã chọn: nền và chữ màu chủ đạo), chữ bên trái, ô tích bên phải. Riêng khi `columns = 1` (mặc định) thì bỏ nền thẻ, chỉ còn chữ và ô tích, màu chữ giữ nguyên khi chọn; `columns = 2` giữ thẻ có nền.
- Hộp thoại có hai nút **Hủy** và **Xác nhận**. Chọn thoải mái, chỉ khi bấm Xác nhận mới lưu và chạy `script` một lần với `$id` mới; Hủy hoặc Back thì bỏ thay đổi. Bấm Xác nhận mà không đổi gì thì không chạy `script`.
- `$id` là các **giá trị** đã chọn nối bằng `separator` (mặc định **mỗi giá trị một dòng**), theo thứ tự khai báo trong `options`; chưa chọn gì thì rỗng. Ví dụ chọn 1, 2, 3, 4 thì `echo "$id"` in ra bốn dòng `1` `2` `3` `4`; banner hiện tối đa 8 dòng. Giá trị trong `options` không được chứa `separator` (có thì cảnh báo).
- `default` lấy các giá trị hợp lệ; không khai báo thì không chọn gì. File đã lưu có giá trị không còn trong `options` thì bị lọc bỏ.

`select` với `multi = false` – chọn một mục: hộp nhỏ (dưới 6 mục) chạm mục là lưu và chạy `script` luôn (chỉ khi giá trị đổi), không có nút, chạm ra ngoài hoặc Back để thoát; toàn màn hình (từ 6 mục) có Xác nhận:

```toml
[[item]]
type    = "select"
multi   = false
id      = "mode"
title   = "Chế độ"
options = ["Hiệu năng|performance", "Tiết kiệm|powersave"]
default = "performance"      # tùy chọn: mặc định là lựa chọn đầu
columns = 2                  # tùy chọn: 1 (mặc định) hoặc 2 cột trong hộp thoại
script  = 'echo "Đã chọn: $mode"'
```

- `options` khai báo như mục 7. Hàng hiện nhãn đang chọn kèm mũi tên lên/xuống; bấm mở hộp thoại, mỗi mục là một thẻ bo góc không viền (chưa chọn: nền xám nhạt; đã chọn: nền và chữ màu chủ đạo), chữ bên trái, nút tròn bên phải (chỉ chọn được một mục). Riêng khi `columns = 1` (mặc định) thì bỏ nền thẻ, chỉ còn chữ và nút tròn, dòng đã chọn đổi chữ sang màu chủ đạo, giống chế độ toàn màn hình; `columns = 2` giữ thẻ có nền.
- Hộp thoại có hai nút **Hủy** và **Xác nhận**. Chọn thoải mái, chỉ khi bấm Xác nhận mới lưu và chạy `script` một lần với `$id` mới; Hủy hoặc Back thì bỏ thay đổi. Bấm Xác nhận mà không đổi gì thì không chạy `script`.
- `$id` là **giá trị** của mục đã chọn. `default` không hợp lệ thì dùng lựa chọn đầu; file đã lưu có giá trị không còn trong `options` thì bị ghi đè bằng mặc định.

`select` – chế độ toàn màn hình:

- Có **từ 6 mục trở lên** trong `options` thì bấm hàng sẽ mở **toàn màn hình** thay cho hộp thoại nhỏ. Dưới 6 mục giữ hộp thoại như cũ. Ngưỡng cố định trong code (`FULLSCREEN_MIN_OPTIONS`, `ui/render/SelectScreen.kt`), không cấu hình trong TOML.
- Màn hình gồm tiêu đề, ô **Tìm kiếm**, danh sách (một cột, `columns` bị bỏ qua), rồi hai nút **Hủy** và **Xác nhận**. Mọi thành phần có lề ngoài hai bên 16dp, đệm trong thẻ như trên; danh sách nằm trong một thẻ bo góc, mỗi dòng bấm được trên toàn chiều ngang thẻ và không có hiệu ứng nhấn. Màn hình **trượt từ dưới lên** khi mở và trượt xuống khi đóng. Cách lưu và chạy `script` y hệt hộp thoại: chỉ khi bấm Xác nhận, chỉ khi có thay đổi. Hủy hoặc Back thì bỏ thay đổi.
- Nền: khi bật **Làm mờ nền** (Android 13+) màn hình có nền bán trong suốt, trang phía sau mờ và tối nhẹ, giống log toàn màn hình; tắt blur hoặc máy không hỗ trợ thì nền đặc. Cũng vậy với dialog sheet khi kéo lên full màn hình.
- Ô tìm lọc theo **nhãn**, không phân biệt hoa thường và dấu tiếng Việt (gõ `da lat` khớp `Đà Lạt`).
- `multi = true` có thêm ô **Chọn tất cả** phía trên danh sách. Ô này chỉ tác động lên các mục **đang hiện trong kết quả tìm** (chưa tìm gì thì là toàn bộ danh sách): chưa chọn hết thì chọn hết các mục đang hiện, đã chọn hết thì bỏ chọn các mục đang hiện. Mục nằm ngoài kết quả tìm **không bị đụng tới**, giữ nguyên trạng thái trước đó. Ô có ba trạng thái: trống, gạch ngang (chọn một phần), dấu tích (chọn hết). Góc phải trên cùng màn hình hiện khung bo góc không viền, nền màu chủ đạo nhạt `Đã chọn x/y` tính trên toàn bộ danh sách.
- `multi = false` bấm một dòng để chọn (nút tròn), dòng đã chọn đổi chữ sang màu chủ đạo, chưa lưu cho tới khi bấm Xác nhận (chế độ toàn màn hình). `multi = true` giữ nguyên màu chữ, chỉ đổi ô tích.

`applist` – chọn ứng dụng trên máy. Không khai báo `options`: danh sách app do lệnh `options-sh` in ra.

```toml
[[item]]
type    = "applist"
id      = "target_apps"
title   = "Ứng dụng áp dụng"
options-sh = "pm list packages -3"      # bắt buộc: lệnh in danh sách app, mỗi dòng một package
multi   = true                       # tùy chọn: true (mặc định) chọn nhiều / false chọn một
default = "com.android.chrome\ncom.google.android.youtube"   # tùy chọn: package chọn sẵn, cách nhau bằng separator
script  = 'echo "Đã chọn: $target_apps"'
```

Ví dụ `options-sh`:

```toml
options-sh = "pm list packages -d"                              # app đã tắt
options-sh = "pm list packages -s"                              # app hệ thống
options-sh = "pm list packages -u"                              # kể cả app đã gỡ nhưng còn dữ liệu
options-sh = "pm list packages -3 -i com.android.vending"       # app cài từ Play Store
options-sh = 'pm list packages --user $user_id'                 # dùng biến của item khác
options-sh = "pm list packages -3 | grep -v google"             # lọc bằng pipe
```

- `options-sh` (bắt buộc): lệnh shell in danh sách app. Thiếu `options-sh` thì item bị bỏ kèm cảnh báo; `get` cũ của applist đã đổi tên thành `options-sh` (còn `get` thì báo cảnh báo và bị bỏ qua). Lệnh chạy qua backend shell của app (có root thì chạy bằng root, nên dùng được mọi cờ của `pm`), **chạy lại mỗi lần mở danh sách** nên danh sách luôn mới, và dùng được biến của các item khác như `$user_id`. Khác với `get` của `switch` / `checkbox` / `progress` (chạy khi item hiện, thay giá trị đã lưu): ở `applist`, `get` chỉ tạo danh sách để chọn, còn `$id` vẫn là các package đã chọn và vẫn lưu như thường.
- Đầu ra của `options-sh`: mỗi dòng một package. Chấp nhận cả dạng của `pm list packages`: `package:com.x`, `package:/đường/dẫn.apk=com.x` (`-f`), kèm phần phụ như ` uid:1000` (`-U`). Dòng không ra tên package hợp lệ (chữ, số, `_`, `.`) bị bỏ qua; chính Tool Script và package trùng bị bỏ. stderr của lệnh bị bỏ, không lẫn vào danh sách.
- Lệnh thoát khác 0, chạy quá giờ (mặc định 20 giây, đổi bằng `timeout`) hoặc không có package nào thì hiện snackbar báo và không mở danh sách. Hàng bên ngoài không hiện chữ đang tải; "Đang tải danh sách…" chỉ hiện trong màn hình chọn.
- Có package thì màn hình chọn **mở ngay**: mỗi app là một dòng khung xương (dải sáng chạy ngang, kiểu Facebook); tên app đọc dần theo nhóm và thay đúng vị trí khung xương của nó, đọc xong thì sắp theo tên. Góc phải trên hiện "Đang tải danh sách…"; xong thì `multi = true` hiện "Đã chọn x/y", `multi = false` không hiện gì. Lúc đang tải, **Xác nhận** và **Chọn tất cả** mờ, ô tìm chỉ lọc các dòng đã đọc xong, **Hủy** dùng được và hủy việc tải.
- Tên và icon lấy từ PackageManager (kể cả app đã gỡ còn dữ liệu); PackageManager không thấy thì hiện tên package và không có icon. Danh sách sắp theo tên, không phân biệt hoa thường.
- `multi`: `true` (mặc định) chọn nhiều, `$id` là các package nối bằng `separator` (mặc định mỗi package một dòng), theo thứ tự danh sách app; `false` chọn một, `$id` là một package, chưa chọn thì rỗng. Giá trị khác `true` / `false` bị báo cảnh báo và dùng `true`.
- Hàng hiện `Đã chọn N` (`multi = true`) hoặc tên app đang chọn (`multi = false`; app đã gỡ thì hiện package). Bấm hàng mở **toàn màn hình** (không có hộp thoại nhỏ, `columns` không dùng): mỗi dòng có icon, tên app và package name; ô tìm lọc theo tên (không phân biệt hoa thường và dấu) hoặc package; `multi = true` có ô **Chọn tất cả** như `select` với `multi = true`.
- Cách lưu và chạy `script` y hệt `select` toàn màn hình: chỉ khi bấm **Xác nhận**, chỉ khi có thay đổi; Hủy hoặc Back thì bỏ thay đổi. Lưu vào `files/state` theo id như các type khác.
`file` / `folder` – ô đường dẫn và trình quản lý tệp. Cần `id`.

```toml
[[item]]
type   = "file"
id     = "firmware"
title  = "Chọn tệp"
ext    = "zip,apk"
start  = "/sdcard/Download"
confirm = "Chạy với tệp đã chọn?"
script = 'unzip -l "$firmware"'
```

- Thẻ có ô văn bản (gõ tay được, chỉ lưu giá trị) và **một nút** ở cuối ô để mở trình quản lý tệp toàn màn hình. Không có nút Chạy.
- Trình quản lý duyệt bằng `ls` qua backend shell, nên có root thì xem được cả `/`; đường dẫn trả về là đường dẫn thật. Mở ở thư mục chứa mục đang lưu, chưa có thì ở `start` (mặc định `/sdcard`). Có ô tìm, dòng `..` để lên thư mục cha, thư mục xếp trước tệp. Thanh cuộn ở mép phải hiện khi cuộn và kéo được (dải 24dp sát mép phải). Đường dẫn thư mục đang mở hiện dưới tiêu đề (không hiện `desc`); đường dẫn dạng breadcrumb, bấm một đoạn để về đúng thư mục đó (bấm `/` để về thư mục gốc). Nút Back lùi từng cấp lên thư mục cha; tới thư mục `start` (hoặc `/`) thì đóng màn hình chọn. Thư mục không đọc được (thường do chưa có root) thì báo kèm gợi ý, vẫn bấm `..` hoặc Back để lùi lại.
- `file`: bấm thư mục để mở, bấm tệp để chọn. `ext = "zip,apk"` chỉ hiện tệp đúng đuôi (thư mục luôn hiện). `folder`: bấm thư mục để mở, ô chọn ở cuối dòng để chọn thư mục đó; không chọn gì mà bấm nút dưới ("Chọn thư mục này") thì lấy thư mục đang mở.
- Ở thư mục gốc `/` (không có `..`), dòng đầu hiện thư mục cuối cùng đã mở trước khi vào `/` để quay về nhanh, kể cả khi `/` không liệt kê được.
- Nếu `/` trống hoặc không đọc được (thường do chưa có root), màn hình hiện lối vào nhanh `/sdcard` và thư mục dữ liệu của app (`/data/user/0/<package>`).
- `folder`: nhấn giữ một thư mục để chọn hoặc bỏ chọn nó (không mở); chạm thường vẫn mở thư mục.
- Ô "Đã chọn n" ở góc trên bên phải: chạm có nền nhấn, nhấn giữ thì máy rung ngắn và bỏ chọn tất cả (kể cả mục ở thư mục khác). Đường dẫn trên đầu viết `root / sdcard / Download` (gốc là `root`).
- `multi`: mặc định `false` (chọn một). `true` thì chọn nhiều (cả ở nhiều thư mục khác nhau), `$id` là các đường dẫn nối bằng `separator` (mặc định xuống dòng).
- Chọn xong và bấm **Xác nhận** thì chạy `script` luôn với `$id` là đường dẫn đã chọn; có `confirm` thì hỏi xác nhận trước khi chạy. Trong trang dialog chỉ truyền biến, không chạy lệnh.
- Package trong `default` hoặc trong file đã lưu mà không còn trong danh sách của `get` vẫn giữ trong `$id` cho tới lần xác nhận kế tiếp (lúc đó bị bỏ).
- Tương thích Android: `targetSdk = 28` nên không bị lọc tầm nhìn package (Android 11+), không cần quyền `QUERY_ALL_PACKAGES` để lấy tên và icon. Nếu sau này nâng `targetSdk` lên 30 trở lên thì phải khai báo quyền này (hoặc `<queries>`), nếu không tên và icon của nhiều app sẽ không đọc được.

`checkbox`, `radio`, `dropdown`, `progress` – ghi chú:

- `checkbox` dùng đúng quy tắc của `switch`: `get` in `1`/`true`/`on` là bật, `script` chạy khi đổi trạng thái (`$id` = `1` bật / `0` tắt), chỉ đổi khi lệnh thành công. Bấm cả hàng cũng đổi.
- `radio` khai báo `options` như mục 7, nhãn hiện trên giao diện, giá trị truyền qua `$id`.
- `dropdown` khai báo `options` như mục 7. Bên phải hàng hiện nhãn đang chọn kèm mũi tên lên/xuống; bấm vào thì menu thả xuống ngay dưới hàng, căn mép phải (thiếu chỗ phía dưới thì lật lên trên, danh sách dài thì cuộn được). Mục đang chọn nổi nền màu chủ đạo và có dấu tích bên phải. Chọn xong đóng menu và chạy `script`.
- `progress` cần `id`. `get` in ra một số trong khoảng `min`..`max` (mặc định 0..100), chỉ đọc khi item xuất hiện. Giá trị nằm ngoài khoảng được cắt về mép. Không có `get` thì dùng `default` (mặc định `min`).

```toml
[[item]]
type  = "checkbox"
id    = "auto_clean"
title = "Tự dọn dẹp"
script = "echo $auto_clean > /sys/xxx"

[[item]]
type    = "radio"
id      = "profile"
title   = "Chế độ"
script  = "echo $profile > /sys/yyy"
options = ["Cân bằng|balanced", "Hiệu năng|performance"]

[[item]]
type  = "progress"
id    = "battery"
title = "Pin"
get   = "cat /sys/class/power_supply/battery/capacity"
```

### Id dành riêng `app_language` (chọn ngôn ngữ app)

Item `radio`, `dropdown` hoặc `select` (`multi = false`) có `id = "app_language"` được gắn thẳng vào ngôn ngữ app (không còn mục chọn ngôn ngữ trong dialog Cài đặt):

```toml
[[item]]
type    = "radio"            # hoặc dropdown / select (multi = false)
id      = "app_language"
title   = "Ngôn ngữ"
options = ["Hệ thống|system", "English|en", "Tiếng Việt|vi"]
```

- Giá trị option chỉ nhận `system`, `en`, `vi`; giá trị khác bị bỏ kèm cảnh báo. Có thể chỉ liệt kê một vài ngôn ngữ.
- Chọn xong ngôn ngữ đổi ngay, không nạp lại TOML; `script`, `shell`, `confirm` bị bỏ qua (không chạy lệnh).
- Không lưu vào `files/state`; giá trị luôn là ngôn ngữ app đang dùng. Nhiều item cùng id (ở các trang khác nhau) dùng chung một trạng thái.
- Type khác dùng id này bị báo là id dành riêng và bỏ qua.

## 8. Biến và điều kiện

- Giá trị của item có `id` dùng trong lệnh dưới dạng `$id`.
- Trong điều kiện (`visible`, `readonly`, `lock`) viết tên biến không có `$`:
  `game_mode == 1`, `ROOT_MODE != root`.
- Toán tử: `==`, `!=`, `&&`, `||`. Hằng số: `1` (đúng), `0` (sai).
- Biến dựng sẵn: `SDK`, `ABI`, `ARCH`, `ROOT_MODE`, `DARK_MODE`.
- `DARK_MODE` chỉ nhận `true` (đang dùng giao diện tối) hoặc `false` (sáng); đã tính cả chế độ "theo hệ thống" và Màu động, tự đổi khi người dùng đổi chủ đề hoặc hệ thống chuyển sáng / tối. Dùng được trong điều kiện (`DARK_MODE == true`, hoặc chỉ `DARK_MODE`) và trong lệnh (`$DARK_MODE`). Không có trong `init.sh`, `env.sh`, `[app] env`, `lang-sh`.

## 9. Ẩn, mờ, khóa item (visible / readonly / lock)

Ba khóa độc lập, dùng được cho item và `[[group]]`. Mỗi khóa là một điều kiện (mục 8):

| Khóa | Điều kiện đúng thì | Bấm vào |
|---|---|---|
| `visible` | Item hiện; sai thì ẩn hẳn, các item dưới dồn lên | Bình thường |
| `readonly` | Item mờ (alpha) | Không phản ứng |
| `lock` | Item vẫn hiện bình thường | Hiện snackbar lý do, không chạy lệnh |

- `lock = "điều kiện|lý do"`: lý do (tùy chọn) nằm sau dấu `|` đơn cuối cùng (không tính `||`), được thay `@khóa` để dịch, và không được chứa `|`. Không có lý do thì hiện câu mặc định ("Mục này đang bị khóa" / "This item is locked").
- `readonly` và `lock` cùng đúng thì `readonly` thắng (mờ, không hiện snackbar).
- `[[group]]` có `readonly` thì mọi item con mờ; có `lock` thì bấm vào item con nào cũng hiện lý do (lý do của item con ưu tiên hơn); có `visible` sai thì ẩn cả group.

### Bản shell (`visible-sh`, `readonly-sh`, `lock-sh`)

Mỗi khóa có bản `-sh`: chạy một lệnh shell và đọc **stdout** dòng đầu tiên:

| Lệnh in ra | Ý nghĩa |
|---|---|
| `0` hoặc rỗng | Điều kiện sai |
| `1` | Điều kiện đúng |
| `1\|lý do` | Điều kiện đúng kèm lý do (dùng cho `lock-sh`, hiện trong snackbar) |

- Lệnh chạy khi item xuất hiện và chạy lại mỗi khi một biến đổi (đợi khoảng 0,3 giây để gõ chữ không chạy từng phím). Biến dùng được dưới dạng `$id`, giới hạn 5 giây mỗi lần chạy.
- Lệnh lỗi hoặc hết giờ thì coi như không ẩn, không mờ, không khóa.
- Có cả bản tĩnh và bản `-sh` thì `visible` phải đúng cả hai; `readonly` / `lock` chỉ cần một trong hai đúng.

Ví dụ:

```toml
# Chỉ dùng được khi có root, ngược lại hiện mờ
readonly = "ROOT_MODE != root"

# Ẩn nếu không phải root hoặc ROM
visible = "ROOT_MODE == root || ROOT_MODE == system"

# Bấm thì hiện lý do, không chạy lệnh
lock = "game_mode != 1|Bật Chế độ game trước"

# Khóa theo kết quả lệnh shell
lock-sh = 'test -f /sys/xxx && echo 0 || echo "1|Máy không hỗ trợ"'
```

### 9.1 Làm mới (refresh)

`get` chỉ chạy một lần khi item xuất hiện. Khóa `refresh` (mọi item đều dùng được) bắt app đọc lại sau khi item đổi trạng thái. Chỉ có tác dụng trong **trang chứa item** (file `pages/*.toml` đó):

| `refresh` | Làm mới |
|---|---|
| `true` | Mọi item của trang này |
| `"id1,id2"` | Chỉ các item có `id` đó trong trang này |

- Làm mới là đọc lại `get` và chạy lại các lệnh `visible-sh`, `readonly-sh`, `lock-sh`, `title-sh`, `desc-sh` của các item đó; item không có `get` thì giữ nguyên giá trị.
- Chạy ngầm, sau khi `script` của chính item xong **thành công** (lệnh lỗi hoặc hết giờ thì không làm mới). Với `switch` / `checkbox`, bật hay tắt đều làm mới.
- Item không có `script` (chỉ lưu giá trị) thì làm mới ngay sau khi đổi giá trị. Trang dialog (item chỉ đổi biến) không làm mới.
- `id` không có trong cùng trang (kể cả `id` của trang khác) thì báo cảnh báo khi đọc config và bỏ qua.

```toml
[[item]]
type    = "switch"
id      = "wifi"
title   = "Wi-Fi"
script  = 'svc wifi $([ "$wifi" = 1 ] && echo enable || echo disable)'
refresh = "hotspot"          # đổi xong thì hotspot (cùng trang) đọc lại get
```

### 9.2 Tiêu đề và mô tả động (`title-sh`, `desc-sh`)

Dùng cho mọi type (kể cả `[[group]]`). Lệnh chạy khi item hiện, và chạy lại khi biến đổi hoặc khi `refresh` nhắm tới item.

| Khóa | Lấy từ stdout |
|---|---|
| `title-sh` | Dòng không rỗng đầu tiên |
| `desc-sh` | Cả đầu ra (nhiều dòng được), cắt khoảng trắng đầu cuối |

- Chưa chạy xong, lệnh lỗi, hết giờ hoặc in ra rỗng thì dùng `title` / `desc` khai báo sẵn.
- Có `title-sh` thì không bắt buộc `title`; `text` có `desc-sh` thì không bắt buộc `desc`.
- Dùng được biến `$id` như các lệnh `-sh` khác.

```toml
[[item]]
type     = "text"
title    = "Pin"
desc     = "Đang đọc..."
desc-sh  = 'dumpsys battery | grep level'
```

## 10. Chế độ hiển thị khi chạy (shell)

Áp dụng cho mọi item có chạy lệnh: `button`, `switch`, `checkbox`, `input`, `select`, `radio`, `dropdown`, `slider`.

| `shell` | Hành vi |
|---|---|
| `live` (mặc định) | Bảng log mở ngay khi bắt đầu chạy và hiện từng dòng ngay khi lệnh in ra (tự cuộn xuống). Bố cục giống `full`: hàng tiêu đề có nút **Toàn màn hình**, nhãn trạng thái (Đang chạy / Lỗi / Hết thời gian chờ / Đã hủy) và thanh tiến trình chỉ hiện khi đang chạy hoặc lỗi, khung log chỉ chứa phần lệnh in ra (nhấn giữ để chọn và sao chép), hàng nút dưới cùng gồm **Chia sẻ** và Hủy / Thoát như bảng bên dưới |
| `full` | Như `live` nhưng log mở **toàn màn hình** ngay khi bắt đầu chạy, bố cục giống màn hình lỗi: nút **Thu nhỏ** (về bảng log thường) ở hàng tiêu đề, khung log nhấn giữ để chọn và sao chép chữ, hàng nút dưới cùng gồm **Chia sẻ** và nút cuối đổi theo trạng thái: đang chạy là **Hủy** (vàng, chỉ dừng lệnh, log vẫn mở và chốt phần đã in, nhãn "Đã hủy"), xong không lỗi hoặc đã hủy là **Thoát** (xanh dương), lỗi là **Thoát: <mã thoát>** (đỏ nhạt; hết giờ thì "Thoát: hết giờ"; mọi lệnh trong script đều được bắt mã thoát, lệnh nào khác 0 cũng tính là lỗi và các mã hiện cách nhau dấu phẩy, ví dụ "Thoát: 1, 2"; lệnh trong điều kiện `if` / `&&` / `||` không tính). Màn hình này không hiện nhãn "Xong" và mã thoát; thanh tiến trình chỉ hiện lúc đang chạy. Back của máy đóng log nhưng lệnh vẫn chạy tiếp |
| `hidden` | Chạy ẩn, không hiện gì |
| `banner` | Banner trong app. Khi lệnh bắt đầu chạy, banner hiện ngay dòng "Đang chạy script…" kèm thanh chạy vô hạn; lệnh xong thì banner đổi sang kết quả và thanh đếm ngược 5 giây. Thành công có in ra thì hiện đúng phần in ra (stdout, tối đa 300 ký tự), không in gì thì hiện "<title>: hoàn tất". Lỗi hoặc hết thời gian chờ thì banner nền đỏ nhạt, dòng đầu là mã lỗi, kèm phần lệnh in ra (stdout và stderr, tối đa 300 ký tự) |
| `notice` | Chạy như `banner` (banner "Đang chạy script…" khi đang chạy), xong thì banner ẩn đi và gửi thông báo hệ thống của Android với nội dung như quy tắc của `banner` (chỉ xin quyền thông báo khi dùng tới, Android 13+; chưa có quyền hoặc bị từ chối thì hiện banner lỗi "Không có quyền thông báo" thay cho thông báo) |
| `snackbar` | Chạy ẩn, xong thì hiện **Snackbar có sẵn của Miuix** ở đáy màn hình (trên thanh tab nếu có) với đầu ra của lệnh (cùng quy tắc nội dung như `banner`: không in gì thì hiện "tên: hoàn tất", lỗi thì dòng mã lỗi kèm phần in ra). Có nút đóng, vuốt ngang cũng đóng; thành công tự ẩn sau 4 giây, lỗi sau 10 giây. Không tối nền, không khóa item, không có trạng thái "đang chạy". |

Mỗi lượt chạy `banner` / `notice` có **một banner riêng**; nhiều banner xếp chồng từ trên xuống ở đầu màn hình, nền màu đậm hơn thẻ để không trùng màu thẻ, không tối màn hình. Item bị khóa (mờ, không bấm được) cho tới khi banner của nó **biến mất**: lệnh chạy xong, rồi hết đếm ngược 5 giây (hoặc bấm Ẩn / Hủy, vuốt) mới mở khóa. Các item banner / notice khác vẫn bấm được và chạy cùng lúc, kể cả khi dùng root (mỗi lệnh chạy song song trên một shell root riêng khi đã có lệnh khác đang chạy). Banner có nút **Hủy** khi đang chạy (dừng lệnh, mở khóa item ngay) và nút **Ẩn** khi đã xong; vuốt banner sang trái hoặc phải cũng làm đúng việc đó (đang chạy thì hủy, đã xong thì ẩn).

Bảng log `live` có nút **Toàn màn hình** để mở rộng giữa chừng, `full` có nút **Thu nhỏ** để quay lại; hai bảng dùng chung bố cục và hành vi nút. Hủy lệnh (nút Hủy của log `live` / `full`, nút Hủy hoặc vuốt banner) chạy `killtree`: giết cả shell chạy lệnh lẫn mọi tiến trình con cháu của nó, với backend thường và cả backend root (su, `killtree` chạy bằng shell root riêng). Cách hoạt động: mọi lệnh được đặt sẵn `shell_progres` = PID của shell chạy lệnh và in dòng `@pid N` đầu tiên (app giữ lại, không hiện trong log, không nằm trong kết quả); khi hủy app chạy `shell_progres=N killtree`. Script cũng tự gọi `killtree` được để dừng cả lệnh đang chạy. Hết giờ (`timeout`) cũng chạy `killtree` như khi hủy, rồi báo hết giờ với phần đã in ra. Dòng của **stderr** (`>&2`) hiện màu đỏ, stdout màu thường; stdout và stderr hiện đúng thứ tự đến ngay khi lệnh in ra (không còn dồn stderr xuống cuối), nút Chia sẻ gửi đúng văn bản đang hiện. Dòng `@progress N` không hiện trong log. Khi lệnh còn đang chạy, bảng log `live` không đóng khi chạm ra ngoài (và Back tạm thời cũng không đóng), chỉ đóng bằng nút Hủy rồi Thoát; lệnh xong thì chạm ra ngoài hoặc Back đóng như cũ.

**Ẩn log (chạy nền):** log `live` / `full` đang chạy có nút **Ẩn** (mũi tên xuống) ở hàng tiêu đề, bên trái nút Toàn màn hình. Bấm Ẩn thì màn hình log đóng nhưng lệnh **vẫn chạy**, để chạy tính năng khác (có thể ẩn nhiều tính năng cùng lúc). Từ lúc ẩn, mọi dòng log gửi lên **thông báo Android**: tiêu đề là tên tính năng, nội dung là phần log mới nhất (mở rộng thông báo để xem nhiều dòng hơn), kèm trạng thái (Đang chạy / Xong / Lỗi (mã N) / Hết thời gian chờ / Đã hủy) và thanh tiến trình (đúng % nếu lệnh in `@progress N`). Chạm vào thông báo thì mở lại đúng màn hình log đó (toàn màn hình hay bảng thường tùy lúc ẩn). Thông báo của lệnh đang chạy không vuốt bỏ được; khi xong thì thông báo chốt kết quả và vuốt bỏ được. Giữ tối đa 12 log đã ẩn (bỏ cái đã xong cũ nhất). Android 13+: bấm Ẩn lần đầu sẽ xin quyền thông báo; từ chối thì lệnh vẫn chạy nhưng không có thông báo để mở lại. Lưu ý: lệnh chạy nền khi app còn sống (ra màn hình chính, mở app khác đều được); thoát hẳn ứng dụng thì tiến trình app dừng, thông báo của lệnh đang chạy không được chốt mà tự gỡ sau tối đa 2 phút (lệnh chạy nền bằng root để chạy tiếp, app không dừng chúng).

Thanh tiến trình (`live` và `full`): khi đang chạy, thanh nằm dưới nhãn trạng thái. Lệnh in dòng `@progress N` (0-100) thì thanh hiện đúng N% (số % hiện bên phải nhãn) và dòng đó không xuất hiện trong log; chưa in thì thanh chạy vô định. Lệnh xong không lỗi thì thanh đầy; lỗi hoặc hết giờ thì giữ mức cuối (không có `@progress` thì ẩn thanh).

Quy tắc chung: ở chế độ `hidden`, nếu lệnh lỗi thì hiện **toast** báo lỗi.

## 11. Khởi động và xử lý lỗi

- Trước khi chạy script, app chép các thư mục cần thiết của assets ra `no_backup` (xem "Chép assets và lệnh dựng sẵn"), rồi tạo `env.sh`.
- Script khởi động `assets/scripts/init.sh` báo tiến trình bằng dòng `@progress N` (0-100), đồng thời cài busybox (`$BIN_DIR/busybox`); không cài được thì thoát mã khác 0 (app vẫn vào, có banner cảnh báo).
- Script lỗi: vẫn vào app, hiện banner cảnh báo, xem lỗi trong Trung tâm lỗi.
- TOML parse lỗi: hiện file, dòng, mô tả lỗi.
- Thiếu trường bắt buộc hoặc `type` lạ: bỏ qua mục đó và ghi cảnh báo.
- Cảnh báo cấu hình hiện thành banner ở đầu danh sách của **trang có lỗi** (tab hoặc trang con), cuộn cùng nội dung; trang không có cảnh báo thì không hiện. Bấm Xem để đọc danh sách của trang đó, Ẩn để ẩn banner. Trang bị lỗi cú pháp TOML chỉ hiện thẻ lỗi, không kèm banner. Banner chung phía trên chỉ còn cho lỗi toàn app: script khởi động lỗi hoặc cảnh báo của `main.toml`.
- Lỗi không lưu ra file, chỉ giữ trong bộ nhớ của phiên chạy.
- **Demo crash**: để thử màn hình lỗi, đặt `script` của một `button` là một trong hai lệnh dựng sẵn dưới đây (nên kèm `confirm` vì app thoát thật):
  - `@crash`: ném lỗi trên luồng chính.
  - `@crash-thread`: ném lỗi trong luồng nền.
  Cả hai hiện Trung tâm lỗi "Ứng dụng bị lỗi" với stack trace rồi kill tiến trình. Mẫu có sẵn ở nhóm "Crash app" của `pages/crash.toml` (tab Lỗi code).
- **Demo lỗi cấu hình**: tab Trang hỏng (`pages/broken.toml`) có các link tới trang con cố ý sai trong `pages/broken/`, tiêu biểu:
  - `pages/broken/syntax.toml`: sai cú pháp TOML, trang hiện thẻ "Không đọc được trang này" kèm file và dòng lỗi.
  - `pages/broken/fields.toml`: đúng cú pháp nhưng khai báo sai trường; mục thiếu trường bắt buộc bị bỏ qua, giá trị sai dùng mặc định, mỗi lỗi là một dòng trong "Cảnh báo cấu hình".
  Cảnh báo chỉ hiện trong chính trang có lỗi, nên các trang khác không bị ảnh hưởng; xóa tab `broken`, `pages/broken.toml` và thư mục `pages/broken` để bỏ demo.

## 11.1 Tìm kiếm trong app

Nút kính lúp tròn nằm cùng hàng với tiêu đề **Menu** (ngăn kéo icon 3 gạch) mở trang **Tìm kiếm** toàn màn hình. Không cần khai báo gì trong TOML: chỉ mục tự dựng từ cấu hình của app đang mở mỗi lần mở trang.

- **Phạm vi:** mọi item của các tab, các trang con mở bằng `link` + `page` (kể cả lồng nhiều tầng) và item trong `group`. Bỏ item đang ẩn (`visible` / `visible-sh`), item `text`, `html`, item không có tên, và nội dung của link dạng dialog. App phụ chỉ tìm trong chính nó.
- **So khớp:** theo `title` (đã áp `title-sh`), `desc`, `id` và đường dẫn "Tab › Group"; không phân biệt hoa thường và dấu tiếng Việt; có nhiều từ thì mỗi từ phải khớp ở đâu đó. Xếp hạng: tên bắt đầu bằng truy vấn, từ trong tên bắt đầu bằng từ khóa, tên chứa, id, đường dẫn, mô tả. Tối đa 40 kết quả, vừa gõ vừa hiện, phần trùng ở tên in đậm.
- **Lịch sử:** ô tìm trống thì hiện tối đa 8 từ khóa gần nhất (lưu khi chạm một kết quả, còn sau khi khởi động lại; mỗi app một danh sách); chạm để tìm lại, X để xóa từng từ, "Xóa lịch sử" để xóa hết.
- **Chạm kết quả:** đóng trang, chuyển tab hoặc mở chuỗi trang con chứa mục, cuộn tới mục (group thì cuộn tới group) và nháy sáng mục đó.

## 12. Để lại sau

Lộ trình thành phần Miuix (xếp từ dễ đến khó, mức 1 đã xong) nằm trong `README.md`, mục "Lộ trình thành phần Miuix".

- Reload nóng (nạp lại khi file đổi) và nạp `main.toml` từ thư mục ngoài.
- Backend ROM: danh sách lệnh cho phép.
