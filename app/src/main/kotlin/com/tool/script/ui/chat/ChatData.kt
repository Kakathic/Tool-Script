package com.tool.script.ui.chat

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tool.script.R
import com.tool.script.config.Item
import com.tool.script.executor.ExecResult
import com.tool.script.executor.ExecutorManager
import com.tool.script.util.AnsiTerminal
import com.tool.script.util.ShellText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

// Dữ liệu và bộ chạy của trang Chat (type = "chat"): nhóm phiên theo thẻ, mỗi phiên một CHAT_ID chạy script riêng.

/** Công tắc trong menu của trang chat (mục con `switch` / `checkbox` của thẻ `chat`); giá trị truyền cho script qua biến môi trường `id`. */
class ChatToggle(val id: String, val title: String, val desc: String?, val default: Boolean)

/** Khai báo của một thẻ `chat` (đọc từ [Item]); lưu được thành JSON để mở lại trang từ thông báo. */
class ChatDef(
    val key: String,
    val title: String,
    val greeting: String?,
    val script: String,
    val foldStderr: Boolean,
    val toggles: List<ChatToggle>,
) {
    fun toJson(): String = JSONObject().apply {
        put("key", key)
        put("title", title)
        put("greeting", greeting.orEmpty())
        put("script", script)
        put("fold", foldStderr)
        put(
            "toggles",
            JSONArray().also { array ->
                toggles.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("desc", it.desc.orEmpty()).put("default", it.default)) }
            },
        )
    }.toString()

    companion object {
        fun from(item: Item): ChatDef = ChatDef(
            key = "type:" + (item.id ?: item.title),
            title = item.title,
            greeting = item.greeting,
            script = item.script.orEmpty(),
            foldStderr = item.foldStderr,
            toggles = item.children.mapNotNull { child ->
                val id = child.id ?: return@mapNotNull null
                ChatToggle(id, child.title, child.desc, child.default?.trim()?.lowercase() in setOf("1", "true", "on"))
            },
        )

        fun fromJson(text: String): ChatDef? = runCatching {
            val o = JSONObject(text)
            val array = o.optJSONArray("toggles") ?: JSONArray()
            ChatDef(
                key = o.getString("key"),
                title = o.getString("title"),
                greeting = o.optString("greeting").takeIf { it.isNotEmpty() },
                script = o.getString("script"),
                foldStderr = o.optBoolean("fold", true),
                toggles = (0 until array.length()).map { i ->
                    val t = array.getJSONObject(i)
                    ChatToggle(t.getString("id"), t.getString("title"), t.optString("desc").takeIf { it.isNotEmpty() }, t.optBoolean("default"))
                },
            )
        }.getOrNull()
    }
}

/**
 * Một lượt trong phiên: câu hỏi của người dùng ([user] = true, chữ ở [text]) hoặc câu trả lời của script.
 * Câu trả lời: [answer] là stdout, [log] là stderr (tiến trình); cả hai qua [AnsiTerminal] nên có màu ANSI và chữ ghi đè bằng `\r`.
 */
class ChatMessage(val user: Boolean) {
    var text by mutableStateOf("")
    val answer = AnsiTerminal(MAX_ROWS)
    val log = AnsiTerminal(MAX_ROWS)

    /** Tăng sau mỗi lần [answer] / [log] đổi để giao diện vẽ lại. */
    var rev by mutableIntStateOf(0)
        private set
    var running by mutableStateOf(false)

    /** Thời điểm bắt đầu chạy (ms); [elapsedMs] chốt thời gian chạy khi script thoát (khôi phục từ tệp thì chỉ có [elapsedMs]). */
    var startedAt = 0L
    var elapsedMs by mutableLongStateOf(0L)
    var failed by mutableStateOf(false)
    var note by mutableStateOf<String?>(null)

    /** Tin của người dùng gửi vào hộp thư của phiên khi script đang chạy (không phải một lượt hỏi mới). */
    var inbox by mutableStateOf(false)

    fun writeAnswer(chunk: String) {
        answer.write(chunk)
        rev++
    }

    fun writeLog(chunk: String) {
        log.write(chunk)
        rev++
    }

