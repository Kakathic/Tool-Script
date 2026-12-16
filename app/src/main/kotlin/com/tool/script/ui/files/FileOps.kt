package com.tool.script.ui.files

import android.system.Os
import android.system.OsConstants
import java.io.File
import com.tool.script.util.ShellText
import java.io.IOException
import java.security.MessageDigest

/** Một dòng trong danh sách của trình Quản lý file. [size] chỉ có nghĩa với tệp (thư mục để 0). [isLink]: mục là liên kết mềm ([isDir] đã đi theo liên kết). */
data class FileItem(val file: File, val name: String, val isDir: Boolean, val size: Long, val modified: Long, val isLink: Boolean = false) {
    val path: String get() = file.absolutePath
}

/** Khóa sắp xếp; thư mục luôn đứng trước tệp, khóa chỉ quyết định thứ tự trong từng nhóm (thư mục xếp theo [Size] thì theo tên). */
enum class FileSort(val key: String) {
    Name("name"),
    Date("date"),
    Size("size"),
    ;

    companion object {
        fun fromKey(key: String?): FileSort = entries.firstOrNull { it.key == key } ?: Name
    }
}

/** Thống kê một tập mục (không đi theo liên kết mềm): [files] tệp (kể cả liên kết), [dirs] thư mục (kể cả thư mục gốc được chọn), [bytes] tổng dung lượng, [unreadable] thư mục / mục không đọc được. */
data class FileStat(val files: Int, val dirs: Int, val bytes: Long, val unreadable: Int, val cancelled: Boolean = false)

/** Thuộc tính của một mục: [perms] dạng rwxr-xr-x, [octal] dạng 0755, chủ sở hữu [uid] / [gid], [linkTarget] nếu là liên kết mềm. Không đọc được thì để null / -1. */
data class FileDetail(val perms: String?, val octal: String?, val uid: Int, val gid: Int, val linkTarget: String?, val isLink: Boolean)

/** Mã băm của một tệp (chuỗi hex thường). */
data class FileChecksums(val md5: String, val sha1: String, val sha256: String)

/** Kết quả một lần thao tác nhiều mục: [failed] là tên các mục không làm được. */
data class FileOpResult(val done: Int, val failed: List<String>, val cancelled: Boolean = false, val errors: List<FileError> = emptyList())

/** Lý do một mục lỗi: [Shell] kèm [FileError.detail] là nội dung lỗi của lệnh hệ thống. */
enum class Reason { Shell, NoSource, Unreadable, DestReadOnly, IntoItself, Failed }

/** Lỗi của một mục trong thao tác nhiều mục. */
data class FileError(val name: String, val reason: Reason, val detail: String? = null)

/** Cách xử lý khi mục đích đã tồn tại: ghi đè (thư mục thì gộp, tệp trùng bị thay), ghi đè nhưng đổi bản cũ thành `.bak` trước (đã có `.bak` thì bị thay), giữ cả hai (mục mới đặt tên "tên (1)"), hoặc bỏ qua mục đó. */
enum class Conflict { Overwrite, OverwriteBackup, Rename, Skip }

/**
 * Thao tác tệp bằng `java.io.File` (không qua shell), dùng quyền "Truy cập tất cả tệp" đã xin lúc khởi động. Mọi hàm chạy trên luồng gọi,
 * nơi gọi đưa sang luồng nền. Mục cần root đi qua [FileShell] (lệnh hệ thống).
 */
object FileOps {
    private const val BUFFER_BYTES = 64 * 1024

    private const val EMULATED_ROOT = "/storage/emulated"

    // Dòng `stat -c '%F|%s|%Y|%n'`: loại, dung lượng, ngày sửa (giây), tên.
    private val LINK_LINE = Regex("""^@l\|(\d+)\|(.*)$""")
    private val STAT_LINE = Regex("""^([^|]+)\|(\d+)\|(\d+)\|(.*)$""")

