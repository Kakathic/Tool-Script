package com.tool.script.ui.render

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tool.script.R
import com.tool.script.config.Item
import com.tool.script.state.VariableStore
import com.tool.script.util.FileDownloader
import com.tool.script.util.ShellText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal enum class DownloadPhase { Downloading, Running, Failed }

internal class DownloadState {
    var phase by mutableStateOf(DownloadPhase.Downloading)

    /** 0..1; null = chưa biết dung lượng. */
    var progress by mutableStateOf<Float?>(null)
    var job: Job? = null
}

/** Các lượt tải đang chạy. Nằm ngoài cây giao diện nên cuộn khuất hay chuyển trang không làm mất lượt tải. */
internal object Downloads {
    private const val URL_TIMEOUT_SEC = 20
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val states = mutableStateMapOf<Pair<VariableStore, String>, DownloadState>()

    private fun key(env: RenderEnv, item: Item) = env.store to item.id.orEmpty()

    fun state(env: RenderEnv, item: Item): DownloadState? = states[key(env, item)]

    fun cancel(env: RenderEnv, item: Item) {
        states.remove(key(env, item))?.job?.cancel()
    }

    fun start(context: Context, env: RenderEnv, item: Item) {
        val id = item.id ?: return
        val key = key(env, item)
        states[key]?.let { if (it.phase != DownloadPhase.Failed) return }
        val state = DownloadState()
        states[key] = state
        state.job = scope.launch {
            val url = item.url ?: resolveUrl(env, item)
            val file = url?.let { FileDownloader.download(context, it) { p -> state.progress = p } }
            if (file == null) {
                state.phase = DownloadPhase.Failed
                env.feedback.toast(R.string.download_failed)
                return@launch
            }
            state.phase = DownloadPhase.Running
            env.run(item, item.script, mapOf(id to file.absolutePath), skipConfirm = true, onEnd = {
                file.delete()
                if (states[key] === state) states.remove(key)
            })
        }
    }

    /** Dòng đầu tiên có chữ mà `url-sh` in ra; chỉ nhận https. */
    private suspend fun resolveUrl(env: RenderEnv, item: Item): String? {
        val command = item.urlSh ?: return null
        val result = try {
            env.executor.exec(ShellText.silenceStderr(ShellText.withEnv(command, env.store.snapshot())), item.timeoutSec ?: URL_TIMEOUT_SEC)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        if (!result.ok) return null
        return result.output.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
    }
}
