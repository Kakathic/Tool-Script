package com.tool.script.ui.html

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.browser.customtabs.CustomTabsIntent
import com.tool.script.R
import com.tool.script.executor.ExecResult
import com.tool.script.config.ShellMode
import com.tool.script.executor.ShellExecutor
import com.tool.script.state.VariableStore
import com.tool.script.util.ShellText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

// WebView dùng chung cho type `webpage` (HtmlActivity) và `html` (thẻ nhúng trong trang): JS luôn bật, có cầu nối `ToolScript` chạy shell.

/** Tên miền ảo của trang: `https://app.local/a/configs/...` đọc `assets/configs`, `https://app.local/f/<đường dẫn tuyệt đối>` đọc file ngoài APK. */
private const val HTML_HOST = "app.local"

/** Nguồn nội dung: [file] là đường dẫn đã nối thư mục cấu hình; [text] là HTML viết trực tiếp trong TOML, [base] là thư mục cấu hình để nạp CSS / JS / ảnh đi kèm. */
class HtmlSource(val file: String?, val text: String?, val base: String)

/** Màu giao diện (ARGB) truyền vào trang thành biến CSS `--bg`, `--fg`, `--accent`. */
class HtmlTheme(val bg: Int, val fg: Int, val accent: Int)

/** Ngữ cảnh chạy lệnh của trang HTML: cùng bộ chạy lệnh và kho biến với trang TOML đã mở nó. [store] null = không đọc / ghi được biến. */
class HtmlContext(
    val executor: ShellExecutor,
    val store: VariableStore?,
    val timeoutSec: Int?,
    val source: HtmlSource,
    val title: String,
    val fullscreen: Boolean = false,
    /** Chế độ hiển thị mặc định của `ToolScript.run` / `data-run` (khóa `shell` của item); rỗng = không khai báo. */
    val defaultShell: String = "",
)

/** Yêu cầu chạy lệnh có hiển thị của app (`ToolScript.run`, `data-shell`): bên mở trang hiển thị theo [mode] rồi gọi [done] khi xong. */
class HtmlRun(val command: String, val mode: ShellMode, val title: String, val timeoutSec: Int?, val done: (ExecResult) -> Unit)

/** `live`, `full`, `banner`, `notice`, `snackbar`, `hidden` (không phân biệt hoa thường); giá trị khác dùng `live`. */
fun htmlShellMode(raw: String): ShellMode = ShellMode.values().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: ShellMode.Live

/** Giữ ngữ cảnh của các trang `webpage` đang mở (HtmlActivity lấy theo khóa, vì Intent không chở được đối tượng). Chỉ giữ vài bản gần nhất. */
object HtmlContexts {
    private const val MAX = 8
    private var counter = 0
    private val map = ConcurrentHashMap<String, HtmlContext>()
    private val order = ArrayDeque<String>()

    @Synchronized
    fun put(ctx: HtmlContext): String {
        val key = "h" + (++counter)
        map[key] = ctx
        order.addLast(key)
        while (order.size > MAX) map.remove(order.removeFirst())
        return key
    }

    fun get(key: String?): HtmlContext? = key?.let { map[it] }
}

private fun encodePath(path: String): String = Uri.encode(path, "/")

private fun htmlUrl(path: String): String =
    if (path.startsWith("/")) "https://$HTML_HOST/f${encodePath(path)}" else "https://$HTML_HOST/a/configs/${encodePath(path)}"

private fun baseUrl(base: String): String {
    val dir = base.trimEnd('/')
    return if (dir.isEmpty()) "https://$HTML_HOST/a/configs/" else htmlUrl(dir) + "/"
}

private fun cssColor(argb: Int): String = String.format("#%06x", argb and 0xFFFFFF)

private fun mimeOf(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "" -> "application/octet-stream"
        "html", "htm" -> "text/html"
        "js", "mjs" -> "text/javascript"
        "css" -> "text/css"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "wasm" -> "application/wasm"
        "txt", "sh", "toml", "md" -> "text/plain"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }
}

private fun encodingOf(mime: String): String? =
    if (mime.startsWith("text/") || mime == "application/json" || mime == "image/svg+xml" || mime == "text/javascript") "utf-8" else null

