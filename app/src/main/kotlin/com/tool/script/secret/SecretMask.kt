package com.tool.script.secret

/**
 * Thay giá trị bí mật bằng `***` trong đầu ra của lệnh trước khi hiện ở bất cứ đâu (log, banner, thông báo, lịch sử).
 * Chỉ lọc giá trị dài từ [MIN_LEN] ký tự để không làm hỏng đầu ra không liên quan; chỉ bắt đúng giá trị nguyên bản
 * (không bắt được dạng đã biến đổi như base64, băm, cắt một phần).
 * Đầu ra đến theo từng đoạn nên [feed] giữ lại phần đuôi chỉ khi nó có thể là phần đầu của một bí mật (bị cắt đôi giữa hai đoạn).
 */
class SecretMask(values: Collection<String>) {
    private val secrets = values.filter { it.length >= MIN_LEN }.distinct().sortedByDescending { it.length }
    private val maxLen = secrets.maxOfOrNull { it.length } ?: 0
    private val pending = StringBuilder()

    val active: Boolean get() = secrets.isNotEmpty()

    /** Lọc trọn một chuỗi (kết quả cuối của lệnh). */
    fun maskAll(text: String): String {
        if (!active) return text
        var s = text
        for (v in secrets) s = s.replace(v, MASK)
        return s
    }

    /** Lọc một đoạn đầu ra đang đến; trả về phần đã chắc chắn an toàn, phần đuôi nghi ngờ được giữ lại cho đoạn sau. */
    @Synchronized
    fun feed(chunk: String): String {
        if (!active) return chunk
        pending.append(chunk)
        val masked = maskAll(pending.toString())
        var hold = 0
        for (k in minOf(maxLen - 1, masked.length) downTo 1) {
            val tail = masked.substring(masked.length - k)
            if (secrets.any { it.startsWith(tail) }) {
                hold = k
                break
            }
        }
        pending.setLength(0)
        pending.append(masked, masked.length - hold, masked.length)
        return masked.substring(0, masked.length - hold)
    }

    /** Lệnh đã xong: trả nốt phần đang giữ (đã lọc). */
    @Synchronized
    fun flush(): String {
        if (!active) return ""
        val rest = maskAll(pending.toString())
        pending.setLength(0)
        return rest
    }

    companion object {
        const val MIN_LEN = 4
        const val MASK = "***"
    }
}
