package com.tool.script.util

import com.tool.script.R
import android.content.Context
import android.content.res.AssetManager
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.IOException

/**
 * Chép các thư mục cần thiết trong assets ([INCLUDED]) ra thư mục riêng của app:
 * - `assets/scripts/...` -> `files/scripts/...` (xem [Util.scriptsDir]): `init.sh`, và `env.sh` do EnvFile ghi.
 * - `assets/bin/...` -> `$BIN_DIR/...` (`files/usr/bin`, xem [Util.binDir]).
 * - `assets/wrappers/...` -> `files/wrappers/...`: đứng trước `$BIN_DIR` trong PATH; tách riêng để `pkg upgrade` không ghi đè.
 * - `assets/lib/<abi>/lib<tên>.so` -> `$BIN_DIR/<tên>` (vd busybox); chỉ chép ABI đang chạy của app ([Util.abi]).
 * Chạy lúc khởi động, sau TermuxInstaller và trước `init.sh` (xem Boot).
 *
 * - Tệp trong `$BIN_DIR` được `chmod 777`, còn lại `chmod 700`.
 * - Không ghi tệp đánh dấu: tệp đã chép mang `lastModified` = thời điểm cập nhật app; trùng thì bỏ qua, lệch hoặc mất thì chép lại.
 * - Ghi ra tệp tạm rồi đổi tên để không dính lỗi "text file busy" khi tệp cũ đang chạy.
 */
object AssetInstaller {

    /** Thư mục ở gốc assets được chép; thư mục khác (configs, images, webkit...) bỏ qua. Thêm tên vào đây khi cần thêm thư mục. */
    private val INCLUDED = setOf("scripts", "bin", "lib", "wrappers")

    /** Đường dẫn (tính từ gốc assets), tệp hoặc thư mục nằm trong [INCLUDED], không chép. */
    private val EXCLUDED = setOf(
        "scripts/env.sh", // có key @KEY@: EnvFile thay key rồi tự ghi ra files/scripts/env.sh
    )

    private const val MODE_700 = 448 // 0700 (hệ bát phân)
    private const val MODE_777 = 511 // 0777 (hệ bát phân)

    /** [copied] = số tệp vừa chép, [total] = số tệp cần có, [failed] = lỗi kèm lý do. */
    class Result(val copied: Int, val total: Int, val failed: List<String>)

    fun install(context: Context): Result {
        val assets = context.assets
        val sources = mutableListOf<String>()
        walk(assets, "", Util.abi(), sources)

        val stamp = lastUpdate(context)
        var copied = 0
        val failed = mutableListOf<String>()
        for (path in sources) {
            val dest = destination(context, path)
            if (stamp != 0L && dest.isFile && dest.lastModified() / 1000 == stamp / 1000) {
                chmod(path, dest)
                continue
            }
            try {
                val dir = dest.parentFile ?: continue
                dir.mkdirs()
                val tmp = File(dir, ".${dest.name}.tmp")
                assets.open(path).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                chmod(path, tmp)
                if (stamp != 0L) tmp.setLastModified(stamp)
                if (!tmp.renameTo(dest)) {
                    tmp.delete()
                    throw IOException(AppText.get(R.string.asset_rename_failed))
                }
                copied++
            } catch (e: Exception) {
                failed += "$path: ${e.message ?: e}"
            }
        }
        return Result(copied, sources.size, failed)
    }

    /**
     * Bản cũ để `home` và `scripts` trong `no_backup`: chuyển dữ liệu người dùng sang `files/home`, bỏ công cụ và script mà app tự chép lại được.
     * Không ghi đè tệp đã có ở chỗ mới (tệp đó được giữ lại ở chỗ cũ).
     */
    fun migrate(context: Context) {
        File(Util.binDir(context), "tpkg").delete() // đã thay bằng wrappers/pkg
        Util.deleteTree(File(context.noBackupFilesDir, "scripts"))
        val old = File(context.noBackupFilesDir, "home")
        if (!old.isDirectory) return
        val appTools = context.assets.list("bin").orEmpty().toSet() + "busybox"
        File(old, "bin").listFiles()?.forEach { if (it.name in appTools || isLink(it)) it.delete() }
        File(old, "lib/${Util.abi()}/libbusybox.so").delete()
        // Bỏ các thư mục đã rỗng (delete không xóa thư mục còn tệp).
        listOf("bin", "lib/${Util.abi()}", "lib").forEach { File(old, it).delete() }
        merge(old, Util.homeDir(context))
    }

    private fun isLink(file: File): Boolean =
        runCatching { OsConstants.S_ISLNK(Os.lstat(file.path).st_mode) }.getOrDefault(false)

    private fun merge(from: File, to: File) {
        from.listFiles()?.forEach { child ->
            val dest = File(to, child.name)
            val exists = isLink(dest) || dest.exists()
            if (!exists) child.renameTo(dest)
            else if (child.isDirectory && !isLink(child) && dest.isDirectory) merge(child, dest)
        }
        from.delete() // chỉ xóa được khi đã rỗng
    }

    private fun chmod(path: String, file: File) {
        Os.chmod(file.absolutePath, if (path.startsWith("bin/") || path.startsWith("lib/")) MODE_777 else MODE_700)
    }

    private fun destination(context: Context, path: String): File = when {
        path.startsWith("scripts/") -> File(Util.scriptsDir(context), path.removePrefix("scripts/"))
        path.startsWith("wrappers/") -> File(context.filesDir, path)
        path.startsWith("bin/") -> File(Util.binDir(context), path.removePrefix("bin/"))
        else -> File(Util.binDir(context), path.substringAfterLast('/').removePrefix("lib").removeSuffix(".so"))
    }

    /** Liệt kê mọi tệp dưới [dir] (đệ quy) vào [out]: ở gốc chỉ lấy thư mục trong [INCLUDED], bỏ mục loại trừ, bootstrap (TermuxInstaller lo) và `lib/<abi>` khác [abi]. */
    private fun walk(assets: AssetManager, dir: String, abi: String, out: MutableList<String>) {
        for (name in assets.list(dir).orEmpty()) {
            val path = if (dir.isEmpty()) name else "$dir/$name"
            if (dir.isEmpty() && name !in INCLUDED) continue
            if (path in EXCLUDED || name == TermuxInstaller.ASSET_NAME) continue
            if (dir == "lib" && name != abi) continue
            if (assets.list(path).orEmpty().isNotEmpty()) walk(assets, path, abi, out) else out += path
        }
    }

    /** Thời điểm cập nhật app (ms); 0 nếu không đọc được (khi đó luôn chép lại). */
    private fun lastUpdate(context: Context): Long =
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        } catch (_: Exception) {
            0L
        }
}
