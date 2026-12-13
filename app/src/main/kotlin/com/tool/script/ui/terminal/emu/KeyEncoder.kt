package com.tool.script.ui.terminal.emu

/** Phím đặc biệt gửi vào terminal. */
enum class TermKeyCode { Up, Down, Left, Right, Home, End, PageUp, PageDown, Insert, Delete, Tab, Escape, Enter, Backspace, F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12 }

/** Đổi phím và chữ gõ thành chuỗi byte của xterm. Bit chỉnh: shift 1, alt 2, ctrl 4. */
object KeyEncoder {
    const val SHIFT = 1
    const val ALT = 2
    const val CTRL = 4

    fun key(key: TermKeyCode, mods: Int, appCursor: Boolean): String {
        val m = if (mods == 0) 0 else mods + 1
        fun csi(code: Char): String = if (m == 0) "\u001b[$code" else "\u001b[1;$m$code"
        fun ss3(code: Char): String = if (m == 0) (if (appCursor) "\u001bO$code" else "\u001b[$code") else "\u001b[1;$m$code"
        fun tilde(n: Int): String = if (m == 0) "\u001b[$n~" else "\u001b[$n;$m~"
        fun fn1(code: Char): String = if (m == 0) "\u001bO$code" else "\u001b[1;$m$code"
        return when (key) {
            TermKeyCode.Up -> ss3('A')
            TermKeyCode.Down -> ss3('B')
            TermKeyCode.Right -> ss3('C')
            TermKeyCode.Left -> ss3('D')
            TermKeyCode.Home -> ss3('H')
            TermKeyCode.End -> ss3('F')
            TermKeyCode.PageUp -> tilde(5)
            TermKeyCode.PageDown -> tilde(6)
            TermKeyCode.Insert -> tilde(2)
            TermKeyCode.Delete -> tilde(3)
            TermKeyCode.Tab -> if (mods and SHIFT != 0) "\u001b[Z" else "\t"
            TermKeyCode.Escape -> "\u001b"
            TermKeyCode.Enter -> if (mods and ALT != 0) "\u001b\r" else "\r"
            TermKeyCode.Backspace -> if (mods and ALT != 0) "\u001b\u007f" else "\u007f"
            TermKeyCode.F1 -> fn1('P')
            TermKeyCode.F2 -> fn1('Q')
            TermKeyCode.F3 -> fn1('R')
            TermKeyCode.F4 -> fn1('S')
            TermKeyCode.F5 -> tilde(15)
            TermKeyCode.F6 -> tilde(17)
            TermKeyCode.F7 -> tilde(18)
            TermKeyCode.F8 -> tilde(19)
            TermKeyCode.F9 -> tilde(20)
            TermKeyCode.F10 -> tilde(21)
            TermKeyCode.F11 -> tilde(23)
            TermKeyCode.F12 -> tilde(24)
        }
    }

    /** Chữ gõ kèm Ctrl / Alt: Ctrl+chữ = mã điều khiển; Alt thêm ESC phía trước. */
    fun text(text: String, mods: Int): String {
        if (mods == 0) return text
        val sb = StringBuilder()
        for (ch in text) {
            var out = ch.toString()
            if (mods and CTRL != 0) {
                val c = ch.lowercaseChar()
                out = when {
                    c in 'a'..'z' -> (c.code - 'a'.code + 1).toChar().toString()
                    ch == ' ' || ch == '@' || ch == '2' -> "\u0000"
                    ch == '[' || ch == '3' -> "\u001b"
                    ch == '\\' || ch == '4' -> "\u001c"
                    ch == ']' || ch == '5' -> "\u001d"
                    ch == '^' || ch == '6' -> "\u001e"
                    ch == '_' || ch == '7' || ch == '/' -> "\u001f"
                    ch == '?' || ch == '8' -> "\u007f"
                    else -> out
                }
            }
            if (mods and ALT != 0) sb.append('\u001b')
            sb.append(out)
        }
        return sb.toString()
    }

    /**
     * Dán: không bao giờ tự chạy lệnh, phải bấm Enter.
     * Chương trình bật dán an toàn (vim, nano...): bọc trong dấu hiệu dán an toàn. Còn lại (shell thường): bỏ các ký tự điều khiển (ESC...)
     * và bỏ xuống dòng cuối; mỗi xuống dòng ở giữa được gửi kèm Ctrl+V (nhập nguyên văn) để shell giữ nó trong dòng lệnh,
     * nhờ đó cả đoạn chạy như một lệnh khi bấm Enter thay vì từng dòng một.
     */
    fun paste(text: String, bracketed: Boolean): String {
        val unified = text.replace("\r\n", "\n").replace('\r', '\n')
        val clean = buildString { for (ch in unified) if (ch == '\n' || ch == '\t' || ch >= ' ' && ch != '\u007f') append(ch) }
        return if (bracketed) {
            "\u001b[200~" + clean.replace("\n", "\r") + "\u001b[201~"
        } else {
            clean.trimEnd('\n').replace("\n", "\u0016\n")
        }
    }
}