    /** Liệt kê [dir]; null nếu không đọc được (không có quyền, không phải thư mục). */
    fun list(dir: File, sort: FileSort, ascending: Boolean, showHidden: Boolean): List<FileItem>? {
        val children = dir.listFiles() ?: return null
        val items = children.map { FileItem(it, it.name, it.isDirectory, if (it.isDirectory) 0L else it.length(), it.lastModified(), isLinkFile(it)) }
        return arrange(items, sort, ascending, showHidden)
    }

    /** Liên kết mềm: kiểu tệp của chính mục (lstat, không đi theo liên kết) là S_IFLNK. */
    private fun isLinkFile(file: File): Boolean = try {
        OsConstants.S_ISLNK(Os.lstat(file.absolutePath).st_mode)
    } catch (_: Exception) {
        false
    }

    /** Kết quả liệt kê bằng lệnh: [items] null khi lỗi, kèm [error] là nội dung lỗi của lệnh. */
    class ShellListing(val items: List<FileItem>?, val error: String?)

    /**
     * Liệt kê [dir] bằng lệnh `find` + `stat` qua trình thực thi của app (su, ROM, adb...) cho thư mục `java.io.File` không đọc được.
     * `stat -L -c '%F|%s|%Y|%n'` cho loại, dung lượng, ngày (giây) dạng số nên không phụ thuộc định dạng của `ls`; `-L` đi theo liên kết mềm
     * nên liên kết tới thư mục hiện là thư mục (liên kết hỏng không hiện).
     */
    fun listViaShell(dir: File, sort: FileSort, ascending: Boolean, showHidden: Boolean): ShellListing {
        val command = if (dir.absolutePath.trimEnd('/') == EMULATED_ROOT) {
            // /storage/emulated không cho liệt kê (kể cả root) nhưng vào / stat từng thư mục con được: lấy tên người dùng (toàn số) từ /data/media rồi kiểm tra từng cái.
            "if cd $EMULATED_ROOT; then\n" +
                "for n in 0 \$(ls /data/media 2>/dev/null); do\n" +
                "case \"\$n\" in ''|*[!0-9]*) continue;; esac\n" +
                "stat -L -c '%F|%s|%Y|%n' \"./\$n\" 2>/dev/null\n" +
                "done\ntrue\nelse\nfalse\nfi"
        } else {
            "if cd ${ShellText.quote(dir.absolutePath)}; then\n" +
                "find . -maxdepth 1 -mindepth 1 -exec stat -L -c '%F|%s|%Y|%n' {} + 2>/dev/null\n" +
                "find . -maxdepth 1 -mindepth 1 -type l -exec stat -c '@l|%Y|%n' {} + 2>/dev/null\n" +
                "true\nelse\nfalse\nfi"
        }
        val result = FileShell.exec(command)
        if (!result.ok) {
            val text = result.output.trim().lines().take(4).joinToString("\n").take(400)
            return ShellListing(null, if (result.timedOut) "timeout" else text.ifEmpty { "exit ${result.code}" })
        }
        // Dòng `@l|ngày|tên` là liên kết mềm (đo bằng stat không có -L); các dòng còn lại đã đi theo liên kết.
        val links = HashMap<String, Long>()
        val resolved = ArrayList<FileItem>()
        result.output.lineSequence().forEach { line ->
            val l = LINK_LINE.matchEntire(line)
            if (l != null) {
                links[l.groupValues[2].removePrefix("./")] = (l.groupValues[1].toLongOrNull() ?: 0L) * 1000L
                return@forEach
            }
            val m = STAT_LINE.matchEntire(line) ?: return@forEach
            val name = m.groupValues[4].removePrefix("./")
            val isDir = m.groupValues[1] == "directory"
            if (resolved.any { it.name == name }) return@forEach
            resolved += FileItem(File(dir, name), name, isDir, if (isDir) 0L else m.groupValues[2].toLongOrNull() ?: 0L, (m.groupValues[3].toLongOrNull() ?: 0L) * 1000L)
        }
        // Đánh dấu liên kết; liên kết hỏng (stat -L không đọc được) vẫn hiện như tệp.
        val names = resolved.mapTo(HashSet()) { it.name }
        val items = resolved.map { if (it.name in links) it.copy(isLink = true) else it } +
            links.filterKeys { it !in names }.map { (name, modified) -> FileItem(File(dir, name), name, false, 0L, modified, isLink = true) }
        return ShellListing(arrange(items, sort, ascending, showHidden), null)
    }