private val DOCTYPE = Regex("^\\s*(<!--.*?-->\\s*)*<!doctype[^>]*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

/** Chèn [prelude] ngay sau `<!doctype>` (nếu có) để không đẩy trang sang chế độ quirks; chạy trước mọi script của trang. */
private fun injectPrelude(html: String, prelude: String): String {
    val text = html.removePrefix("﻿")
    val m = DOCTYPE.find(text) ?: return prelude + text
    val end = m.range.last + 1
    return text.substring(0, end) + prelude + text.substring(end)
}

/** Đoạn JS định nghĩa `window.ToolScript` và các thuộc tính `data-run` / `data-sh`. `__AUTO__` = thẻ tự báo chiều cao nội dung cho app. Không dùng ký tự đô-la trong JS này (chuỗi Kotlin thô). */
private const val SHIM = """
(function(){
if(window.ToolScript||!window.__tsNative)return;
var N=window.__tsNative,seq=0,calls={},backFn=null;
function trim(s){return String(s==null?'':s).replace(/\n+${'$'}/,'');}
var TS=window.ToolScript={
 exec:function(cmd,o){var id='c'+(++seq);var p=new Promise(function(res){calls[id]={done:res};N.execStart(id,String(cmd),(o&&o.timeout)|0,false);});p.id=id;return p;},
 run:function(cmd,o){o=o||{};var id='c'+(++seq);var p=new Promise(function(res){calls[id]={done:res};N.runStart(id,String(cmd),String(o.shell||N.shell()||'live'),String(o.title||''),(o.timeout)|0);});p.id=id;return p;},
 execStream:function(cmd,onChunk,onDone,o){var id='c'+(++seq);calls[id]={chunk:onChunk,done:onDone};N.execStart(id,String(cmd),(o&&o.timeout)|0,true);return id;},
 cancel:function(id){N.cancel(String(id));},
 get:function(n){return N.get(String(n));},
 set:function(n,v){N.set(String(n),String(v));},
 vars:function(){return JSON.parse(N.vars());},
 close:function(){N.close();},
 onBack:function(f){backFn=f;},
 _chunk:function(id,s){var c=calls[id];if(c&&c.chunk){try{c.chunk(s);}catch(e){console.error(e);}}},
 _done:function(id,r){var c=calls[id];delete calls[id];if(c&&c.done){try{c.done(r);}catch(e){console.error(e);}}},
 _back:function(){try{return backFn?backFn()===true:false;}catch(e){return false;}},
 _theme:function(t){var s=document.documentElement.style;s.setProperty('--bg',t.bg);s.setProperty('--fg',t.fg);s.setProperty('--accent',t.accent);}
};
document.addEventListener('click',function(e){
 var el=e.target&&e.target.closest?e.target.closest('[data-run]'):null;
 if(!el||el.disabled||el.classList.contains('ts-running'))return;
 var m=el.getAttribute('data-confirm');
 if(m&&!window.confirm(m))return;
 el.classList.add('ts-running');
 var out=el.getAttribute('data-out'),t=out?document.querySelector(out):null,acc='';
 if(t)t.textContent='';
 var mode=el.getAttribute('data-shell')||N.shell();
 if(mode){
  TS.run(el.getAttribute('data-run'),{shell:mode,title:el.getAttribute('data-title')||'',timeout:+el.getAttribute('data-timeout')||0}).then(function(r){
   el.classList.remove('ts-running');
   if(t&&!r.canceled)t.textContent=trim(r.output);
   el.dispatchEvent(new CustomEvent('ts-done',{bubbles:true,detail:r}));
  });
  return;
 }
 TS.execStream(el.getAttribute('data-run'),function(c){
  acc+=c;
  if(t)t.textContent=trim(acc);
 },function(r){
  el.classList.remove('ts-running');
  if(t&&!r.canceled)t.textContent=trim(r.output);
  el.dispatchEvent(new CustomEvent('ts-done',{bubbles:true,detail:r}));
 },{timeout:+el.getAttribute('data-timeout')||0});
},true);
function poll(el){
 if(el.__ts)return;el.__ts=1;
 var cmd=el.getAttribute('data-sh'),iv=+el.getAttribute('data-interval')||0,to=+el.getAttribute('data-timeout')||0,busy=false;
 function tick(){if(busy)return;busy=true;TS.exec(cmd,{timeout:to}).then(function(r){busy=false;el.textContent=trim(r.output);});}
 tick();
 if(iv>0){var h=setInterval(function(){if(!el.isConnected){clearInterval(h);el.__ts=0;return;}if(!document.hidden)tick();},iv);}
}
function scan(root){
 if(root.matches&&root.matches('[data-sh]'))poll(root);
 var l=root.querySelectorAll?root.querySelectorAll('[data-sh]'):[];
 for(var i=0;i<l.length;i++)poll(l[i]);
}
function start(){
 scan(document);
 new MutationObserver(function(ms){ms.forEach(function(m){m.addedNodes.forEach(function(n){if(n.nodeType===1)scan(n);});});}).observe(document.documentElement,{childList:true,subtree:true});
}
if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start);else start();
if(__AUTO__){
 var rep=function(){var b=document.body;if(!b)return;var cs=getComputedStyle(b);N.height(Math.ceil(b.offsetHeight+(parseFloat(cs.marginTop)||0)+(parseFloat(cs.marginBottom)||0)));};
 var ah=function(){rep();if(window.ResizeObserver)new ResizeObserver(rep).observe(document.body);window.addEventListener('load',rep);};
 if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',ah);else ah();
}
})();
"""

private fun buildPrelude(theme: HtmlTheme, card: Boolean, auto: Boolean): String {
    val vars = "--bg:${cssColor(theme.bg)};--fg:${cssColor(theme.fg)};--accent:${cssColor(theme.accent)}"
    val page = if (card) "" else ":where(html){background:var(--bg)}"
    return "<style id=\"ts-base\">:root{$vars}:where(html){color:var(--fg)}$page</style><script>" +
        SHIM.replace("__AUTO__", if (auto) "true" else "false") + "</script>"
}

/** Cầu nối `window.ToolScript` của một WebView: chạy lệnh shell bằng [HtmlContext.executor], đọc / ghi biến, đóng trang, báo chiều cao. */
class HtmlBridge(
    private val webView: WebView,
    private val ctx: HtmlContext,
    private val onClose: () -> Unit,
    private val onHeight: (Int) -> Unit,
    private val onRun: (HtmlRun) -> Unit,
) {
    // Chạy trên luồng chính như RenderEnv.run: executor.exec là suspend, kho biến là snapshot state.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = ConcurrentHashMap<String, Job>()

    @Volatile
    private var destroyed = false

    private fun js(script: String) {
        if (destroyed) return
        webView.post { if (!destroyed) webView.evaluateJavascript(script, null) }
    }

    private fun resultJson(r: ExecResult, canceled: Boolean = false): String =
        JSONObject().put("code", r.code).put("output", r.output).put("ok", r.ok).put("timedOut", r.timedOut).put("canceled", canceled).toString()

    @JavascriptInterface
    fun execStart(id: String, command: String, timeoutSec: Int, stream: Boolean) {
        webView.post {
            if (destroyed) return@post
            val job = scope.launch {
                val timeout = timeoutSec.takeIf { it > 0 } ?: ctx.timeoutSec
                val idJs = JSONObject.quote(id)
                var canceled = false
                val result = try {
                    val full = ShellText.withEnv(command, ctx.store?.snapshot().orEmpty())
                    val onOutput: ((String) -> Unit)? = if (stream) { chunk -> js("ToolScript._chunk($idJs,${JSONObject.quote(chunk)})") } else null
                    ctx.executor.exec(full, timeout, onOutput)
                } catch (e: CancellationException) {
                    canceled = true
                    ExecResult(130, "")
                } catch (e: Throwable) {
                    ExecResult(-1, e.message.orEmpty())
                }
                js("ToolScript._done($idJs,${resultJson(result, canceled)})")
            }
            jobs[id] = job
            job.invokeOnCompletion { jobs.remove(id) }
        }
    }

    @JavascriptInterface
    fun shell(): String = ctx.defaultShell

    /** `ToolScript.run`: bên mở trang ([onRun]) hiển thị lệnh theo chế độ [mode] (log, banner...) rồi trả kết quả về trang. */
    @JavascriptInterface
    fun runStart(id: String, command: String, mode: String, title: String, timeoutSec: Int) {
        webView.post {
            if (destroyed) return@post
            val idJs = JSONObject.quote(id)
            onRun(HtmlRun(command, htmlShellMode(mode), title, timeoutSec.takeIf { it > 0 }) { r -> js("ToolScript._done($idJs,${resultJson(r)})") })
        }
    }

    @JavascriptInterface
    fun cancel(id: String) {
        webView.post { jobs[id]?.cancel() }
    }

    @JavascriptInterface
    fun get(name: String): String = ctx.store?.get(name).orEmpty()

    @JavascriptInterface
    fun set(name: String, value: String) {
        webView.post { ctx.store?.set(name, value) }
    }

    @JavascriptInterface
    fun vars(): String = JSONObject(ctx.store?.snapshot().orEmpty()).toString()

    @JavascriptInterface
    fun close() {
        webView.post { if (!destroyed) onClose() }
    }

    @JavascriptInterface
    fun height(px: Int) {
        webView.post { if (!destroyed) onHeight(px) }
    }

    /** Hủy mọi lệnh đang chạy của trang (kill cả cây tiến trình qua hủy coroutine) và ngắt cầu nối. */
    fun destroy() {
        destroyed = true
        scope.cancel()
    }
}

/** Engine WebView nạp lần đầu trong process rất nặng: tạo sẵn một WebView rồi hủy để các WebView sau tạo nhanh. */
object HtmlWarmup {
    @Volatile var done = false

    fun ensure(context: Context) {
        if (done) return
        try {
            WebView(context.applicationContext).destroy()
        } catch (_: Throwable) {
        }
        done = true
    }
}

/** WebView đã gắn cầu nối; [setTheme] đổi biến CSS khi app đổi giao diện sáng / tối. */
class HtmlWebHolder(val webView: WebView, private val bridge: HtmlBridge, private var theme: HtmlTheme, private val source: HtmlSource, private val card: Boolean, private val auto: Boolean) {
    internal fun prelude(): String = buildPrelude(theme, card, auto)

    fun load() {
        val text = source.text
        if (source.file != null) {
            webView.loadUrl(htmlUrl(source.file))
        } else if (text != null) {
            webView.loadDataWithBaseURL(baseUrl(source.base), injectPrelude(text, prelude()), "text/html", "utf-8", null)
        }
    }

    fun setTheme(t: HtmlTheme) {
        if (t.bg == theme.bg && t.fg == theme.fg && t.accent == theme.accent) return
        theme = t
        val js = "window.ToolScript&&ToolScript._theme({bg:'${cssColor(t.bg)}',fg:'${cssColor(t.fg)}',accent:'${cssColor(t.accent)}'})"
        webView.evaluateJavascript(js, null)
    }

    fun destroy() {
        webView.clearFocus()
        bridge.destroy()
        webView.stopLoading()
        webView.removeJavascriptInterface("__tsNative")
        webView.destroy()
    }

    /** Back của trang `webpage`: JS `ToolScript.onBack(fn)` trả true là đã tự xử lý; không thì lùi lịch sử; hết lịch sử thì [onExit]. */
    fun handleBack(onExit: () -> Unit) {
        webView.evaluateJavascript("(function(){try{return !!(window.ToolScript&&ToolScript._back&&ToolScript._back())}catch(e){return false}})()") { r ->
            if (r == "true") return@evaluateJavascript
            if (webView.canGoBack()) webView.goBack() else onExit()
        }
    }
}

/** Tìm Activity thật trong chuỗi ContextWrapper (Context bọc ngôn ngữ không phải Activity). */
internal fun Context.findActivity(): Activity? = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

private fun openExternal(context: Context, uri: Uri) {
    try {
        if (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) {
            val intent = CustomTabsIntent.Builder().setShowTitle(true).build()
            if (context.findActivity() == null) intent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.launchUrl(context.findActivity() ?: context, uri)
        } else {
            val view = Intent(Intent.ACTION_VIEW, uri)
            val activity = context.findActivity()
            if (activity != null) activity.startActivity(view) else context.startActivity(view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } catch (_: ActivityNotFoundException) {
    }
}

private fun notFound(): WebResourceResponse =
    WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))

/** Trả file cho WebView; HTML thì chèn [prelude] vào đầu để có `ToolScript` trước script của trang. */
private fun serve(name: String, open: () -> InputStream, prelude: () -> String): WebResourceResponse {
    val mime = mimeOf(name)
    return try {
        if (mime == "text/html") {
            val html = open().use { it.readBytes().toString(Charsets.UTF_8) }
            WebResourceResponse(mime, "utf-8", ByteArrayInputStream(injectPrelude(html, prelude()).toByteArray(Charsets.UTF_8)))
        } else {
            WebResourceResponse(mime, encodingOf(mime), open())
        }
    } catch (e: IOException) {
        notFound()
    }
}

/**
 * Tạo WebView cho trang HTML. [card] = thẻ nhúng (nền trong suốt); [auto] = thẻ tự co theo nội dung, [onHeight] nhận chiều cao (dp) từ trang.
 * JS, DOM storage, truy cập file luôn bật; link http / https ra ngoài mở bằng Custom Tabs, scheme khác mở bằng ACTION_VIEW.
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
fun createHtmlWebView(
    context: Context,
    ctx: HtmlContext,
    theme: HtmlTheme,
    card: Boolean,
    auto: Boolean,
    onClose: () -> Unit,
    onHeight: (Int) -> Unit,
    onRun: (HtmlRun) -> Unit,
    onLoaded: () -> Unit = {},
): HtmlWebHolder {
    val webView = WebView(context)
    HtmlWarmup.done = true
    lateinit var holder: HtmlWebHolder
    val bridge = HtmlBridge(webView, ctx, onClose, onHeight, onRun)
    if (card) {
        // Thẻ nhúng trong trang Compose: WebView không nhận focus. WebView đang giữ focus mà bị gỡ khỏi cây Compose (đổi trang, tải lại cấu hình)
        // thì Compose ném "LayoutNode should be attached to an owner". Hệ quả: ô nhập liệu trong thẻ không bật được bàn phím, dùng `webpage` cho form nhập.
        webView.isFocusable = false
        webView.isFocusableInTouchMode = false
    }
    with(webView.settings) {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = true
        allowContentAccess = true
        allowFileAccessFromFileURLs = true
        allowUniversalAccessFromFileURLs = true
        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        mediaPlaybackRequiresUserGesture = false
        javaScriptCanOpenWindowsAutomatically = true
    }
    webView.overScrollMode = WebView.OVER_SCROLL_NEVER
    webView.setBackgroundColor(if (card) Color.TRANSPARENT else theme.bg)
    webView.addJavascriptInterface(bridge, "__tsNative")

    webView.webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val uri = request.url
            if (!uri.host.equals(HTML_HOST, ignoreCase = true) || request.method != "GET") return null
            val path = uri.path.orEmpty()
            return when {
                path.startsWith("/a/") -> {
                    val asset = path.removePrefix("/a/")
                    serve(asset, { context.assets.open(asset) }, holder::prelude)
                }
                path.startsWith("/f/") -> {
                    val file = File("/" + path.removePrefix("/f/"))
                    if (file.isFile) serve(file.name, { FileInputStream(file) }, holder::prelude) else notFound()
                }
                else -> null
            }
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            if (uri.host.equals(HTML_HOST, ignoreCase = true)) return false
            openExternal(view.context, uri)
            return true
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            // Dự phòng: trang nạp bằng đường khác (không qua shouldInterceptRequest) thì chèn cầu nối ở đây; có rồi thì SHIM tự bỏ qua.
            view.evaluateJavascript(SHIM.replace("__AUTO__", if (auto) "true" else "false"), null)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            onLoaded()
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
            if (!request.isForMainFrame) return
            val message = android.text.Html.escapeHtml(context.getString(R.string.html_load_failed, request.url.path.orEmpty()))
            view.loadDataWithBaseURL(null, "<meta name=viewport content=\"width=device-width\"><body style=\"font-family:sans-serif;padding:16px\">$message", "text/html", "utf-8", null)
        }
    }

    webView.webChromeClient = object : WebChromeClient() {
        override fun onJsAlert(view: WebView, url: String?, message: String?, result: JsResult): Boolean {
            val activity = view.context.findActivity() ?: return false.also { result.cancel() }
            AlertDialog.Builder(activity)
                .setMessage(message)
                .setPositiveButton(R.string.action_confirm) { _, _ -> result.confirm() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }

        override fun onJsConfirm(view: WebView, url: String?, message: String?, result: JsResult): Boolean {
            val activity = view.context.findActivity() ?: return false.also { result.cancel() }
            AlertDialog.Builder(activity)
                .setMessage(message)
                .setPositiveButton(R.string.action_confirm) { _, _ -> result.confirm() }
                .setNegativeButton(R.string.action_cancel) { _, _ -> result.cancel() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }

        override fun onJsPrompt(view: WebView, url: String?, message: String?, defaultValue: String?, result: JsPromptResult): Boolean {
            val activity = view.context.findActivity() ?: return false.also { result.cancel() }
            val input = android.widget.EditText(activity).apply { setText(defaultValue) }
            AlertDialog.Builder(activity)
                .setMessage(message)
                .setView(input)
                .setPositiveButton(R.string.action_confirm) { _, _ -> result.confirm(input.text.toString()) }
                .setNegativeButton(R.string.action_cancel) { _, _ -> result.cancel() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }
    }

    holder = HtmlWebHolder(webView, bridge, theme, ctx.source, card, auto)
    return holder
}
