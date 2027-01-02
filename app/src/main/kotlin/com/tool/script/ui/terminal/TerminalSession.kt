package com.tool.script.ui.terminal

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tool.script.R
import com.tool.script.executor.ExecutorManager
import com.tool.script.ui.terminal.emu.PtyProcess
import com.tool.script.ui.terminal.emu.TerminalEmulator
import com.tool.script.util.ShellText
import com.tool.script.util.Util
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Lời nhắc kiểu Termux (ký tự @ được đổi thành dấu đô la khi ghi tệp): `~` ở thư mục home, `~/a/b` trong home, ngoài home thì đường dẫn đầy đủ;
 * sâu quá hai cấp thì rút còn `.../cha/con`. Dùng ba dấu chấm ASCII (không phải ký tự …) để shell tính đúng độ rộng lời nhắc khi sửa dòng lệnh.
 * Dấu `#` khi chạy root, `$` khi thường. Chạy lại mỗi lần hiện lời nhắc nên `cd` thế nào cũng cập nhật.
 */
private const val PROMPT_SCRIPT = """__ts_ps() {
    typeset p="@PWD" pre rest par
    case "@p" in
        "@HOME") echo '~'; return ;;
        "@HOME"/*) pre='~/'; rest="@{p#"@HOME"/}" ;;
        /) echo /; return ;;
        *) pre=/; rest="@{p#/}" ;;
    esac
    case "@rest" in
        */*/*) par="@{rest%/*}"; par="@{par##*/}"; echo ".../@par/@{rest##*/}" ;;
        *) echo "@pre@rest" ;;
    esac
}
case "@(id -u)" in 0) __ts_c='#' ;; *) __ts_c='@' ;; esac
PS1='@(__ts_ps) '"@__ts_c "
"""

/**
 * Một phiên Terminal: shell thật chạy trong PTY (root nếu có su, không thì sh thường), đầu ra đi qua [TerminalEmulator].
 * Sống ở bộ nhớ app: đóng màn hình rồi mở lại vẫn còn, mất khi tắt app.
 */