    private fun arrange(all: List<FileItem>, sort: FileSort, ascending: Boolean, showHidden: Boolean): List<FileItem> {
        val items = all.filter { showHidden || !it.name.startsWith(".") }
        val byName = compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        val key: Comparator<FileItem> = when (sort) {
            FileSort.Name -> byName
            FileSort.Date -> compareBy<FileItem> { it.modified }.then(byName)
            FileSort.Size -> compareBy<FileItem> { it.size }.then(byName)
        }
        val ordered = if (ascending) key else key.reversed()
        // Thư mục xếp theo kích thước thì không có số để so: giữ thứ tự theo tên (tăng dần hoặc giảm dần như người dùng chọn).
        val dirOrder = if (sort == FileSort.Size) (if (ascending) byName else byName.reversed()) else ordered
        val dirs = items.filter { it.isDir }.sortedWith(dirOrder)
        val files = items.filter { !it.isDir }.sortedWith(ordered)
        return dirs + files
    }

    /** Tên hợp lệ cho tệp / thư mục mới hoặc đổi tên; trả về mã lỗi, null nếu hợp lệ. */
    fun checkName(name: String): NameError? = when {
        name.isBlank() -> NameError.Empty
        name == "." || name == ".." || name.contains('/') || name.contains('\u0000') -> NameError.Invalid
        name.toByteArray(Charsets.UTF_8).size > 255 -> NameError.TooLong
        else -> null
    }

    enum class NameError { Empty, Invalid, TooLong, Exists, Failed }

    /** Lỗi đặt tên / tạo / đổi tên: [kind] và [detail] là nội dung lỗi của lệnh hệ thống (nếu có). */
    data class NameFail(val kind: NameError, val detail: String? = null)

    /** Đổi tên [file] thành [newName] cùng thư mục. */
    fun rename(file: File, newName: String): NameFail? {
        checkName(newName)?.let { return NameFail(it) }
        val parent = file.parentFile ?: return NameFail(NameError.Failed)
        val target = File(parent, newName)
        if (target.name == file.name) return null
        if (FileShell.needsWrite(file)) {
            if (FileShell.exists(target)) return NameFail(NameError.Exists)
            return FileShell.mv(file, target)?.let { NameFail(NameError.Failed, it) }
        }
        // Đổi hoa thường trên hệ thống không phân biệt hoa thường: target "tồn tại" nhưng chính là file này.
        if (target.exists() && !sameFile(target, file)) return NameFail(NameError.Exists)
        if (file.renameTo(target)) return null
        return FileShell.mv(file, target)?.let { NameFail(NameError.Failed, it) }
    }

    fun createFolder(parent: File, name: String): NameFail? {
        checkName(name)?.let { return NameFail(it) }
        val target = File(parent, name)
        if (FileShell.needsWrite(target)) {
            if (FileShell.exists(target)) return NameFail(NameError.Exists)
            return FileShell.mkdir(target)?.let { NameFail(NameError.Failed, it) }
        }
        if (target.exists()) return NameFail(NameError.Exists)
        if (target.mkdir()) return null
        return FileShell.mkdir(target)?.let { NameFail(NameError.Failed, it) }
    }

    fun createFile(parent: File, name: String): NameFail? {
        checkName(name)?.let { return NameFail(it) }
        val target = File(parent, name)
        if (FileShell.needsWrite(target)) {
            if (FileShell.exists(target)) return NameFail(NameError.Exists)
            return FileShell.touch(target)?.let { NameFail(NameError.Failed, it) }
        }
        if (target.exists()) return NameFail(NameError.Exists)
        val created = try {
            target.createNewFile()
        } catch (_: IOException) {
            false
        }
        if (created) return null
        return FileShell.touch(target)?.let { NameFail(NameError.Failed, it) }
    }