    companion object {
        const val MAX_ROWS = 4000
    }
}

/** Idle: rảnh. Running: script đang chạy, chưa có câu trả lời. Locked: đã có câu trả lời nhưng script chưa thoát (agent còn ghi nhớ), chưa cho gửi tiếp. */
enum class ChatPhase { Idle, Running, Locked }

class ChatSession(val chatId: String, name: String) {
    var name by mutableStateOf(name)

    /** true khi tên đã tự đặt từ câu hỏi đầu hoặc do người dùng đổi: không tự đổi nữa. */
    var named = false
    val messages = mutableStateListOf<ChatMessage>()
    var phase by mutableStateOf(ChatPhase.Idle)
    var unread by mutableStateOf(false)

    /** Nút Hủy dùng được. Tắt tạm khi đã có câu trả lời (script sắp thoát); bật lại nếu script kẹt quá [ChatGroup.UNLOCK_MS]. */
    var cancelOpen by mutableStateOf(true)
    var lastActive by mutableLongStateOf(System.currentTimeMillis())
    internal var job: Job? = null

    /** Tin đã ghi vào hộp thư của lượt đang chạy: (tên tệp, nội dung). Script thoát mà tệp còn nguyên thì gửi thành lượt hỏi mới. */
    internal val pendingInbox = ArrayList<Pair<String, String>>()
    val busy: Boolean get() = phase != ChatPhase.Idle
}

/** Đọc phần mới thêm của tệp stderr, giữ lại byte UTF-8 còn dở ở cuối cho lần đọc sau. */
private class FileTail(private val file: File) {
    private var offset = 0L
    private val carry = ByteArrayOutputStream()

    @Synchronized
    fun readNew(): String {
        if (!file.exists()) return ""
        val bytes = try {
            RandomAccessFile(file, "r").use { raf ->
                val length = raf.length()
                if (length < offset) offset = 0L
                if (length == offset) return ""
                val buffer = ByteArray((length - offset).coerceAtMost(1L shl 20).toInt())
                raf.seek(offset)
                val n = raf.read(buffer)
                if (n <= 0) return ""
                offset += n
                buffer.copyOf(n)
            }
        } catch (_: java.io.IOException) {
            return ""
        }
        carry.write(bytes)
        val all = carry.toByteArray()
        val keep = incompleteTail(all)
        carry.reset()
        if (keep > 0) carry.write(all, all.size - keep, keep)
        return String(all, 0, all.size - keep, Charsets.UTF_8)
    }

    /** Số byte ở cuối là phần đầu của một ký tự UTF-8 chưa đủ byte. */
    private fun incompleteTail(b: ByteArray): Int {
        var i = b.size - 1
        var back = 0
        while (i >= 0 && back < 4) {
            val v = b[i].toInt() and 0xFF
            if (v and 0xC0 == 0x80) {
                i--
                back++
                continue
            }
            val need = when {
                v and 0x80 == 0 -> 1
                v and 0xE0 == 0xC0 -> 2
                v and 0xF0 == 0xE0 -> 3
                v and 0xF8 == 0xF0 -> 4
                else -> 1
            }
            return if (back + 1 < need) back + 1 else 0
        }
        return 0
    }
}

/** Nhóm phiên của một thẻ `chat`. Phiên nằm trong bộ nhớ app (còn khi đóng trang) và lưu ra tệp (còn khi khởi động lại app). */
class ChatGroup(private val app: Context, var def: ChatDef) {
    val sessions = mutableStateListOf<ChatSession>()
    var selectedId by mutableStateOf("")

    /** Trang đang hiện trước mắt người dùng (Activity đã RESUMED): phiên đang xem không đánh dấu chưa đọc và không bắn thông báo. */
    @Volatile
    var watching = false

    private val scope get() = ChatManager.scope
    private val prefs = app.getSharedPreferences("chat", Context.MODE_PRIVATE)
    private val toggles = mutableStateMapOf<String, Boolean>()

    /** Thư mục dữ liệu của cả nhóm (đưa cho script qua `CACHE_DIR`): mỗi phiên một thư mục con theo `CHAT_ID`; `notes.md` và `lessons.md` của agent dùng chung ở đây. */
    val baseDir: File = File(app.getExternalFilesDir(null) ?: app.filesDir, "chat/" + safeName(def.key))
    private val storeFile = File(app.filesDir, "chat/" + safeName(def.key) + ".json")