class TerminalSession(
    private val context: Context,
    val id: Int,
    private val cwd: String,
    private val initCmd: String?,
    /** Gọi (từ luồng nền) khi phiên cần đóng: shell thoát với mã 0, hoặc đã báo lỗi và người dùng bấm Enter. */
    private val onFinished: (TerminalSession) -> Unit,
) {
    lateinit var emu: TerminalEmulator
        private set

    /** Tiêu đề do chương trình đặt (OSC 0/2), rỗng nếu chưa có. */
    var title by mutableStateOf("")
        private set

    /** Shell còn sống. */
    var alive by mutableStateOf(false)
        private set

    /** Phiên đang chạy: shell còn sống, hoặc sắp mở (giao diện chưa báo kích thước nên chưa khởi chạy). Shell đã thoát và đang chờ Enter thì không tính. */
    val running: Boolean get() = alive || !started

    private val dirty = AtomicBoolean(true)

    /** Người dùng chủ động đóng phiên (menu): shell thoát vì thế thì không báo gì. */
    @Volatile
    private var userClosing = false

    /** Shell đã thoát với mã khác 0: giữ đầu ra, chờ Enter để đóng phiên. */
    @Volatile
    private var awaitingEnter = false

    private var proc: PtyProcess? = null
    private var rows = 24
    private var cols = 80
    private var started = false

    /** true nếu màn hình đổi từ lần hỏi trước; giao diện hỏi theo nhịp để vẽ lại gọn khi chương trình in dồn dập. */
    fun consumeDirty(): Boolean = dirty.getAndSet(false)

    fun invalidate() = dirty.set(true)

    /** Gọi khi giao diện đã biết kích thước (số hàng / cột): lần đầu thì mở shell, sau đó chỉ đổi kích thước. */
    fun attach(newRows: Int, newCols: Int) {
        if (newRows < 1 || newCols < 1) return
        if (!started) {
            started = true
            rows = newRows
            cols = newCols
            emu = TerminalEmulator(newRows, newCols, onWrite = { write(it) }, onTitle = { title = it; invalidate() })
            launch()
        } else if (newRows != rows || newCols != cols) {
            rows = newRows
            cols = newCols
            emu.resize(newRows, newCols)
            proc?.resize(newRows, newCols)
            invalidate()
        }
    }

    val isStarted: Boolean get() = started

    private var welcomed = false

    private fun launch() {
        // Lời chào kiểu Termux: chỉ in một lần ở lần mở shell đầu tiên; phiên có lệnh init (thẻ terminal) thì bỏ, để init tự lo.
        if (!welcomed) {
            welcomed = true
            if (initCmd.isNullOrBlank()) {
                val mode = context.getString(if (ExecutorManager.hasRoot) R.string.terminal_mode_root else R.string.terminal_mode_user)
                feedText("\u001b[1m" + context.getString(R.string.terminal_welcome, mode).replace("\n", "\r\n").replaceFirst("\r\n", "\u001b[0m\r\n") + "\r\n\r\n")
            }
        }
        val home = Util.homeDir(context)
        val rc = File(home, ".tsrc")
        runCatching { rc.writeText(rcScript()) }
        val env = ArrayList<String>()
        System.getenv().forEach { (k, v) -> if (k != "TERM" && k != "ENV" && k != "HOME" && k != "PS1") env += "$k=$v" }
        env += "TERM=xterm-256color"
        env += "COLORTERM=truecolor"
        env += "HOME=${home.absolutePath}"
        env += "ENV=${rc.absolutePath}"
        env += "LANG=en_US.UTF-8"
        // su có thể bỏ biến môi trường, nên các biến này cũng được đặt lại ngay trong lệnh mở shell.
        val boot = "export TERM=xterm-256color COLORTERM=truecolor LANG=en_US.UTF-8 " +
            "HOME=${ShellText.quote(home.absolutePath)} ENV=${ShellText.quote(rc.absolutePath)}; " +
            "cd ${ShellText.quote(cwd)} 2>/dev/null || cd /; exec sh -i"
        val args = if (ExecutorManager.hasRoot) listOf("su", "-c", boot) else listOf("sh", "-c", boot)
        val p = try {
            PtyProcess.start(args, env, cwd.takeIf { File(it).isDirectory }, rows, cols)
        } catch (e: Exception) {
            feedText("\r\n[${e.message ?: "pty"}]\r\n")
            alive = false
            return
        }
        proc = p
        alive = true
        thread(name = "terminal-$id", isDaemon = true) {
            val buf = ByteArray(8192)
            while (true) {
                val n = p.read(buf)
                if (n < 0) break
                emu.append(buf, n)
                dirty.set(true)
            }
            val code = p.waitFor()
            p.close()
            alive = false
            if (userClosing) return@thread
            if (code == 0) {
                onFinished(this)
            } else {
                awaitingEnter = true
                feedText("\r\n\u001b[33m" + context.getString(R.string.terminal_process_done, code) + "\u001b[0m")
            }
        }
    }

    /** Tệp khởi tạo của shell tương tác: nạp env.sh / prelude của app (biến export), lời nhắc, lệnh `init`. */
    private fun rcScript(): String {
        val ctx = ExecutorManager.mainContext
        val sb = StringBuilder()
        val envFile = ctx.envFile
        sb.append("set -a\n")
        if (envFile != null) sb.append("[ -r ${ShellText.quote(envFile)} ] && . ${ShellText.quote(envFile)} \$\$\n")
        if (!ctx.prelude.isNullOrBlank()) sb.append(ctx.prelude).append('\n')
        sb.append("set +a\n")
        sb.append(PROMPT_SCRIPT.replace('@', '$'))
        if (!initCmd.isNullOrBlank()) sb.append(initCmd).append('\n')
        return sb.toString()
    }

    private fun feedText(text: String) {
        val b = text.toByteArray(Charsets.UTF_8)
        emu.append(b, b.size)
        dirty.set(true)
    }

    /** Gửi byte vào shell (phím gõ, dán, câu trả lời của bộ giả lập). Shell đã thoát: Enter mở lại shell. */
    fun write(data: ByteArray) {
        val p = proc
        if (alive && p != null) {
            p.write(data)
        } else if (awaitingEnter && data.contains('\r'.code.toByte())) {
            awaitingEnter = false
            onFinished(this)
        }
    }

    fun write(text: String) = write(text.toByteArray(Charsets.UTF_8))

    /** Mở lại shell trong phiên đã thoát (menu "Khởi động lại shell"); đầu ra cũ được giữ. */
    fun restart() {
        if (alive || !started) return
        userClosing = false
        awaitingEnter = false
        feedText("\u001b[0m\r\n")
        launch()
    }

    /** Xóa màn hình và scrollback, rồi gõ Enter để shell vẽ lại lời nhắc (không làm gì khi đang ở màn hình phụ của vim, top...). */
    fun clearScreen() {
        if (!started || emu.altActive) return
        emu.clearAll()
        invalidate()
        write("\r")
    }

    /** Đóng phiên: yêu cầu shell thoát, rồi đóng PTY (kernel gửi SIGHUP cho cả phiên, kể cả tiến trình root). */
    fun close() {
        userClosing = true
        awaitingEnter = false
        val p = proc ?: return
        if (alive) {
            p.write("\u0003exit\r".toByteArray())
            p.signal(PtyProcess.SIGHUP)
            thread(isDaemon = true) {
                Thread.sleep(400)
                p.close()
            }
        }
    }
}

