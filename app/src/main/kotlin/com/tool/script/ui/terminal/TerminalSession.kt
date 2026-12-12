package com.tool.script.ui.terminal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tool.script.R
import com.tool.script.executor.ExecutorManager
import com.tool.script.util.AnsiTerminal
import com.tool.script.util.AppText
import com.tool.script.util.ShellText
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Một phiên Terminal: đầu ra (có màu ANSI), thư mục hiện tại, biến môi trường người dùng đã đặt và lịch sử lệnh.
 * Sống ở bộ nhớ app (đóng màn hình rồi mở lại vẫn còn, mất khi tắt app); lệnh đang chạy vẫn chạy tiếp khi màn hình đóng.
 *
 * Mỗi lệnh là một lần chạy của trình thực thi app (su, ROM, adb, thường) với một đoạn script bọc quanh: vào lại thư mục cũ, nạp lại biến đã đặt,
 * chạy lệnh bằng `eval` với `set -a` (gán biến nào cũng được export), rồi bẫy EXIT in dấu hiệu kèm mã thoát, thư mục và bảng biến mới.
 * Không có stdin / PTY nên chương trình toàn màn hình hoặc đòi nhập tương tác (vim, top, read) không dùng được.
 */
class TerminalSession(val key: String, startCwd: String) {
    val term = AnsiTerminal(MAX_LINES)

    /** Thư mục hiện tại của phiên (cập nhật sau mỗi lệnh). */
    var cwd by mutableStateOf(startCwd)
        private set

    var running by mutableStateOf(false)
        private set

    /** Lệnh đã gõ (cũ → mới), chỉ đọc / ghi từ luồng giao diện. */
    val history = ArrayList<String>()

    /** Lệnh chạy sẵn khi mở phiên lần đầu (từ `init` của type), null nếu không có hoặc đã chạy. */
    var initPending: String? = null

    private val userEnv = LinkedHashMap<String, String>()
    private val userUnset = LinkedHashSet<String>()
    private val dirty = AtomicBoolean(true)
    private var atLineStart = true
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** true nếu đầu ra đổi từ lần hỏi trước; giao diện hỏi theo nhịp để vẽ lại gọn khi lệnh in dồn dập. */
    fun consumeDirty(): Boolean = dirty.getAndSet(false)

    /** Chạy lệnh `init` đang chờ (nếu có). */
    fun startInit() {
        val cmd = initPending ?: return
        initPending = null
        run(cmd)
    }

    fun addHistory(command: String) {
        if (history.lastOrNull() != command) history += command
        if (history.size > MAX_HISTORY) history.removeAt(0)
    }

    fun clear() {
        term.clear()
        atLineStart = true
        dirty.set(true)
    }

    /** Dừng lệnh đang chạy (Ctrl-C): giết cả cây tiến trình. */
    fun cancel() {
        job?.cancel()
    }

