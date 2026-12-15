package com.tool.script.ui.html

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tool.script.R
import com.tool.script.config.ShellMode
import com.tool.script.executor.ExecResult
import com.tool.script.util.ShellText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Hiển thị lệnh `ToolScript.run` / `data-shell` ngay trong trang `webpage` (Activity riêng không có khung log và banner của trang chính):
// live / full = hộp log chạy trực tiếp có nút Hủy; banner / notice / snackbar = thông báo Toast lúc bắt đầu và lúc xong; hidden = im lặng.

/** Một lần chạy hiện trong hộp log: nội dung đầu ra tăng dần, [result] null là đang chạy. */
internal class HtmlMiniLog(val title: String) {
    var text by mutableStateOf("")
    var result by mutableStateOf<ExecResult?>(null)
    var cancelled by mutableStateOf(false)
    var job: Job? = null

    val running: Boolean get() = result == null

    fun append(chunk: String) {
        val joined = text + chunk
        text = if (joined.length > MAX_CHARS) joined.takeLast(MAX_CHARS) else joined
    }

    private companion object {
        const val MAX_CHARS = 200_000
    }
}

internal class HtmlRunner(private val ctx: HtmlContext, private val scope: CoroutineScope, private val context: Context) {
    var log by mutableStateOf<HtmlMiniLog?>(null)

    fun start(r: HtmlRun) {
        val title = r.title.ifBlank { ctx.title }
        val timeout = r.timeoutSec ?: ctx.timeoutSec
        val showLog = r.mode == ShellMode.Live || r.mode == ShellMode.Full
        val toasts = r.mode == ShellMode.Banner || r.mode == ShellMode.Notice || r.mode == ShellMode.Snackbar
        val entry = if (showLog) HtmlMiniLog(title).also { log = it } else null
        if (toasts) Toast.makeText(context, context.getString(R.string.html_run_running, title), Toast.LENGTH_SHORT).show()
        val job = scope.launch {
            var cancelled = false
            val result = try {
                val full = ShellText.withEnv(r.command, ctx.store?.snapshot().orEmpty())
                ctx.executor.exec(full, timeout) { chunk -> entry?.append(chunk) }
            } catch (e: CancellationException) {
                cancelled = true
                ExecResult(130, "")
            } catch (e: Throwable) {
                ExecResult(-1, e.message.orEmpty())
            }
            entry?.cancelled = cancelled
            entry?.result = result
            if (toasts) {
                val message = when {
                    cancelled -> context.getString(R.string.html_log_cancelled)
                    result.ok -> context.getString(R.string.html_run_ok, title)
                    else -> context.getString(R.string.html_run_failed, title, result.code)
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
            r.done(result)
        }
        entry?.job = job
    }
}

@Composable
internal fun HtmlLogDialog(log: HtmlMiniLog, onDismiss: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    Dialog(onDismissRequest = { if (!log.running) onDismiss() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(scheme.surface)
                .padding(20.dp),
        ) {
            Text(log.title, color = scheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            val result = log.result
            val status = when {
                result == null -> stringResource(R.string.html_log_running)
                log.cancelled -> stringResource(R.string.html_log_cancelled)
                result.ok -> stringResource(R.string.html_log_ok)
                else -> stringResource(R.string.html_log_failed, result.code)
            }
            Text(status, color = scheme.onSurfaceVariantSummary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            val scroll = rememberScrollState()
            LaunchedEffect(log.text.length) { scroll.scrollTo(scroll.maxValue) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 80.dp, max = 360.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.onSurface.copy(alpha = 0.08f))
                    .verticalScroll(scroll)
                    .padding(12.dp),
            ) {
                Text(log.text.trimEnd().ifEmpty { "..." }, color = scheme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (log.running) TextButton(text = stringResource(R.string.action_cancel), onClick = { log.job?.cancel() })
                TextButton(text = stringResource(R.string.action_close), onClick = onDismiss)
            }
        }
    }
}