    init {
        def.toggles.forEach { toggles[it.id] = prefs.getBoolean(toggleKey(it.id), it.default) }
        load()
        if (sessions.isEmpty()) create()
        if (sessions.none { it.chatId == selectedId }) selectedId = sessions.first().chatId
    }

    val current: ChatSession get() = sessions.firstOrNull { it.chatId == selectedId } ?: sessions.first()

    /** Phiên sắp theo hoạt động gần nhất lên đầu. */
    fun sorted(): List<ChatSession> = sessions.sortedByDescending { it.lastActive }

    private fun toggleKey(id: String) = "t:" + def.key + ":" + id

    fun toggle(id: String): Boolean = toggles[id] ?: false

    fun setToggle(id: String, value: Boolean) {
        toggles[id] = value
        prefs.edit().putBoolean(toggleKey(id), value).apply()
    }

    fun select(session: ChatSession) {
        selectedId = session.chatId
        session.unread = false
    }

    fun create(): ChatSession {
        var id: String
        do {
            // 10 chữ số, không bắt đầu bằng 0.
            id = (1_000_000_000L + (Math.random() * 9_000_000_000L).toLong()).toString()
        } while (sessions.any { it.chatId == id })
        val session = ChatSession(id, "")
        session.name = uniqueName(session, app.getString(R.string.chat_session_default))
        sessions.add(session)
        selectedId = id
        save()
        return session
    }

