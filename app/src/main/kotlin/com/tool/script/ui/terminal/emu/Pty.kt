package com.tool.script.ui.terminal.emu

import java.io.IOException

/** Cầu nối JNI tới pty.c (libtspty.so). */
object Pty {
    init {
        System.loadLibrary("tspty")
    }

    @JvmStatic
    @Throws(IOException::class)
    external fun nativeOpen(args: Array<String>, env: Array<String>, cwd: String?, rows: Int, cols: Int): IntArray

    @JvmStatic external fun nativeSetSize(fd: Int, rows: Int, cols: Int)

    @JvmStatic external fun nativeRead(fd: Int, buf: ByteArray, len: Int): Int

    @JvmStatic external fun nativeWrite(fd: Int, buf: ByteArray, off: Int, len: Int): Int

    @JvmStatic external fun nativeWaitFor(pid: Int): Int

    @JvmStatic external fun nativeSignal(pid: Int, sig: Int)

    @JvmStatic external fun nativeClose(fd: Int)
}

/** Một tiến trình chạy trong PTY. [read] chặn tới khi có dữ liệu, trả -1 khi hết. */
class PtyProcess private constructor(private val fd: Int, val pid: Int) {
    @Volatile
    private var closed = false

    fun read(buf: ByteArray): Int = if (closed) -1 else Pty.nativeRead(fd, buf, buf.size)

    fun write(data: ByteArray, off: Int = 0, len: Int = data.size) {
        if (!closed) Pty.nativeWrite(fd, data, off, len)
    }

    fun resize(rows: Int, cols: Int) {
        if (!closed) Pty.nativeSetSize(fd, rows, cols)
    }

    /** Chờ tiến trình kết thúc, trả mã thoát. */
    fun waitFor(): Int = Pty.nativeWaitFor(pid)

    fun signal(sig: Int) = Pty.nativeSignal(pid, sig)

    /** Đóng đầu master: shell nhận SIGHUP. Gọi sau khi luồng đọc đã kết thúc. */
    fun close() {
        if (closed) return
        closed = true
        Pty.nativeClose(fd)
    }

    companion object {
        const val SIGHUP = 1
        const val SIGKILL = 9
        const val SIGTERM = 15

        @Throws(IOException::class)
        fun start(args: List<String>, env: List<String>, cwd: String?, rows: Int, cols: Int): PtyProcess {
            val r = Pty.nativeOpen(args.toTypedArray(), env.toTypedArray(), cwd, rows, cols)
            return PtyProcess(r[0], r[1])
        }
    }
}