    /**
     * Xóa các mục trong [items] (thư mục xóa cả nội dung). Liên kết mềm bị xóa chứ không đi theo.
     * [onItem] báo mục sắp xử lý (số thứ tự từ 0, tên) để hiện tiến trình; [cancelled] true thì dừng trước mục kế tiếp.
     */
    fun delete(items: List<File>, onItem: (Int, String) -> Unit, cancelled: () -> Boolean): FileOpResult {
        var done = 0
        val failed = mutableListOf<String>()
        val errors = mutableListOf<FileError>()
        items.forEachIndexed { index, file ->
            if (cancelled()) return FileOpResult(done, failed, cancelled = true, errors = errors)
            onItem(index, file.name)
            // Mục cần root xóa bằng lệnh; xóa bằng java.io.File dở dang thì thử lại bằng lệnh để lấy lỗi thật.
            val err = when {
                FileShell.needsWrite(file) -> FileShell.rm(file)
                deleteTree(file, cancelled) -> null
                cancelled() -> return FileOpResult(done, failed, cancelled = true, errors = errors)
                else -> FileShell.rm(file)
            }
            if (err == null) {
                done++
            } else {
                failed += file.name
                errors += FileError(file.name, Reason.Shell, err)
            }
        }
        return FileOpResult(done, failed, errors = errors)
    }

    private fun deleteTree(file: File, cancelled: () -> Boolean): Boolean {
        var ok = true
        if (file.isDirectory && !isSymlink(file)) {
            file.listFiles()?.forEach { child ->
                if (cancelled()) return false
                if (!deleteTree(child, cancelled)) ok = false
            }
        }
        return file.delete() && ok
    }

    /**
     * Sao chép các mục vào thư mục [destDir]; mục đích đã có thì hỏi [onConflict] (chép vào chính thư mục chứa nó thì tự đặt tên "tên (1)").
     * Không chép một thư mục vào chính nó.
     */
    fun copy(items: List<File>, destDir: File, onItem: (Int, String) -> Unit, cancelled: () -> Boolean, onConflict: (File) -> Conflict): FileOpResult =
        transfer(items, destDir, move = false, onItem = onItem, cancelled = cancelled, onConflict = onConflict)

    /**
     * Di chuyển các mục vào [destDir]: đổi tên trực tiếp nếu cùng ổ, không được thì chép rồi xóa bản gốc (chỉ xóa khi chép xong hết).
     * Mục đã nằm sẵn trong [destDir] thì bỏ qua (tính là xong).
     */
    fun move(items: List<File>, destDir: File, onItem: (Int, String) -> Unit, cancelled: () -> Boolean, onConflict: (File) -> Conflict): FileOpResult =
        transfer(items, destDir, move = true, onItem = onItem, cancelled = cancelled, onConflict = onConflict)

