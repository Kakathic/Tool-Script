package com.tool.script.ui.files

import com.tool.script.executor.ExecutorManager
import com.tool.script.util.ShellText
import java.io.File
import kotlinx.coroutines.CancellationException

/** Đọc / đổi SELinux, quyền và chủ sở hữu bằng lệnh hệ thống (ls -Z, chmod, chown, chcon) qua trình thực thi của app (su, ROM, adb...). */
internal object FileAttrs {
    private const val TIMEOUT_SEC = 30

    /** Ngữ cảnh SELinux của [file] (`ls -dZ`); không đọc được hoặc máy không có SELinux thì null. */
    suspend fun selinux(file: File): String? {
        val result = try {
            ExecutorManager.current.exec(ShellText.silenceStderr("ls -dZ ${ShellText.quote(file.absolutePath)}"), TIMEOUT_SEC)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        if (!result.ok) return null
        val token = result.output.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.substringBefore(' ') ?: return null
        return token.takeIf { it.count { c -> c == ':' } >= 2 }
    }

    /** Đổi quyền sang [octal] (vd 0644); [recursive] áp dụng cả bên trong. Trả null khi xong, không thì dòng lỗi. */
    suspend fun chmod(file: File, octal: String, recursive: Boolean): String? =
        run("chmod ${flag(recursive)}$octal ${ShellText.quote(file.absolutePath)}")

    /** Đổi chủ sở hữu thành [owner]:[group] (số hoặc tên). */
    suspend fun chown(file: File, owner: String, group: String, recursive: Boolean): String? =
        run("chown ${flag(recursive)}${ShellText.quote("$owner:$group")} ${ShellText.quote(file.absolutePath)}")

    /** Đổi ngữ cảnh SELinux thành [context]. */
    suspend fun chcon(file: File, context: String, recursive: Boolean): String? =
        run("chcon ${flag(recursive)}${ShellText.quote(context)} ${ShellText.quote(file.absolutePath)}")

    private fun flag(recursive: Boolean) = if (recursive) "-R " else ""

    private suspend fun run(command: String): String? {
        val result = try {
            ExecutorManager.current.exec(command, TIMEOUT_SEC)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return e.message ?: "error"
        }
        if (result.ok) return null
        if (result.timedOut) return "timeout"
        return result.output.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "exit ${result.code}"
    }
}
