package com.tool.script.ui.files

import com.tool.script.executor.ExecResult
import com.tool.script.executor.ExecutorManager
import com.tool.script.util.ShellText
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

/**
 * Thao tác tệp bằng lệnh hệ thống qua trình thực thi của app (su, ROM, adb...), dùng cho mục `java.io.File` không ghi / đọc được (thư mục cần root).
 * Mọi hàm chặn luồng gọi (nơi gọi đã ở luồng nền). Hàm ghi trả null khi xong, không thì nội dung lỗi của lệnh (stderr gộp vào đầu ra).
 */
internal object FileShell {
    private const val TIMEOUT_SEC = 300

    private fun q(file: File) = ShellText.quote(file.absolutePath)

    /** Ghi lên [file] (tạo, xóa, đổi tên) cần shell: thư mục chứa không ghi được, hoặc là thư mục không đọc được. */
    fun needsWrite(file: File): Boolean {
        val parent = file.parentFile ?: return true
        return !parent.canWrite() || (file.isDirectory && !file.canRead())
    }

    /** Đọc nguồn [file] cần shell: không đọc / duyệt được bằng `java.io.File`. */
    fun needsRead(file: File): Boolean = !file.canRead() || (file.isDirectory && !file.canExecute())

    fun exec(command: String): ExecResult = try {
        runBlocking { ExecutorManager.current.exec("{\n$command\n} 2>&1", TIMEOUT_SEC) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ExecResult(-1, e.message ?: e.javaClass.simpleName)
    }

    fun run(command: String): String? {
        val r = exec(command)
        if (r.ok) return null
        val text = r.output.trim().lines().take(4).joinToString("\n").take(400)
        return when {
            r.timedOut -> "timeout"
            text.isNotEmpty() -> text
            else -> "exit ${r.code}"
        }
    }

    fun exists(file: File): Boolean = exec("[ -e ${q(file)} ] || [ -L ${q(file)} ]").ok

    /** Thư mục thật (không phải liên kết mềm tới thư mục). */
    fun isDir(file: File): Boolean = exec("[ -d ${q(file)} ] && [ ! -L ${q(file)} ]").ok

    fun mkdir(file: File): String? = run("mkdir ${q(file)}")

    fun touch(file: File): String? = run("touch ${q(file)}")

    fun mv(src: File, dest: File): String? = run("mv ${q(src)} ${q(dest)}")

    fun rm(file: File): String? = run("rm -rf ${q(file)}")

    /** Chép / chuyển [src] thành [target] (chưa tồn tại); [merge] thì gộp nội dung [src] vào thư mục có sẵn [target]. */
    fun transfer(src: File, target: File, move: Boolean, merge: Boolean): String? = when {
        merge -> run("cp -a ${q(src)}/. ${q(target)}/" + if (move) " && rm -rf ${q(src)}" else "")
        move -> run("mv -f ${q(src)} ${q(target)}")
        else -> run("cp -a ${q(src)} ${q(target)}")
    }
}