    fun rename(session: ChatSession, name: String) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) return
        session.name = uniqueName(session, clean)
        session.named = true
        save()
    }

    /** Đóng phiên: dừng script nếu đang chạy, xóa lịch sử và thư mục của phiên; đóng phiên cuối thì tự tạo phiên trống mới. */
    fun close(session: ChatSession) {
        session.job?.cancel()
        val dir = File(baseDir, session.chatId)
        sessions.remove(session)
        if (sessions.isEmpty()) {
            create()
        } else if (selectedId == session.chatId) {
            selectedId = sorted().first().chatId
        }
        save()
        // Xóa bằng chính trình thực thi của app: thư mục do script chạy root tạo ra thì app thường không xóa được.
        if (session.chatId.all { it.isDigit() }) {
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { ExecutorManager.current.exec("rm -rf " + ShellText.quote(dir.path), 30) } }
            }
        }
    }

    private fun uniqueName(session: ChatSession, base: String): String {
        val others = sessions.filter { it !== session }.map { it.name }.toSet()
        if (base !in others) return base
        var n = 2
        while ("$base ($n)" in others) n++
        return "$base ($n)"
    }

    private fun autoName(session: ChatSession, text: String) {
        if (session.named) return
        session.named = true
        val first = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (first.isEmpty()) return
        val base = if (first.length > NAME_MAX) first.take(NAME_MAX).trimEnd() + "…" else first
        session.name = uniqueName(session, base)
    }

    /** Gửi một tin: rảnh thì chạy script cho lượt hỏi mới, đang chạy thì ghi vào hộp thư của phiên, đã có câu trả lời mà script chưa thoát thì bỏ qua. */
    fun send(session: ChatSession, raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        when (session.phase) {
            ChatPhase.Locked -> Unit
            ChatPhase.Running -> toInbox(session, text)
            ChatPhase.Idle -> start(session, text, echo = true)
        }
    }

    /** Dừng script của phiên (nút Hủy). Cả cây tiến trình bị giết bởi trình thực thi. */
    fun stop(session: ChatSession) {
        if (session.cancelOpen) session.job?.cancel()
    }

    fun stopAll() {
        sessions.forEach { it.job?.cancel() }
    }

    private fun toInbox(session: ChatSession, text: String) {
        val message = ChatMessage(true)
        message.text = text
        message.inbox = true
        session.messages.add(message)
        val name = "msg_" + System.currentTimeMillis() + "_" + session.messages.size + ".txt"
        session.pendingInbox.add(name to text)
        val dir = File(baseDir, session.chatId + "/inbox")
        val tmp = File(dir, "$name.tmp")
        val command = "umask 000; mkdir -p ${q(dir)} && printf '%s' ${ShellText.quote(text)} > ${q(tmp)} && mv ${q(tmp)} ${q(File(dir, name))}"
        scope.launch { runCatching { ExecutorManager.current.exec(command, 15) } }
        save()
    }

    private fun q(file: File) = ShellText.quote(file.path)

    private fun start(session: ChatSession, text: String, echo: Boolean) {
        if (echo) {
            val ask = ChatMessage(true)
            ask.text = text
            session.messages.add(ask)
        }
        val reply = ChatMessage(false)
        reply.running = true
        reply.startedAt = System.currentTimeMillis()
        session.messages.add(reply)
        autoName(session, text)
        session.phase = ChatPhase.Running
        session.cancelOpen = true
        session.unread = false
        session.lastActive = System.currentTimeMillis()
        save()
        ChatService.start(app)
        session.job = scope.launch { runTurn(session, reply, text) }
    }

    private suspend fun runTurn(session: ChatSession, reply: ChatMessage, text: String) {
        val dir = File(baseDir, session.chatId)
        val errFile = File(dir, "stderr.log")
        val tail = FileTail(errFile)
        var tailJob: Job? = null
        var result: ExecResult? = null
        var cancelled = false
        try {
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                runCatching { errFile.writeText("") }
                runCatching { errFile.setReadable(true, false) }
                runCatching { errFile.setWritable(true, false) }
            }
            val vars = LinkedHashMap<String, String>()
            vars["TASK"] = text
            vars["CHAT_ID"] = session.chatId
            vars["CACHE_DIR"] = baseDir.path
            vars["CHAT_DIR"] = dir.path
            vars["CHAT_INBOX"] = File(dir, "inbox").path
            def.toggles.forEach { vars[it.id] = if (toggle(it.id)) "1" else "0" }
            val body = ShellText.withEnv(def.script, vars)
            // stderr ghi ra tệp riêng (trình thực thi chỉ có một pipe): app đọc tiếp tệp này để hiện tiến trình, còn stdout là câu trả lời.
            val command = "umask 000\nmkdir -p ${q(File(dir, "inbox"))}\n(\n$body\n) 2>>${q(errFile)}"
            tailJob = scope.launch(Dispatchers.IO) {
                while (isActive) {
                    val chunk = tail.readNew()
                    if (chunk.isNotEmpty()) withContext(Dispatchers.Main) { reply.writeLog(chunk) }
                    delay(TAIL_MS)
                }
            }
            result = ExecutorManager.current.exec(command, null) { chunk ->
                scope.launch { onStdout(session, reply, chunk) }
            }
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        } catch (e: Exception) {
            reply.failed = true
            reply.note = e.message ?: e.toString()
        } finally {
            withContext(NonCancellable) { finish(session, reply, result, cancelled, tail, tailJob) }
        }
    }

    private fun onStdout(session: ChatSession, reply: ChatMessage, chunk: String) {
        reply.writeAnswer(chunk)
        if (session.phase == ChatPhase.Running && chunk.isNotBlank()) {
            // Có câu trả lời: stderr còn kết thúc muộn hơn (agent ghi nhớ), nên khóa gửi tiếp tới khi script thoát.
            session.phase = ChatPhase.Locked
            session.cancelOpen = false
            val job = session.job
            scope.launch {
                delay(UNLOCK_MS)
                if (session.phase == ChatPhase.Locked && session.job === job && job?.isActive == true) session.cancelOpen = true
            }
        }
    }

    private suspend fun finish(session: ChatSession, reply: ChatMessage, result: ExecResult?, cancelled: Boolean, tail: FileTail, tailJob: Job?) {
        tailJob?.cancelAndJoin()
        val rest = withContext(Dispatchers.IO) { tail.readNew() }
        if (rest.isNotEmpty()) reply.writeLog(rest)
        reply.running = false
        reply.elapsedMs = System.currentTimeMillis() - reply.startedAt
        when {
            cancelled -> reply.note = app.getString(R.string.chat_stopped)
            result != null && (result.code != 0 || result.timedOut) -> {
                reply.failed = true
                reply.note = app.getString(R.string.chat_exit_code, result.code)
            }
            reply.note == null && reply.answer.plainText().isBlank() -> reply.note = app.getString(R.string.chat_no_answer)
        }
        session.phase = ChatPhase.Idle
        session.cancelOpen = true
        session.job = null
        session.lastActive = System.currentTimeMillis()
        val seen = watching && selectedId == session.chatId
        if (!seen) session.unread = true
        // Tin gửi vào hộp thư mà agent chưa kịp đọc (script thoát trước): gửi lại thành lượt hỏi mới để không mất tin.
        val pending = session.pendingInbox.toList()
        session.pendingInbox.clear()
        var leftover = ""
        if (pending.isNotEmpty()) {
            val inbox = File(baseDir, session.chatId + "/inbox")
            val listing = runCatching { ExecutorManager.current.exec("ls -1 ${q(inbox)} 2>/dev/null", 15).output.lines().map { it.trim() }.toSet() }.getOrDefault(emptySet())
            val left = pending.filter { it.first in listing }
            if (left.isNotEmpty()) {
                leftover = left.joinToString("\n\n") { it.second }
                runCatching { ExecutorManager.current.exec("rm -f " + left.joinToString(" ") { q(File(inbox, it.first)) }, 15) }
            }
        }
        save()
        if (!seen && !cancelled) ChatManager.notifyDone(app, this, session)
        if (leftover.isNotEmpty() && !cancelled) scope.launch { start(session, leftover, echo = false) }
    }

    // ---- Lưu trữ ----

    fun save() {
        val root = JSONObject().put("selected", selectedId)
        val array = JSONArray()
        sessions.forEach { s ->
            val messages = JSONArray()
            s.messages.forEach { m ->
                messages.put(
                    JSONObject()
                        .put("user", m.user)
                        .put("text", if (m.user) m.text else m.answer.plainText())
                        .put("log", if (m.user) "" else m.log.plainText().takeLast(LOG_SAVE_CHARS))
                        .put("ms", m.elapsedMs)
                        .put("failed", m.failed)
                        .put("note", m.note.orEmpty())
                        .put("inbox", m.inbox),
                )
            }
            array.put(
                JSONObject().put("id", s.chatId).put("name", s.name).put("named", s.named).put("active", s.lastActive).put("messages", messages),
            )
        }
        root.put("sessions", array)
        val text = root.toString()
        scope.launch(Dispatchers.IO) {
            runCatching {
                storeFile.parentFile?.mkdirs()
                val tmp = File(storeFile.path + ".tmp")
                tmp.writeText(text)
                tmp.renameTo(storeFile)
            }
        }
    }

    private fun load() {
        val root = runCatching { JSONObject(storeFile.readText()) }.getOrNull() ?: return
        selectedId = root.optString("selected")
        val array = root.optJSONArray("sessions") ?: return
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val session = ChatSession(o.optString("id"), o.optString("name"))
            if (session.chatId.isEmpty()) continue
            session.named = o.optBoolean("named")
            session.lastActive = o.optLong("active", session.lastActive)
            val messages = o.optJSONArray("messages") ?: JSONArray()
            for (j in 0 until messages.length()) {
                val m = messages.optJSONObject(j) ?: continue
                val message = ChatMessage(m.optBoolean("user"))
                if (message.user) {
                    message.text = m.optString("text")
                } else {
                    message.writeAnswer(m.optString("text"))
                    message.writeLog(m.optString("log"))
                }
                message.elapsedMs = m.optLong("ms")
                message.failed = m.optBoolean("failed")
                message.note = m.optString("note").takeIf { it.isNotEmpty() }
                message.inbox = m.optBoolean("inbox")
                session.messages.add(message)
            }
            sessions.add(session)
        }
    }

    companion object {
        const val UNLOCK_MS = 60_000L
        private const val TAIL_MS = 200L
        private const val NAME_MAX = 24
        private const val LOG_SAVE_CHARS = 20_000

        private fun safeName(key: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray())
            return digest.take(6).joinToString("") { "%02x".format(it) }
        }
    }
}
