package com.tool.script.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.system.Os
import android.system.OsConstants
import android.system.ErrnoException
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import com.tool.script.R
import com.tool.script.util.Util
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Locale

/**
 * Cho trình quản lý tệp (MT Manager, Files...) xem và sửa `$HOME` của app (`no_backup/home`) qua Storage Access Framework,
 * giống Termux. App khác không đọc được thư mục riêng của app, nên đây là cổng chính thức.
 *
 * - Authority đặt theo chuẩn của MT Manager (`<package>.MTDataFilesProvider`, như thư viện chính thức L-JINBIN/MTDataFilesProvider) để MT nhận ra
 *   và bật phần mở rộng (liên kết mềm, chmod...). Đổi authority thì phải thêm lại bộ nhớ cục bộ trong MT.
 * - documentId = đường dẫn thật của tệp (vd `/data/user/0/com.tool.script/no_backup/home/bin/glog`), chỉ nhận đường dẫn nằm trong `$HOME`.
 * - Provider chạy bằng quyền (uid) của app: tệp do script root tạo (chủ sở hữu root) có thể xem được nhưng không đọc / ghi được.
 * - Liên kết mềm: SAF chỉ có "thư mục" và "tệp" nên Java đi theo liên kết tới đích. Để MT Manager nhận ra liên kết, provider gửi thêm
 *   cột riêng của MT: `mt_extras` (`st_mode|uid|gid[|đích liên kết]`, lấy bằng lstat / readlink) và `mt_path`.
 * - Liên kết mềm là chỉ đọc: không ghi, không tạo bên trong, không đổi tên / di chuyển / chmod (vì sẽ tác động lên tệp đích, vd `bin/ls` → `libbusybox.so`);
 *   chỉ còn xóa (xóa chính liên kết) và chép. Vừa ẩn cờ trong `include`, vừa chặn thật ở từng thao tác.
 * - chmod, tạo liên kết mềm, đặt giờ sửa: SAF thuần không có, nên làm theo lệnh `call()` riêng của MT Manager (`mt:setPermissions`,
 *   `mt:createSymlink`, `mt:setLastModified`), xem [call].
 * - Provider do hệ thống tự dựng tiến trình khi có người gọi, app không cần đang mở.
 */
class HomeDocumentsProvider : DocumentsProvider() {

    private lateinit var base: File

    override fun onCreate(): Boolean {
        base = Util.homeDir(context!!).canonicalFile
        return true
    }

    // ---------------------------------------------------------------- Gốc (root)

