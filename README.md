# Tool-Script

Ứng dụng Android nạp giao diện từ file TOML, dùng thư viện [Miuix](https://github.com/compose-miuix-ui/miuix) (Mới nhất).

## Build tự động (GitHub Actions)

- Workflow: `.github/workflows/build.yml`, chạy khi push lên `main`, khi có pull request, hoặc chạy tay (Actions > Build APK > Run workflow).
- Kết quả: APK release (`ToolScript-release.apk`) đăng lên mục Releases, tag `latest`, mỗi lần build trên main ghi đè bản cũ. Pull request chỉ build kiểm tra, không đăng.
- Lần chạy đầu cũng là lần build thử đầu tiên: nếu lỗi, xem log của bước "Build release APK".

## Bản chính thức (APK release)

Mỗi lần push lên `main` (hoặc chạy tay workflow), GitHub Actions dựng APK release và đăng vào Release `latest`:

- `ToolScript-release.apk`: bản chính thức, đã bật R8 (`isMinifyEnabled = true`). Workflow không dựng bản debug.

Pull request chỉ build, không đăng.

**Chữ ký hiện tại: khóa beta (tạm thời)**

APK release ký bằng khóa beta `app/beta.jks` (alias `beta`, mật khẩu `android`), khai báo trong `app/build.gradle.kts`. File này commit trong repo và mật khẩu công khai, nên **không bảo mật**: ai cũng ký được app giả mạo cùng chữ ký (buildType `debug` trong Gradle cũng dùng khóa này). Ưu điểm là mọi build cùng chữ ký, cài đè / cập nhật lên nhau được, không cần cấu hình secret.

Khi có khóa thật, thay thông tin trong `signingConfigs` (hoặc thêm một signingConfig mới cho `release`). Đổi chữ ký thì người đã cài bản ký bằng khóa beta phải gỡ app rồi cài lại. Khóa thật không được commit vào repo.

> Bản release bật R8 nhưng `proguard-rules.pro` mới chỉ có luật cho model TOML. Nếu build release báo thiếu class hoặc app lỗi do bị rút gọn, thêm luật `-keep` tương ứng hoặc tạm đặt `isMinifyEnabled = false`.

## Tài liệu

- `docs/schema.md`: schema TOML (bản v0.6), nguồn sự thật cho parser và renderer.
- `docs/documents-provider.md`: cho trình quản lý tệp (MT Manager) truy cập thư mục home.
- `CHANGELOG.md`: nhật ký phiên bản. Mỗi cập nhật hoặc sửa lỗi ghi vào mục trên cùng; workflow ghép vào mô tả release và app hiện trong phần Nhật ký khi có bản mới.

## Cấu trúc

```
.github/workflows/build.yml   # dựng + đăng APK release
docs/schema.md                 # schema TOML
app/                           # beta.jks, proguard-rules.pro, build.gradle.kts
└─ src/main/
   ├─ assets/
   │  ├─ configs/            # main.toml, pages/*.toml, icons/ (mẫu); đọc thẳng từ assets, không chép
   │  ├─ scripts/            # init.sh (khởi động, cài busybox), env.sh (biến dùng chung): chép ra no_backup/scripts
   │  ├─ bin/                # glog, slog, killtree: chép ra $HOME/bin ($BIN_DIR, trong PATH)
   │  └─ lib/<abi>/libbusybox.so  # chép ra $HOME/lib, init.sh cài thành $BIN_DIR/busybox
   ├─ kotlin/com/tool/script/
   │  ├─ App.kt, MainActivity.kt
   │  ├─ boot/               # splash + máy trạng thái khởi động
   │  ├─ config/             # model + parser TOML
   │  ├─ executor/           # su -> ROM -> adb -> thường
   │  ├─ provider/           # DocumentsProvider: cho trình quản lý tệp xem / sửa $HOME
   │  ├─ state/              # kho biến, visible / readonly / lock
   │  ├─ crash/              # CrashActivity (tiến trình :crash, không ghi log ra file)
   │  ├─ ui/{theme,main,render,feedback}
   │  └─ util/
   └─ res/                # drawable (ic_logo, ic_logo_fg, ic_notification...), mipmap-anydpi*, values, values-night
```