    private fun transfer(
        items: List<File>,
        destDir: File,
        move: Boolean,
        onItem: (Int, String) -> Unit,
        cancelled: () -> Boolean,
        onConflict: (File) -> Conflict,
    ): FileOpResult {
        var done = 0
        val failed = mutableListOf<String>()
        val errors = mutableListOf<FileError>()
        val fail = { name: String, reason: Reason, detail: String? ->
            failed += name
            errors += FileError(name, reason, detail)
        }
        items.forEachIndexed { index, src ->
            if (cancelled()) return FileOpResult(done, failed, cancelled = true, errors = errors)
            onItem(index, src.name)
            // Nguồn hoặc thư mục đích cần root: làm bằng lệnh hệ thống thay cho java.io.File.
            val viaShell = FileShell.needsRead(src) || !destDir.canWrite()
            if (isInside(destDir, src) || isInsidePath(destDir, src)) {
                fail(src.name, Reason.IntoItself, null)
                return@forEachIndexed
            }
            if (move && sameFile(src.parentFile, destDir)) {
                done++
                return@forEachIndexed
            }
            val exists: (File) -> Boolean = { if (viaShell) FileShell.exists(it) else it.exists() }
            var target = File(destDir, src.name)
            var overwrite = false
            if (exists(target)) {
                if (sameFile(src, target)) {
                    // Chép vào chính thư mục chứa nó: không thể ghi đè lên chính mình, nhân bản với tên mới.
                    target = uniqueTarget(destDir, src.name, exists)
                } else {
                    when (onConflict(target)) {
                        Conflict.Skip -> {
                            if (cancelled()) return FileOpResult(done, failed, cancelled = true, errors = errors)
                            done++
                            return@forEachIndexed
                        }
                        Conflict.Overwrite -> overwrite = true
                        Conflict.OverwriteBackup -> {
                            if (cancelled()) return FileOpResult(done, failed, cancelled = true, errors = errors)
                            val backup = File(destDir, src.name + ".bak")
                            if (viaShell) {
                                val err = FileShell.rm(backup) ?: FileShell.mv(target, backup)
                                if (err != null) {
                                    fail(src.name, Reason.Shell, err)
                                    return@forEachIndexed
                                }
                            } else if ((backup.exists() && !deleteTree(backup, cancelled)) || !target.renameTo(backup)) {
                                fail(src.name, Reason.Failed, null)
                                return@forEachIndexed
                            }
                        }
                        Conflict.Rename -> target = uniqueTarget(destDir, src.name, exists)
                    }
                }
            }
            var shellErr: String? = null
            val merge: Boolean
            val ok: Boolean
            if (viaShell) {
                merge = overwrite && FileShell.isDir(src) && FileShell.isDir(target)
                if (overwrite && !merge && FileShell.exists(target)) shellErr = FileShell.rm(target)
                if (shellErr == null) shellErr = FileShell.transfer(src, target, move, merge)
                ok = shellErr == null
            } else {
                merge = overwrite && src.isDirectory && !isSymlink(src) && target.isDirectory && !isSymlink(target)
                ok = when {
                    // Gộp thư mục: giữ các tệp khác ở đích, chỉ thay tệp trùng tên.
                    merge -> mergeTree(src, target, cancelled) && (!move || deleteTree(src, cancelled))
                    overwrite && target.exists() && !deleteTree(target, cancelled) -> false
                    move -> src.renameTo(target) || (copyTree(src, target, cancelled) && deleteTree(src, cancelled))
                    else -> copyTree(src, target, cancelled)
                }
            }
            if (ok) {
                done++
            } else {
                // Chép dở (lỗi hoặc bị hủy) thì dọn phần đã chép (trừ khi đang gộp vào thư mục có sẵn); bản gốc còn nguyên vì chỉ xóa sau khi chép xong.
                if (!merge) {
                    if (viaShell) FileShell.rm(target) else if (target.exists()) deleteTree(target) { false }
                }
                if (cancelled()) return FileOpResult(done, failed, cancelled = true, errors = errors)
                if (shellErr != null) fail(src.name, Reason.Shell, shellErr) else fail(src.name, reasonOf(src, destDir), null)
            }
        }
        return FileOpResult(done, failed, errors = errors)
    }

    /** Đoán lý do khi sao chép / di chuyển bằng java.io.File thất bại. */
    private fun reasonOf(src: File, destDir: File): Reason = when {
        !src.exists() -> Reason.NoSource
        !src.canRead() -> Reason.Unreadable
        !destDir.canWrite() -> Reason.DestReadOnly
        else -> Reason.Failed
    }

    /** Như [isInside] nhưng so theo đường dẫn chuỗi, dùng được khi thư mục không truy cập được bằng java.io.File. */
    private fun isInsidePath(dir: File, folder: File): Boolean {
        val d = dir.absolutePath
        val f = folder.absolutePath
        return d == f || d.startsWith("$f/")
    }

    /** Gộp thư mục [src] vào thư mục có sẵn [dest]: thư mục cùng tên thì gộp tiếp, mục trùng tên khác loại hoặc là tệp thì bị thay. */
    private fun mergeTree(src: File, dest: File, cancelled: () -> Boolean): Boolean {
        var ok = true
        src.listFiles()?.forEach { child ->
            if (cancelled()) return false
            val target = File(dest, child.name)
            val childOk = when {
                !target.exists() -> copyTree(child, target, cancelled)
                child.isDirectory && !isSymlink(child) && target.isDirectory && !isSymlink(target) -> mergeTree(child, target, cancelled)
                else -> deleteTree(target, cancelled) && copyTree(child, target, cancelled)
            }
            if (!childOk) ok = false
        } ?: return false
        return ok
    }