    override fun queryRoots(projection: Array<out String>?): Cursor {
        debug("queryRoots from=$callingPackage projection=${projection?.joinToString(",") ?: "null"}")
        val result = MatrixCursor(columns(projection, DEFAULT_ROOT_PROJECTION))
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID)
            add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY)
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            add(Root.COLUMN_TITLE, context!!.getString(R.string.app_name))
            add(Root.COLUMN_SUMMARY, context!!.getString(R.string.documents_root_free, Formatter.formatFileSize(context, base.freeSpace)))
            add(Root.COLUMN_DOCUMENT_ID, base.path)
            add(Root.COLUMN_MIME_TYPES, "*/*")
            // Không gửi COLUMN_AVAILABLE_BYTES: hệ thống dùng cột này để hiện thêm "xx MB trống" ở thanh đường dẫn; dung lượng chỉ hiện ở dòng giới thiệu (summary)
        }
        return result
    }

    // ---------------------------------------------------------------- Truy vấn

    override fun queryDocument(documentId: String?, projection: Array<out String>?): Cursor {
        debug("queryDocument from=$callingPackage id=$documentId projection=${projection?.joinToString(",") ?: "null"}")
        val result = MatrixCursor(documentColumns(projection))
        include(result, fileFor(documentId))
        return result
    }

    override fun queryChildDocuments(parentDocumentId: String?, projection: Array<out String>?, sortOrder: String?): Cursor {
        val parent = fileFor(parentDocumentId)
        if (!parent.isDirectory) throw FileNotFoundException("Không phải thư mục: ${parent.path}")
        debug("queryChildDocuments from=$callingPackage parent=${parent.path} projection=${projection?.joinToString(",") ?: "null"} sort=$sortOrder")
        debugLinksLeft = 3
        val result = MatrixCursor(documentColumns(projection))
        debug("  cols=${result.columnNames.joinToString(",")}")
        // Báo cho trình quản lý tệp tự tải lại khi có thay đổi (tạo, xóa, đổi tên...)
        result.setNotificationUri(context!!.contentResolver, DocumentsContract.buildChildDocumentsUri(authority(), parent.path))
        parent.listFiles()?.forEach { include(result, it) }
        return result
    }

    override fun getDocumentType(documentId: String?): String = mimeOf(fileFor(documentId))

    override fun isChildDocument(parentDocumentId: String?, documentId: String?): Boolean = try {
        val parent = fileFor(parentDocumentId)
        val child = fileFor(documentId)
        child.path.startsWith(parent.path + "/")
    } catch (_: FileNotFoundException) {
        false
    }

    // ---------------------------------------------------------------- Đọc / ghi

    override fun openDocument(documentId: String?, mode: String?, signal: CancellationSignal?): ParcelFileDescriptor {
        val file = fileFor(documentId)
        if (file.isDirectory) throw FileNotFoundException("Đây là thư mục: ${file.path}")
        if (mode != null && mode.contains('w') && isSymlink(file)) throw SecurityException(READ_ONLY_LINK)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode ?: "r"))
    }

    // ---------------------------------------------------------------- Tạo, xóa, đổi tên, chép, di chuyển

    override fun createDocument(parentDocumentId: String?, mimeType: String?, displayName: String?): String {
        val parent = fileFor(parentDocumentId)
        if (!parent.isDirectory) throw FileNotFoundException("Không phải thư mục: ${parent.path}")
        if (isSymlink(parent)) throw SecurityException(READ_ONLY_LINK)
        // Trùng tên thì thêm " (1)", " (2)"... để không ghi đè
        val target = uniqueIn(parent, cleanName(displayName))
        try {
            val ok = if (mimeType == Document.MIME_TYPE_DIR) target.mkdir() else target.createNewFile()
            if (!ok) throw IOException("không tạo được")
        } catch (e: IOException) {
            throw FileNotFoundException("Không tạo được ${target.name}: ${e.message}")
        }
        notifyParent(target)
        return target.path
    }

    override fun deleteDocument(documentId: String?) {
        val file = fileFor(documentId)
        if (file == base) throw SecurityException("Không xóa thư mục gốc")
        if (!deleteRecursive(file)) throw FileNotFoundException("Không xóa được ${file.path}")
        notifyParent(file)
    }

    override fun renameDocument(documentId: String?, displayName: String?): String? {
        val file = fileFor(documentId)
        if (file == base) throw SecurityException("Không đổi tên thư mục gốc")
        if (isSymlink(file)) throw SecurityException(READ_ONLY_LINK)
        val target = File(file.parentFile, cleanName(displayName))
        if (target.path == file.path) return null
        if (exists(target)) throw FileNotFoundException("Đã có tệp trùng tên: ${target.name}")
        if (!file.renameTo(target)) throw FileNotFoundException("Không đổi tên được ${file.name}")
        notifyParent(file)
        notifyParent(target)
        return target.path
    }

    override fun moveDocument(sourceDocumentId: String?, sourceParentDocumentId: String?, targetParentDocumentId: String?): String {
        val source = fileFor(sourceDocumentId)
        val targetParent = fileFor(targetParentDocumentId)
        if (source == base) throw SecurityException("Không di chuyển thư mục gốc")
        if (isSymlink(source)) throw SecurityException(READ_ONLY_LINK)
        if (isSymlink(targetParent)) throw SecurityException(READ_ONLY_LINK)
        if (!targetParent.isDirectory) throw FileNotFoundException("Không phải thư mục: ${targetParent.path}")
        if (targetParent.path == source.path || targetParent.path.startsWith(source.path + "/")) {
            throw FileNotFoundException("Không thể chuyển thư mục vào chính nó")
        }
        val target = uniqueIn(targetParent, source.name)
        if (!source.renameTo(target)) throw FileNotFoundException("Không di chuyển được ${source.name}")
        notifyParent(source)
        notifyParent(target)
        return target.path
    }

    override fun copyDocument(sourceDocumentId: String?, targetParentDocumentId: String?): String {
        val source = fileFor(sourceDocumentId)
        val targetParent = fileFor(targetParentDocumentId)
        if (!targetParent.isDirectory) throw FileNotFoundException("Không phải thư mục: ${targetParent.path}")
        if (targetParent.path == source.path || targetParent.path.startsWith(source.path + "/")) {
            throw FileNotFoundException("Không thể chép thư mục vào chính nó")
        }
        if (isSymlink(targetParent)) throw SecurityException(READ_ONLY_LINK)
        val target = uniqueIn(targetParent, source.name)
        try {
            copyRecursive(source, target)
        } catch (e: IOException) {
            throw FileNotFoundException("Không chép được ${source.name}: ${e.message}")
        }
        notifyParent(target)
        return target.path
    }

    // ---------------------------------------------------------------- Lệnh mở rộng của MT Manager

    /**
     * Lệnh riêng của MT Manager, gửi qua `ContentResolver.call`, tham số `uri` là URI của tệp (documentId nằm ở đoạn cuối của đường dẫn URI):
     * - `mt:setPermissions` (`permissions`: int): chmod.
     * - `mt:createSymlink` (`path`: đích): tạo liên kết mềm tại documentId (tệp chưa tồn tại).
     * - `mt:setLastModified` (`time`: long): đặt giờ sửa.
     * Kết quả: `result` (boolean) và `message` (lý do lỗi). Mọi đường dẫn vẫn bị giới hạn trong `$HOME`.
     */
    @Suppress("DEPRECATION")
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        debug("call from=$callingPackage method=$method arg=$arg keys=${extras?.keySet()?.joinToString(",")}")
        super.call(method, arg, extras)?.let { return it }
        if (!method.startsWith("mt:")) return null
        val out = Bundle()
        try {
            val data = extras ?: throw FileNotFoundException("Thiếu tham số")
            val uri = data.getParcelable<Uri>("uri") ?: throw FileNotFoundException("Thiếu uri")
            val segments = uri.pathSegments
            val documentId = if (segments.size >= 4) segments[3] else segments[1]
            when (method) {
                "mt:setLastModified" -> {
                    val file = fileFor(documentId)
                    if (isSymlink(file)) throw SecurityException(READ_ONLY_LINK)
                    out.putBoolean("result", file.setLastModified(data.getLong("time")))
                    notifyParent(file)
                }
                "mt:setPermissions" -> {
                    val file = fileFor(documentId)
                    if (isSymlink(file)) throw SecurityException(READ_ONLY_LINK)
                    Os.chmod(file.path, data.getInt("permissions") and PERMISSION_MASK)
                    out.putBoolean("result", true)
                    notifyParent(file)
                }
                "mt:createSymlink" -> {
                    val link = resolve(documentId)
                    if (link == base) throw FileNotFoundException("Không tạo liên kết tại thư mục gốc")
                    if (exists(link)) throw FileNotFoundException("Đã có tệp trùng tên: ${link.name}")
                    val target = data.getString("path") ?: throw FileNotFoundException("Thiếu đích liên kết")
                    Os.symlink(target, link.path)
                    out.putBoolean("result", true)
                    notifyParent(link)
                }
                else -> {
                    out.putBoolean("result", false)
                    out.putString("message", "Unsupported method: $method")
                }
            }
        } catch (e: ErrnoException) {
            out.putBoolean("result", false)
            out.putString("message", e.message)
        } catch (e: Exception) {
            out.putBoolean("result", false)
            out.putString("message", e.message ?: e.toString())
        }
        return out
    }

    // ---------------------------------------------------------------- Hàm phụ

    /** Đổi documentId thành File, chỉ nhận đường dẫn nằm trong `$HOME` (chặn `..` và đường dẫn ngoài). */
    private fun fileFor(documentId: String?): File {
        val file = resolve(documentId)
        if (!exists(file)) throw FileNotFoundException("Không tìm thấy: $documentId")
        return file
    }

    /** Như [fileFor] nhưng không đòi tệp phải tồn tại (dùng khi tạo mới, vd liên kết mềm). */
    private fun resolve(documentId: String?): File {
        if (documentId.isNullOrEmpty()) throw FileNotFoundException("Thiếu documentId")
        val file = File(documentId)
        val path = file.path
        val inside = path == base.path || path.startsWith(base.path + "/")
        if (!inside || path.split('/').any { it == ".." || it == "." }) {
            throw FileNotFoundException("Ngoài thư mục home: $documentId")
        }
        return file
    }

    /** Có tồn tại, tính cả liên kết mềm hỏng (để vẫn liệt kê và xóa được). */
    private fun exists(file: File): Boolean = file.exists() || isSymlink(file)

    private fun isSymlink(file: File): Boolean = try {
        val parent = file.parentFile
        val resolved = if (parent == null) file else File(parent.canonicalFile, file.name)
        resolved.canonicalFile != resolved.absoluteFile
    } catch (_: IOException) {
        false
    }

    private fun include(result: MatrixCursor, file: File) {
        val isDir = file.isDirectory
        val link = isSymlink(file)
        if (link && debugLinksLeft > 0) {
            debugLinksLeft--
            debug("  link ${file.name} extras=${mtExtras(file)}")
        }
        var flags = 0
        // Liên kết mềm chỉ đọc: không cờ ghi / tạo bên trong, vì sẽ ghi thẳng vào tệp đích
        if (link) {
            // không thêm cờ nào ở bước này
        } else if (isDir) {
            if (file.canWrite()) flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        } else if (file.canWrite()) {
            flags = flags or Document.FLAG_SUPPORTS_WRITE
        }
        // Gốc không được xóa, đổi tên, di chuyển; liên kết chỉ được xóa và chép, không đổi tên / di chuyển
        if (file != base && file.parentFile?.canWrite() == true) {
            flags = flags or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_COPY
            if (!link) flags = flags or Document.FLAG_SUPPORTS_RENAME or Document.FLAG_SUPPORTS_MOVE
        } else if (file != base) {
            flags = flags or Document.FLAG_SUPPORTS_COPY
        }
        result.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, file.path)
            add(Document.COLUMN_DISPLAY_NAME, if (file == base) context!!.getString(R.string.app_name) else file.name)
            add(Document.COLUMN_MIME_TYPE, mimeOf(file))
            add(Document.COLUMN_SIZE, if (isDir) 0L else file.length())
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
            // Mở rộng của MT Manager: quyền, chủ sở hữu và đích của liên kết mềm
            add(COLUMN_MT_PATH, file.absolutePath)
            mtExtras(file)?.let { add(COLUMN_MT_EXTRAS, it) }
        }
    }

    /** `st_mode|st_uid|st_gid`, thêm `|đích` nếu là liên kết mềm. Dùng lstat nên không đi theo liên kết. */
    private fun mtExtras(file: File): String? = try {
        val st = Os.lstat(file.path)
        val sb = StringBuilder().append(st.st_mode).append('|').append(st.st_uid).append('|').append(st.st_gid)
        if ((st.st_mode and OsConstants.S_IFMT) == OsConstants.S_IFLNK) sb.append('|').append(Os.readlink(file.path))
        sb.toString()
    } catch (_: Exception) {
        null
    }

    private fun mimeOf(file: File): String {
        if (file.isDirectory) return Document.MIME_TYPE_DIR
        val ext = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext in TEXT_EXTENSIONS) return "text/plain"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    /** Bỏ `/` và ký tự lạ khỏi tên, tên rỗng hoặc `.` `..` thì đặt tên mặc định. */
    private fun cleanName(name: String?): String {
        val cleaned = (name ?: "").replace('/', '_').replace('\u0000', '_').trim()
        return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "file" else cleaned
    }

    /** Tên chưa dùng trong [parent]: `a.txt`, rồi `a (1).txt`, `a (2).txt`... */
    private fun uniqueIn(parent: File, name: String): File {
        var file = File(parent, name)
        var n = 1
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        while (exists(file)) {
            file = File(parent, "$stem ($n)$ext")
            n++
        }
        return file
    }

    /** Xóa cả thư mục con; liên kết mềm chỉ xóa chính liên kết, không đi theo vào thư mục đích. */
    private fun deleteRecursive(file: File): Boolean {
        if (file.isDirectory && !isSymlink(file)) {
            file.listFiles()?.forEach { if (!deleteRecursive(it)) return false }
        }
        return file.delete()
    }

    private fun copyRecursive(source: File, target: File) {
        if (source.isDirectory) {
            if (isSymlink(source)) throw IOException("không chép liên kết thư mục")
            if (!target.mkdir()) throw IOException("không tạo được thư mục ${target.name}")
            source.listFiles()?.forEach { copyRecursive(it, File(target, it.name)) }
        } else {
            source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            if (source.canExecute()) target.setExecutable(true, true)
        }
    }

    /** Báo thư mục cha của [file] đã đổi để trình quản lý tệp tải lại danh sách. */
    private fun notifyParent(file: File) {
        val parent = file.parentFile ?: return
        context!!.contentResolver.notifyChange(DocumentsContract.buildChildDocumentsUri(authority(), parent.path), null)
    }

    // TẠM (chẩn đoán MT Manager không hiện liên kết): ghi các lần MT hỏi vào `$HOME/mt_debug.log`. Xóa cùng DEBUG_LOG khi xong.
    private var debugLinksLeft = 0

    private fun debug(message: String) {
        if (!DEBUG_LOG) return
        synchronized(this) {
            try {
                val log = File(base, "mt_debug.log")
                if (log.length() > 65536) log.delete()
                val time = java.text.SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(java.util.Date())
                log.appendText("$time $message\n")
            } catch (_: Exception) {
            }
        }
    }

    private fun authority() = context!!.packageName + ".MTDataFilesProvider"

    /**
     * Cột của tài liệu: các cột được yêu cầu, rồi luôn thêm `mt_extras`, `mt_path` ở cuối nếu chưa có.
     * MT Manager với provider ngoài chỉ hỏi 5 cột cơ bản (không có `mt_extras`) nên nếu không thêm thì liên kết mềm không bao giờ tới được MT.
     * Cột thêm ở cuối không làm lệch vị trí các cột được yêu cầu.
     */
    private fun documentColumns(projection: Array<out String>?): Array<String> {
        if (projection == null) return DEFAULT_DOCUMENT_PROJECTION
        val list = projection.toMutableList()
        for (column in arrayOf(COLUMN_MT_EXTRAS, COLUMN_MT_PATH)) if (column !in list) list += column
        return list.toTypedArray()
    }

    private fun columns(projection: Array<out String>?, default: Array<String>): Array<String> =
        if (projection == null) default else arrayOf(*projection)

    private companion object {
        const val ROOT_ID = "home"
        const val DEBUG_LOG = true // TẠM: đặt false hoặc xóa cùng hàm debug() khi xong chẩn đoán
        const val READ_ONLY_LINK = "Liên kết mềm chỉ đọc"
        const val PERMISSION_MASK = 4095 // 07777: chỉ lấy các bit quyền, bỏ bit loại tệp
        const val COLUMN_MT_PATH = "mt_path"
        const val COLUMN_MT_EXTRAS = "mt_extras"

        val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID, Root.COLUMN_MIME_TYPES, Root.COLUMN_FLAGS, Root.COLUMN_ICON, Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY, Root.COLUMN_DOCUMENT_ID,
        )

        val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS, Document.COLUMN_SIZE, COLUMN_MT_EXTRAS, COLUMN_MT_PATH,
        )

        /** Đuôi tệp văn bản mà MimeTypeMap của Android không biết: trả `text/plain` để app khác mở như văn bản. */
        val TEXT_EXTENSIONS = setOf("toml", "sh", "bash", "conf", "cfg", "ini", "log", "prop", "rc", "yaml", "yml", "env", "properties")
    }
}
