package com.tool.script.secret

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.tool.script.util.ShellText
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM với khóa nằm trong Android Keystore (không xuất ra được). Mỗi giá trị gắn với `id` của nó (AAD):
 * chép file của id này sang id khác thì giải mã thất bại.
 */
internal object SecretCrypto {
    private const val KEY_ALIAS = "tool_script_secret_v1"
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    /** Kết quả = IV (12 byte) + bản mã + thẻ xác thực. */
    @Synchronized
    fun encrypt(id: String, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
        return cipher.iv + cipher.doFinal(plain)
    }

    @Synchronized
    fun decrypt(id: String, data: ByteArray): ByteArray {
        require(data.size > IV_LEN) { "short" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data, 0, IV_LEN))
        cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(data, IV_LEN, data.size - IV_LEN)
    }
}

/**
 * Một lượt chuẩn bị bí mật cho một lệnh: [prefix] là đoạn lệnh chèn trước script (đọc file tạm vào biến shell không export rồi xóa thư mục),
 * [values] là các giá trị thật để lọc `***` khỏi đầu ra. [cleanup] luôn phải được gọi khi lệnh kết thúc (kể cả lỗi / hủy).
 */
class SecretRun(val prefix: String, val values: List<String>, private val dir: File?) {
    fun cleanup() {
        runCatching { dir?.deleteRecursively() }
    }
}

/**
 * Kho giá trị của type `password`: mỗi id một file mã hóa ([SecretCrypto]) trong [dir] (`no_backup/secrets/<phạm vi>`, không vào Auto Backup).
 * Giá trị KHÔNG nằm trong kho biến của app nên không bao giờ được export vào môi trường của lệnh nào.
 * [tempRoot] là nơi tạo thư mục tạm quyền riêng tư cho từng lượt chạy lệnh có `secrets`.
 */
class SecretStore(private val dir: File, private val tempRoot: File) {
    /** Tăng mỗi khi tập giá trị đổi, để giao diện (`PasswordItem`) vẽ lại. */
    private var version by mutableIntStateOf(0)

    /** Số lần tập giá trị đã đổi; giao diện theo dõi để đọc lại. */
    val revision: Int get() = version

    private fun file(id: String): File? = if (ShellText.isValidVarName(id)) File(dir, id) else null

    /** Đã đặt giá trị cho [id] chưa. Đọc [version] nên giao diện tự cập nhật khi đặt / xóa. */
    fun has(id: String): Boolean {
        @Suppress("UNUSED_VARIABLE")
        val touch = version
        return file(id)?.isFile == true
    }

    /** Giá trị giải mã của [id]; null nếu chưa đặt hoặc không giải mã được (mất khóa Keystore, file hỏng). */
    fun get(id: String): String? {
        val f = file(id) ?: return null
        return try {
            if (f.isFile) String(SecretCrypto.decrypt(id, f.readBytes()), Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    fun set(id: String, value: String): Boolean {
        val f = file(id) ?: return false
        return try {
            dir.mkdirs()
            val tmp = File(dir, "$id.tmp")
            tmp.writeBytes(SecretCrypto.encrypt(id, value.toByteArray(Charsets.UTF_8)))
            ownerOnly(tmp)
            if (!tmp.renameTo(f)) {
                f.writeBytes(tmp.readBytes())
                ownerOnly(f)
                tmp.delete()
            }
            version++
            true
        } catch (_: Exception) {
            false
        }
    }

    fun delete(id: String) {
        val f = file(id) ?: return
        runCatching { f.delete() }
        version++
    }

    /**
     * Chuẩn bị bí mật [ids] (đã khai báo `secrets` ở thẻ) cho một lệnh. Giải mã vào thư mục tạm quyền chủ sở hữu, tên ngẫu nhiên;
     * [SecretRun.prefix] đọc từng file vào biến shell, `export` chúng (tiến trình con như `sh file.sh`, `python` cũng nhận được),
     * rồi xóa thư mục ngay, nên file chỉ tồn tại vài mili giây. Giá trị không nằm trong chuỗi lệnh (chỉ có đường dẫn file).
     * `unset` đứng trước để bỏ giá trị cũ trùng tên. Id chưa đặt giá trị thì biến không có (unset).
     * Biến export nên `env` của lệnh sẽ có giá trị thật; app che bằng cách thay giá trị bằng `***` trong mọi đầu ra ([SecretMask]).
     */
    fun prepare(ids: List<String>): SecretRun {
        val names = ids.filter { ShellText.isValidVarName(it) }.distinct()
        if (names.isEmpty()) return SecretRun("", emptyList(), null)
        val tmp = File(tempRoot, "sec-" + randomHex())
        val values = mutableListOf<String>()
        val reads = mutableListOf<String>()
        val exported = mutableListOf<String>()
        var made = false
        for (name in names) {
            val value = get(name) ?: continue
            if (!made) {
                made = tmp.mkdirs()
                if (!made) break
                ownerOnlyDir(tmp)
            }
            val f = File(tmp, name)
            try {
                f.createNewFile()
                ownerOnly(f)
                f.writeBytes(value.toByteArray(Charsets.UTF_8))
            } catch (_: Exception) {
                continue
            }
            values += value
            reads += "$name=\$(cat ${ShellText.quote(f.absolutePath)})"
            exported += name
        }
        val parts = mutableListOf("unset " + names.joinToString(" "))
        parts += reads
        if (exported.isNotEmpty()) parts += "export " + exported.joinToString(" ")
        if (made) parts += "rm -rf " + ShellText.quote(tmp.absolutePath)
        return SecretRun(parts.joinToString("; "), values, if (made) tmp else null)
    }

    private fun randomHex(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun ownerOnly(f: File) {
        f.setReadable(false, false)
        f.setWritable(false, false)
        f.setExecutable(false, false)
        f.setReadable(true, true)
        f.setWritable(true, true)
    }

    private fun ownerOnlyDir(d: File) {
        ownerOnly(d)
        d.setExecutable(true, true)
    }
}