    private fun copyTree(src: File, dest: File, cancelled: () -> Boolean): Boolean {
        if (src.isDirectory && !isSymlink(src)) {
            if (!dest.mkdir()) return false
            var ok = true
            src.listFiles()?.forEach { child ->
                if (cancelled()) return false
                if (!copyTree(child, File(dest, child.name), cancelled)) ok = false
            } ?: return false
            return ok
        }
        return try {
            src.inputStream().use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        if (cancelled()) return false
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
            dest.setLastModified(src.lastModified())
            true
        } catch (_: IOException) {
            false
        }
    }

    /** Tên chưa dùng trong [dir]: giữ nguyên nếu chưa có, không thì "tên (1).đuôi", "tên (2).đuôi"... */
    fun uniqueTarget(dir: File, name: String, exists: (File) -> Boolean = { it.exists() }): File {
        var target = File(dir, name)
        if (!exists(target)) return target
        val dot = name.lastIndexOf('.')
        val hasExt = dot > 0
        val stem = if (hasExt) name.substring(0, dot) else name
        val ext = if (hasExt) name.substring(dot) else ""
        var n = 1
        while (exists(target)) {
            target = File(dir, "$stem ($n)$ext")
            n++
        }
        return target
    }

    /** true nếu [dir] chính là [folder] hoặc nằm bên trong [folder] (chặn chép / chuyển một thư mục vào chính nó). */
    private fun isInside(dir: File, folder: File): Boolean {
        if (!folder.isDirectory) return false
        return try {
            val d = dir.canonicalPath
            val f = folder.canonicalPath
            d == f || d.startsWith("$f/")
        } catch (_: IOException) {
            false
        }
    }

    private fun sameFile(a: File?, b: File?): Boolean {
        if (a == null || b == null) return false
        return try {
            a.canonicalFile == b.canonicalFile
        } catch (_: IOException) {
            a.absoluteFile == b.absoluteFile
        }
    }

    /** Liên kết mềm: đường dẫn chuẩn hóa khác đường dẫn gốc (cùng cách commons-io, vì minSdk 24 chưa có java.nio.file.Files.isSymbolicLink). */
    private fun isSymlink(file: File): Boolean = try {
        val parent = file.parentFile
        val resolved = if (parent == null) file else File(parent.canonicalFile, file.name)
        resolved.canonicalFile != resolved.absoluteFile
    } catch (_: IOException) {
        false
    }

    /** Duyệt [items] (thư mục thì đi sâu, không theo liên kết mềm) để đếm tệp, thư mục và cộng dung lượng; kiểm tra [cancelled] mỗi mục. */
    fun scan(items: List<File>, cancelled: () -> Boolean): FileStat {
        var files = 0
        var dirs = 0
        var bytes = 0L
        var bad = 0
        val stack = ArrayDeque<File>(items)
        while (stack.isNotEmpty()) {
            if (cancelled()) return FileStat(files, dirs, bytes, bad, cancelled = true)
            val f = stack.removeLast()
            val st = try {
                Os.lstat(f.absolutePath)
            } catch (_: Exception) {
                null
            }
            val kids = if (st != null && OsConstants.S_ISDIR(st.st_mode)) f.listFiles() else null
            // Không đọc được bằng java.io.File (mục cần root): đếm cả mục / cây thư mục bằng lệnh.
            if (st == null || (OsConstants.S_ISDIR(st.st_mode) && kids == null)) {
                val viaShell = scanViaShell(f)
                if (viaShell == null) {
                    bad++
                } else {
                    files += viaShell.files
                    dirs += viaShell.dirs
                    bytes += viaShell.bytes
                    bad += viaShell.unreadable
                }
                continue
            }
            if (OsConstants.S_ISDIR(st.st_mode)) {
                dirs++
                stack.addAll(kids!!)
            } else {
                files++
                bytes += st.st_size
            }
        }
        return FileStat(files, dirs, bytes, bad)
    }