/** Các phiên (tab) của một nơi mở Terminal (menu hoặc một thẻ type). */
class TerminalGroup(private val context: Context, val key: String, private val cwd: String, private var initCmd: String?) {
    val sessions = mutableStateListOf<TerminalSession>()
    var selected by mutableIntStateOf(0)
    private var counter = 0

    init {
        add()
    }

    fun add(): TerminalSession {
        counter++
        // Lệnh `init` chỉ chạy ở phiên đầu tiên.
        val s = TerminalSession(context.applicationContext, counter, cwd, initCmd) { finished ->
            // Gọi từ luồng nền: việc đóng phiên (đổi danh sách hiển thị) chạy ở luồng chính.
            Handler(Looper.getMainLooper()).post { close(sessions.indexOf(finished)) }
        }
        initCmd = null
        sessions += s
        selected = sessions.size - 1
        return s
    }

    /** Đóng mọi phiên (shell bị đóng PTY) và bỏ nhóm khỏi bộ nhớ; giao diện sẽ tự thoát trang. */
    fun closeAll() {
        sessions.toList().forEach { it.close() }
        sessions.clear()
        selected = 0
        TerminalSessions.remove(key)
    }

    /** Đóng phiên thứ [index]; còn phiên khác thì chuyển sang phiên gần nhất, hết phiên thì trả false (đóng màn hình). */
    fun close(index: Int): Boolean {
        if (index !in sessions.indices) return sessions.isNotEmpty()
        sessions.removeAt(index).close()
        if (sessions.isEmpty()) {
            TerminalSessions.remove(key)
            return false
        }
        if (index < selected) selected--
        selected = selected.coerceIn(0, sessions.size - 1)
        return true
    }
}

/** Các nhóm phiên đang giữ trong bộ nhớ, theo khóa (menu: "menu"; type: "type:<id>"). */
object TerminalSessions {
    private val map = HashMap<String, TerminalGroup>()

    @Synchronized
    fun get(context: Context, key: String, cwd: String, initCmd: String?): TerminalGroup =
        map.getOrPut(key) { TerminalGroup(context.applicationContext, key, cwd, initCmd) }

    @Synchronized
    fun remove(key: String) {
        map.remove(key)
    }

    /** Khóa của các nhóm đang có (thứ tự mở). */
    @Synchronized
    fun keys(): List<String> = map.keys.toList()

    /** Tổng số phiên ở mọi nhóm (kể cả phiên shell đã thoát đang chờ Enter). */
    @Synchronized
    fun total(): Int = map.values.sumOf { it.sessions.size }

    /** Số phiên đang chạy ở mọi nhóm (xem [TerminalSession.running]). */
    @Synchronized
    fun running(): Int = map.values.sumOf { g -> g.sessions.count { it.running } }

    /** Đóng mọi phiên của mọi nhóm (nút "Đóng tất cả" của thông báo giữ nền). Gọi ở luồng chính. */
    fun closeAll() {
        val groups = synchronized(this) { map.values.toList() }
        groups.forEach { it.closeAll() }
    }
}