    /** Chạy [command]; đang có lệnh khác chạy thì bỏ qua. Gọi từ luồng giao diện. */
    fun run(command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty() || running) return
        addHistory(cmd)
        running = true
        echo(cmd)
        job = scope.launch {
            val parser = OutputParser { text -> userText(text) }
            var cancelled = false
            try {
                val result = ExecutorManager.current.exec(buildScript(cmd), null) { parser.feed(it) }
                parser.finish()
                finishRun(parser, result.code)
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            } finally {
                withContext(NonCancellable) {
                    if (cancelled) {
                        parser.finish()
                        lineBreak()
                        term.write("\u001b[33m^C\u001b[0m\n")
                    }
                    running = false
                    dirty.set(true)
                }
            }
        }
    }

    /** Kết quả hoàn tất Tab: thay đoạn [start, end) của dòng lệnh bằng [replacement]. */
    class Completion(val start: Int, val end: Int, val replacement: String)

    /**
     * Hoàn tất tên tệp / thư mục (phím Tab) cho từ đang gõ ở vị trí [cursor] của [line]: liệt kê thư mục bằng `ls` qua trình thực thi của app (root đọc được cả thư mục hệ thống).
     * Một kết quả thì điền hết (thư mục thêm `/`, tệp thêm dấu cách); nhiều kết quả thì điền phần đầu chung và in danh sách vào đầu ra. Không có gì để điền thì trả null.
     */
    suspend fun complete(line: String, cursor: Int): Completion? {
        val before = line.substring(0, cursor.coerceIn(0, line.length))
        var start = before.length
        while (start > 0 && !(before[start - 1].isWhitespace() && (start < 2 || before[start - 2] != '\\'))) start--
        val raw = before.substring(start).replace("\\ ", " ")
        val slash = raw.lastIndexOf('/')
        val dirPart = if (slash >= 0) raw.substring(0, slash + 1) else ""
        val prefix = raw.substring(slash + 1)
        val dirPath = when {
            dirPart.startsWith("/") -> dirPart
            dirPart.isEmpty() -> cwd
            else -> "$cwd/$dirPart"
        }
        val result = try {
            ExecutorManager.current.exec("ls -1Ap ${ShellText.quote(dirPath)} 2>/dev/null", 5)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        if (!result.ok) return null
        val names = result.output.lines()
            .filter { it.isNotEmpty() && it.startsWith(prefix) && (prefix.startsWith(".") || !it.startsWith(".")) }
            .sorted()
        if (names.isEmpty()) return null
        val completed = if (names.size == 1) names[0] else names.reduce { a, b -> a.commonPrefixWith(b) }
        val tail = if (names.size == 1 && !completed.endsWith("/")) " " else ""
        if (names.size > 1) {
            lineBreak()
            term.write("\u001b[2m" + names.take(MAX_CANDIDATES).joinToString("  ") + (if (names.size > MAX_CANDIDATES) "  …" else "") + "\u001b[0m\n")
            dirty.set(true)
        }
        if (completed.length <= prefix.length && tail.isEmpty()) return null
        return Completion(start, cursor.coerceIn(0, line.length), dirPart.escapeShell() + completed.escapeShell() + tail)
    }

    /** Thêm `\` trước ký tự đặc biệt của shell (giữ nguyên `/`). */
    private fun String.escapeShell(): String = replace(SPECIAL) { "\\" + it.value }

    private fun echo(cmd: String) {
        lineBreak()
        term.write("\u001b[2m$cwd\u001b[0m \u001b[1;32m$\u001b[0m $cmd\n")
        dirty.set(true)
    }

    private fun userText(text: String) {
        if (text.isEmpty()) return
        term.write(text)
        atLineStart = text.last() == '\n'
        dirty.set(true)
    }

    private fun lineBreak() {
        if (!atLineStart) term.write("\n")
        atLineStart = true
    }

    private fun finishRun(parser: OutputParser, resultCode: Int) {
        var code = resultCode
        if (parser.exit != null) {
            code = parser.exit ?: resultCode
            parser.cwd?.takeIf { it.startsWith("/") }?.let { cwd = it }
            applyEnv(parser.before.toString(), parser.after.toString())
        } else if (parser.state < OutputParser.USER) {
            // Chưa tới lệnh của người dùng (trình thực thi lỗi, su không có...): hiện nguyên đầu ra nhận được.
            userText(parser.pre.toString().trim('\n').let { if (it.isEmpty()) "" else it + "\n" })
        }
        lineBreak()
        if (code != 0) term.write("\u001b[2m" + AppText.get(R.string.terminal_exit, code) + "\u001b[0m\n")
        dirty.set(true)
    }

    /** Cập nhật bảng biến người dùng theo chênh lệch trước / sau lệnh (biến mới hoặc đổi giá trị được giữ, biến bị unset được xóa). */
    private fun applyEnv(beforeRaw: String, afterRaw: String) {
        val before = parseEnv(beforeRaw)
        val after = parseEnv(afterRaw)
        if (after.isEmpty()) return
        for ((k, v) in after) {
            if (before[k] != v) {
                userEnv[k] = v
                userUnset.remove(k)
            }
        }
        for (k in before.keys) {
            if (k !in after) {
                userEnv.remove(k)
                userUnset += k
            }
        }
    }

    private fun parseEnv(raw: String): Map<String, String> {
        val out = HashMap<String, String>()
        for (entry in raw.split('\u0000')) {
            val i = entry.indexOf('=')
            if (i <= 0) continue
            val name = entry.substring(0, i)
            if (!NAME.matches(name) || name in SKIP || name.startsWith("__ts")) continue
            out[name] = entry.substring(i + 1)
        }
        return out
    }

    private fun buildScript(cmd: String): String = buildString {
        append("cd ").append(ShellText.quote(cwd)).append(" 2>/dev/null || cd /\n")
        for ((k, v) in userEnv) append("export ").append(k).append('=').append(ShellText.quote(v)).append('\n')
        for (k in userUnset) append("unset ").append(k).append(" 2>/dev/null\n")
        append("printf '\\001TS0\\001'; env -0 2>/dev/null; printf '\\001TS1\\001'\n")
        append("__ts_end() { __ts_c=\$?; printf '\\001TS3:%s:%s\\001' \"\$__ts_c\" \"\$PWD\"; env -0 2>/dev/null; printf '\\001TS4\\001'; }\n")
        append("trap __ts_end EXIT\n")
        append("set -a\n")
        append("printf '\\001TS2\\001'\n")
        append("eval ").append(ShellText.quote(cmd)).append('\n')
    }

    private companion object {
        const val MAX_LINES = 3000
        const val MAX_HISTORY = 200
        const val MAX_CANDIDATES = 60
        val SPECIAL = Regex("[ \"'\\\\&;|<>()$`*?!#\\[\\]{}]")
        val NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")
        val SKIP = setOf("_", "PWD", "OLDPWD", "SHLVL", "shell_progres")
    }
}