    /** Đếm tệp, thư mục và cộng dung lượng cả cây [f] bằng `find` + `stat` (không theo liên kết mềm); null nếu không đọc được gì. */
    private fun scanViaShell(f: File): FileStat? {
        val r = FileShell.exec("find ${ShellText.quote(f.absolutePath)} -exec stat -c '%F|%s' {} + 2>/dev/null")
        var files = 0
        var dirs = 0
        var bytes = 0L
        var n = 0
        r.output.lineSequence().forEach { line ->
            val p = line.split('|')
            if (p.size != 2) return@forEach
            n++
            if (p[0] == "directory") dirs++ else {
                files++
                bytes += p[1].toLongOrNull() ?: 0L
            }
        }
        return if (n == 0) null else FileStat(files, dirs, bytes, if (r.ok) 0 else 1)
    }

    /** MD5, SHA-1 và SHA-256 của tệp [file], tính một lượt đọc; kiểm tra [cancelled] mỗi khối. Lỗi đọc hoặc bị hủy thì trả null. */
    fun checksum(file: File, cancelled: () -> Boolean): FileChecksums? = try {
        val digests = listOf("MD5", "SHA-1", "SHA-256").map { MessageDigest.getInstance(it) }
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                if (cancelled()) return null
                val read = input.read(buffer)
                if (read < 0) break
                digests.forEach { it.update(buffer, 0, read) }
            }
        }
        val hex = digests.map { d -> d.digest().joinToString("") { "%02x".format(it) } }
        FileChecksums(hex[0], hex[1], hex[2])
    } catch (_: Exception) {
        checksumViaShell(file)
    }

    /** Băm tệp cần root bằng `md5sum`, `sha1sum`, `sha256sum`; null nếu thiếu lệnh hoặc không đọc được. */
    private fun checksumViaShell(file: File): FileChecksums? {
        val q = ShellText.quote(file.absolutePath)
        val r = FileShell.exec("md5sum $q 2>/dev/null\nsha1sum $q 2>/dev/null\nsha256sum $q 2>/dev/null")
        val hashes = r.output.lineSequence().mapNotNull { it.trim().substringBefore(' ').takeIf { h -> h.isNotEmpty() && h.all { c -> c in "0123456789abcdefABCDEF" } } }.toList()
        if (hashes.size != 3 || hashes[0].length != 32 || hashes[1].length != 40 || hashes[2].length != 64) return null
        return FileChecksums(hashes[0].lowercase(), hashes[1].lowercase(), hashes[2].lowercase())
    }

    /** Quyền, chủ sở hữu và đích liên kết của [file] (đọc bằng lstat, không theo liên kết). */
    fun detail(file: File): FileDetail = try {
        val path = file.absolutePath
        val st = Os.lstat(path)
        val mode = st.st_mode
        val letters = "rwxrwxrwx"
        val perms = buildString { for (i in 0 until 9) append(if ((mode and (1 shl (8 - i))) != 0) letters[i] else '-') }
        val isLink = OsConstants.S_ISLNK(mode)
        val target = if (isLink) try { Os.readlink(path) } catch (_: Exception) { null } else null
        FileDetail(perms, String.format("%04o", mode and 0xFFF), st.st_uid, st.st_gid, target, isLink)
    } catch (_: Exception) {
        detailViaShell(file) ?: FileDetail(null, null, -1, -1, null, false)
    }

    /** Quyền, chủ sở hữu và đích liên kết bằng `stat` + `readlink` cho mục `Os.lstat` không đọc được (cần root). */
    private fun detailViaShell(file: File): FileDetail? {
        val q = ShellText.quote(file.absolutePath)
        val lines = FileShell.exec("stat -c '%A|%a|%u|%g|%F' $q 2>/dev/null\nreadlink $q 2>/dev/null\ntrue").output.lines()
        val p = lines.firstOrNull()?.split('|') ?: return null
        if (p.size != 5) return null
        val isLink = p[4] == "symbolic link"
        val target = if (isLink) lines.getOrNull(1)?.takeIf { it.isNotBlank() } else null
        return FileDetail(p[0].takeLast(9), p[1].padStart(4, '0'), p[2].toIntOrNull() ?: -1, p[3].toIntOrNull() ?: -1, target, isLink)
    }
}
