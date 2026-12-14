# Giữ metadata cho kotlinx.serialization (model TOML)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.tool.script.config.** {
    *** Companion;
}
-keepclasseswithmembers class com.tool.script.config.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Cầu nối JavaScript của type webpage / html: WebView gọi các hàm này theo tên nên không được đổi tên hoặc gỡ
-keepclassmembers class com.tool.script.ui.html.HtmlBridge {
    @android.webkit.JavascriptInterface <methods>;
}