/**
 * Tách luồng đầu ra của script bọc ([TerminalSession.buildScript]) bằng các dấu `\u0001TSn…\u0001`: bảng biến trước lệnh, chữ của lệnh
 * (gửi cho [onUser] ngay khi tới), rồi mã thoát, thư mục và bảng biến sau lệnh. Dấu bị cắt giữa hai đoạn đầu ra thì chờ đoạn sau.
 */
internal class OutputParser(private val onUser: (String) -> Unit) {
    private val buf = StringBuilder()

    /** Chữ nhận được trước dấu đầu tiên (lỗi từ trình thực thi, env.sh in ra...). */
    val pre = StringBuilder()
    val before = StringBuilder()
    val after = StringBuilder()
    var state = 0
        private set
    var exit: Int? = null
        private set
    var cwd: String? = null
        private set

    fun feed(chunk: String) {
        buf.append(chunk)
        drain(false)
    }

    fun finish() = drain(true)

    private fun drain(final: Boolean) {
        while (true) {
            val i = buf.indexOf('\u0001')
            if (i < 0) {
                emit(buf.toString())
                buf.setLength(0)
                return
            }
            if (i > 0) {
                emit(buf.substring(0, i))
                buf.delete(0, i)
            }
            val j = buf.indexOf('\u0001', 1)
            if (j < 0) {
                if (final) {
                    emit(buf.toString())
                    buf.setLength(0)
                }
                return
            }
            val tag = buf.substring(1, j)
            if (tag.startsWith("TS")) {
                handle(tag)
                buf.delete(0, j + 1)
            } else {
                emit("\u0001")
                buf.delete(0, 1)
            }
        }
    }

    private fun handle(tag: String) {
        when {
            tag == "TS0" -> state = BEFORE
            tag == "TS1" -> state = GAP
            tag == "TS2" -> state = USER
            tag.startsWith("TS3:") -> {
                val rest = tag.substring(4)
                val colon = rest.indexOf(':')
                exit = (if (colon < 0) rest else rest.substring(0, colon)).toIntOrNull() ?: 0
                cwd = if (colon < 0) null else rest.substring(colon + 1)
                state = AFTER
            }
            tag == "TS4" -> state = DONE
        }
    }

    private fun emit(text: String) {
        if (text.isEmpty()) return
        when (state) {
            0 -> pre.append(text)
            BEFORE -> before.append(text)
            USER -> onUser(text)
            AFTER -> after.append(text)
        }
    }

    companion object {
        const val BEFORE = 1
        const val GAP = 2
        const val USER = 3
        const val AFTER = 4
        const val DONE = 5
    }
}

/** Các phiên Terminal đang giữ trong bộ nhớ, theo khóa (menu: "menu"; type: "type:<id>"). */
object TerminalSessions {
    private val map = HashMap<String, TerminalSession>()

    @Synchronized
    fun get(key: String, cwd: String, initCmd: String?): TerminalSession =
        map.getOrPut(key) { TerminalSession(key, cwd).also { it.initPending = initCmd } }
}
