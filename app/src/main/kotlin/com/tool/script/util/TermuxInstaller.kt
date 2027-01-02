package com.tool.script.util

import android.content.Context
import android.system.Os
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * Cài môi trường Termux đóng sẵn trong APK (`assets/lib/<abi>/bootstrap.zip`, CI tải về từ Tool-Script-Packages) vào `files/usr`.
 * Chạy bằng quyền app lúc khởi động. Đã có `usr/bin/bash` thì không đụng tới, để giữ các gói người dùng đã cài.
 * Kiến trúc không có bootstrap thì bỏ qua (app dùng busybox).
 */
object TermuxInstaller {

    const val ASSET_NAME = "bootstrap.zip"

    /** Bootstrap được build cho đúng tên gói này, đường dẫn đã gắn cứng trong các tệp chạy. */
    private const val BOOTSTRAP_PACKAGE = "com.tool.script"
    private const val SECOND_STAGE = "etc/termux/termux-bootstrap/second-stage/termux-bootstrap-second-stage.sh"
    private const val MODE_700 = 448 // 0700 (hệ bát phân)

    fun needsInstall(context: Context): Boolean {
        val abi = Util.abi()
        if (ASSET_NAME !in context.assets.list("lib/$abi").orEmpty()) return false
        val files = context.filesDir.absolutePath
        // Người dùng phụ, hồ sơ công việc hoặc app đã đổi tên gói có đường dẫn khác, bootstrap không chạy được.
        if (context.packageName != BOOTSTRAP_PACKAGE) return false
        if (files != "/data/user/0/$BOOTSTRAP_PACKAGE/files" && files != "/data/data/$BOOTSTRAP_PACKAGE/files") return false
        return pending(context).exists() || !File(Util.prefixDir(context), "bin/bash").exists()
    }

    /** Đánh dấu đang cài dở: app bị tắt giữa chừng thì lần sau cài lại. */
    private fun pending(context: Context): File = File(context.filesDir, ".bootstrap-pending")

    /** Ném ngoại lệ nếu cài lỗi; [log] nhận từng dòng đầu ra của bước thiết lập. */
    fun install(context: Context, log: (String) -> Unit) {
        val prefix = Util.prefixDir(context)
        val staging = File(context.filesDir, "usr-staging")
        Util.deleteTree(staging)
        try {
            extract(context, staging)
            if (!File(staging, "bin/bash").isFile) throw IOException("bootstrap: missing bin/bash")
            pending(context).createNewFile()
            Util.deleteTree(prefix)
            if (!staging.renameTo(prefix)) throw IOException("bootstrap: cannot rename ${staging.name}")
            File(prefix, "tmp").mkdirs()
            secondStage(context, prefix, log)
            pending(context).delete()
        } catch (e: Exception) {
            Util.deleteTree(staging)
            if (pending(context).exists()) Util.deleteTree(prefix)
            throw e
        }
    }

    private fun extract(context: Context, staging: File) {
        val root = staging.apply { mkdirs() }.canonicalPath + "/"
        val links = mutableListOf<Pair<String, String>>()
        ZipInputStream(context.assets.open("lib/${Util.abi()}/$ASSET_NAME").buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (name == "SYMLINKS.txt") {
                    // Mỗi dòng: đích←đường-dẫn-liên-kết
                    zip.readBytes().toString(Charsets.UTF_8).lineSequence().forEach { line ->
                        val parts = line.split('←')
                        if (parts.size == 2) links += parts[0] to parts[1]
                    }
                    continue
                }
                val out = File(staging, name)
                if (!out.canonicalPath.startsWith(root)) throw IOException("bootstrap: bad entry $name")
                if (entry.isDirectory) {
                    out.mkdirs()
                    continue
                }
                out.parentFile?.mkdirs()
                out.outputStream().use { zip.copyTo(it) }
                if (isExecutable(name)) Os.chmod(out.path, MODE_700)
            }
        }
        if (links.isEmpty()) throw IOException("bootstrap: missing SYMLINKS.txt")
        for ((target, link) in links) {
            val file = File(staging, link)
            file.parentFile?.mkdirs()
            Os.symlink(target, file.path)
        }
    }

    private fun isExecutable(name: String): Boolean =
        name.startsWith("bin/") || name.startsWith("libexec/") || name.startsWith("lib/apt/") ||
            (name.startsWith("var/lib/dpkg/info/") && (name.endsWith("inst") || name.endsWith("rm")))

    private fun secondStage(context: Context, prefix: File, log: (String) -> Unit) {
        val script = File(prefix, SECOND_STAGE)
        if (!script.isFile) return
        val builder = ProcessBuilder(File(prefix, "bin/bash").path, script.path).redirectErrorStream(true)
        builder.environment().apply {
            put("PREFIX", prefix.path)
            put("TMPDIR", File(prefix, "tmp").path)
            put("HOME", Util.homeDir(context).path)
            put("PATH", "${prefix.path}/bin:${get("PATH").orEmpty()}")
        }
        val process = builder.start()
        process.inputStream.bufferedReader().forEachLine { if (it.isNotBlank()) log(it.trim()) }
        val code = process.waitFor()
        if (code != 0) throw IOException("bootstrap: second stage exit $code")
    }
}
