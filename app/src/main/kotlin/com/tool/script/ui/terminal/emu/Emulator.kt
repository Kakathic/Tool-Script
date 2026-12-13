package com.tool.script.ui.terminal.emu

/** Màu ô: -1 = mặc định, 0..255 = bảng màu, [RGB_FLAG] | 0xRRGGBB = màu thật. */
const val COLOR_DEFAULT = -1
const val RGB_FLAG = 0x01000000

const val A_BOLD = 1
const val A_FAINT = 2
const val A_ITALIC = 4
const val A_UNDERLINE = 8
const val A_BLINK = 16
const val A_INVERSE = 32
const val A_INVISIBLE = 64
const val A_STRIKE = 128

/** Ký hiệu nửa sau của ký tự rộng (2 ô). */
const val WIDE_TAIL = -1

/** Một dòng của lưới ký tự. [chars] = 0 là ô trống. */
class Row(cols: Int) {
    var chars = IntArray(cols)
    var fg = IntArray(cols) { COLOR_DEFAULT }
    var bg = IntArray(cols) { COLOR_DEFAULT }
    var attr = IntArray(cols)

    /** Dòng này nối tiếp xuống dòng dưới (tự xuống dòng do hết chiều rộng). */
    var wrapped = false

    val size: Int get() = chars.size

    fun resize(n: Int) {
        if (n == chars.size) return
        chars = chars.copyOf(n)
        attr = attr.copyOf(n)
        val oldFg = fg
        val oldBg = bg
        fg = IntArray(n) { if (it < oldFg.size) oldFg[it] else COLOR_DEFAULT }
        bg = IntArray(n) { if (it < oldBg.size) oldBg[it] else COLOR_DEFAULT }
    }

    fun fill(from: Int, to: Int, bgColor: Int) {
        for (i in from.coerceAtLeast(0) until to.coerceAtMost(chars.size)) {
            chars[i] = 0
            fg[i] = COLOR_DEFAULT
            bg[i] = bgColor
            attr[i] = 0
        }
    }

    fun copyCell(from: Int, to: Int) {
        chars[to] = chars[from]
        fg[to] = fg[from]
        bg[to] = bg[from]
        attr[to] = attr[from]
    }
}

private val DEC_GRAPHICS = HashMap<Int, Int>().apply {
    val src = "`abcdefghijklmnopqrstuvwxyz{|}~"
    val dst = intArrayOf(
        0x25C6, 0x2592, 0x2409, 0x240C, 0x240D, 0x240A, 0xB0, 0xB1, 0x2424, 0x240B, 0x2518, 0x2510, 0x250C, 0x2514, 0x253C,
        0x23BA, 0x23BB, 0x2500, 0x23BC, 0x23BD, 0x251C, 0x2524, 0x2534, 0x252C, 0x2502, 0x2264, 0x2265, 0x3C0, 0x2260, 0xA3, 0xB7,
    )
    src.forEachIndexed { i, c -> put(c.code, dst[i]) }
}

/** Độ rộng ô của ký tự: 0 (ký tự ghép, bỏ qua), 1 hoặc 2 (CJK, emoji). */
fun cpWidth(cp: Int): Int = when {
    cp in 0x300..0x36F || cp in 0x200B..0x200F || cp in 0x2028..0x202E || cp in 0xFE00..0xFE0F || cp in 0x20D0..0x20FF || cp == 0xFEFF -> 0
    cp < 0x1100 -> 1
    cp <= 0x115F || (cp in 0x2E80..0xA4CF && cp != 0x303F) || cp in 0xAC00..0xD7A3 || cp in 0xF900..0xFAFF ||
        cp in 0xFE30..0xFE6F || cp in 0xFF00..0xFF60 || cp in 0xFFE0..0xFFE6 || cp in 0x1F300..0x1F64F ||
        cp in 0x1F680..0x1F6FF || cp in 0x1F900..0x1F9FF || cp in 0x20000..0x3FFFD -> 2
    else -> 1
}

/**
 * Bộ giả lập terminal kiểu xterm (VT100/VT220 + phần mở rộng thường dùng): phân tích chuỗi điều khiển, giữ lưới ký tự,
 * cuộn ngược (scrollback), màn hình phụ (vim, htop...), chuột, dán an toàn (bracketed paste).
 * Mọi truy cập từ luồng khác phải bọc trong `synchronized(emu.lock)`.
 *
 * [onWrite] nhận các câu trả lời gửi ngược cho chương trình (vị trí con trỏ, nhận dạng thiết bị...), [onTitle] nhận tiêu đề cửa sổ (OSC 0/2).
 */
class TerminalEmulator(
    rows: Int,
    cols: Int,
    private val maxScrollback: Int = 3000,
    private val onWrite: (ByteArray) -> Unit,
    private val onTitle: (String) -> Unit = {},
) {
    val lock = Any()

    var rows = rows
        private set
    var cols = cols
        private set

    private var mainScreen = ArrayList<Row>().also { l -> repeat(rows) { l.add(Row(cols)) } }
    private var altScreen = ArrayList<Row>().also { l -> repeat(rows) { l.add(Row(cols)) } }
    private var screen = mainScreen
    private val scrollback = ArrayList<Row>()
    var altActive = false
        private set

    /** Tổng số dòng đã đẩy vào scrollback từ đầu phiên (giao diện dùng để giữ nguyên vị trí khi đang cuộn lên đọc). */
    var scrollbackAdded = 0L
        private set

    var cx = 0
        private set
    var cy = 0
        private set
    private var wrapPending = false

    private var curFg = COLOR_DEFAULT
    private var curBg = COLOR_DEFAULT
    private var curAttr = 0

    private var top = 0
    private var bottom = rows - 1
    private var tabs = BooleanArray(cols).also { for (i in 8 until cols step 8) it[i] = true }

    // Chế độ
    var appCursor = false
        private set
    var appKeypad = false
        private set
    var bracketedPaste = false
        private set
    var cursorVisible = true
        private set
    var mouseMode = 0
        private set
    var mouseSgr = false
        private set
    private var autowrap = true
    private var originMode = false
    private var insertMode = false

    // Bộ ký tự: G0 / G1, true = đồ họa DEC (vẽ khung)
    private val gfx = BooleanArray(2)
    private var shift = 0

    private class Saved(val cx: Int, val cy: Int, val fg: Int, val bg: Int, val attr: Int, val wrap: Boolean, val origin: Boolean, val g0: Boolean, val g1: Boolean, val shift: Int)

    private var savedMain: Saved? = null
    private var savedAlt: Saved? = null

    // Bộ phân tích
    private var state = S_GROUND
    private val params = IntArray(32)
    private val colon = BooleanArray(32)
    private var paramCount = 0
    private var cur = -1
    private var nextColon = false
    private var privMark = 0
    private var inter = 0
    private val osc = StringBuilder()
    private var utf8Cp = 0
    private var utf8Need = 0
    private var lastPrinted = 0

    val totalLines: Int get() = (if (altActive) 0 else scrollback.size) + rows

    /** Dòng thứ [i] tính từ đầu scrollback (0) tới dòng cuối màn hình ([totalLines] - 1). */
    fun lineAt(i: Int): Row {
        val sb = if (altActive) 0 else scrollback.size
        return if (i < sb) scrollback[i] else screen[(i - sb).coerceIn(0, rows - 1)]
    }

    /** Chỉ số dòng toàn cục của dòng đầu màn hình (vùng đang hoạt động). */
    val screenStart: Int get() = if (altActive) 0 else scrollback.size

    // ------------------------------------------------------------------ nhập dữ liệu

    fun append(buf: ByteArray, len: Int) {
        synchronized(lock) {
            for (i in 0 until len) feedByte(buf[i].toInt() and 0xFF)
        }
    }

    private fun feedByte(b: Int) {
        if (b < 0x80) {
            utf8Need = 0
            process(b)
            return
        }
        if (utf8Need > 0 && (b and 0xC0) == 0x80) {
            utf8Cp = (utf8Cp shl 6) or (b and 0x3F)
            if (--utf8Need == 0) process(utf8Cp)
            return
        }
        when {
            (b and 0xE0) == 0xC0 -> { utf8Cp = b and 0x1F; utf8Need = 1 }
            (b and 0xF0) == 0xE0 -> { utf8Cp = b and 0x0F; utf8Need = 2 }
            (b and 0xF8) == 0xF0 -> { utf8Cp = b and 0x07; utf8Need = 3 }
            else -> { utf8Need = 0; process(0xFFFD) }
        }
    }

    private fun process(c: Int) {
        // Ký tự điều khiển chạy ngay cả giữa chuỗi CSI.
        if (c < 0x20 && state != S_OSC && state != S_STRING) {
            if (c == 0x1B) { state = S_ESC; return }
            if (c == 0x18 || c == 0x1A) { state = S_GROUND; return }
            control(c)
            return
        }
        when (state) {
            S_GROUND -> if (c == 0x7F) Unit else putChar(c)
            S_ESC -> escape(c)
            S_ESC_INTER -> {
                if (c in 0x20..0x2F) return
                escInter(c)
            }
            S_CSI -> csiByte(c)
            S_OSC -> when {
                c == 0x07 -> { finishOsc(); state = S_GROUND }
                c == 0x1B -> state = S_OSC_ESC
                c < 0x20 -> Unit
                else -> if (osc.length < 4096) osc.appendCodePoint(c)
            }
            S_OSC_ESC -> { finishOsc(); state = S_GROUND; if (c != '\\'.code) escape(c) }
            S_STRING -> when {
                c == 0x1B -> state = S_STRING_ESC
                c == 0x07 -> state = S_GROUND
            }
            S_STRING_ESC -> { state = S_GROUND; if (c != '\\'.code) escape(c) }
            S_CHARSET -> {
                val idx = charsetTarget
                gfx[idx] = c == '0'.code
                state = S_GROUND
            }
        }
    }

    private var charsetTarget = 0

    private fun control(c: Int) {
        when (c) {
            0x08 -> { if (cx > 0) cx--; wrapPending = false }
            0x09 -> { tabForward(1) }
            0x0A, 0x0B, 0x0C -> { index(); wrapPending = false }
            0x0D -> { cx = 0; wrapPending = false }
            0x0E -> shift = 1
            0x0F -> shift = 0
            else -> Unit
        }
    }

    private fun escape(c: Int) {
        when (c) {
            '['.code -> { state = S_CSI; paramCount = 0; cur = -1; nextColon = false; privMark = 0; inter = 0 }
            ']'.code -> { state = S_OSC; osc.setLength(0) }
            'P'.code, 'X'.code, '^'.code, '_'.code -> state = S_STRING
            '('.code -> { state = S_CHARSET; charsetTarget = 0 }
            ')'.code -> { state = S_CHARSET; charsetTarget = 1 }
            '*'.code, '+'.code -> { state = S_CHARSET; charsetTarget = 1 }
            '7'.code -> { saveCursor(); state = S_GROUND }
            '8'.code -> { restoreCursor(); state = S_GROUND }
            'D'.code -> { index(); state = S_GROUND }
            'E'.code -> { cx = 0; index(); state = S_GROUND }
            'H'.code -> { if (cx < cols) tabs[cx] = true; state = S_GROUND }
            'M'.code -> { reverseIndex(); state = S_GROUND }
            'c'.code -> { reset(); state = S_GROUND }
            '='.code -> { appKeypad = true; state = S_GROUND }
            '>'.code -> { appKeypad = false; state = S_GROUND }
            '#'.code, ' '.code, '%'.code -> state = S_ESC_INTER
            else -> state = S_GROUND
        }
    }

    private fun escInter(c: Int) {
        // ESC # 8 (DECALN): lấp đầy bằng chữ E
        if (c == '8'.code) {
            for (r in 0 until rows) for (x in 0 until cols) screen[r].chars[x] = 'E'.code
        }
        state = S_GROUND
    }

    private fun finishOsc() {
        val s = osc.toString()
        val semi = s.indexOf(';')
        if (semi > 0) {
            val code = s.substring(0, semi).toIntOrNull()
            if (code == 0 || code == 2) onTitle(s.substring(semi + 1))
        }
    }

    // ------------------------------------------------------------------ CSI

    private fun csiByte(c: Int) {
        when {
            c in 0x30..0x39 -> {
                cur = (if (cur < 0) 0 else cur) * 10 + (c - 0x30)
                if (cur > 1_000_000) cur = 1_000_000
            }
            c == ';'.code || c == ':'.code -> {
                pushParam()
                nextColon = c == ':'.code
            }
            c in 0x3C..0x3F -> privMark = c
            c in 0x20..0x2F -> inter = c
            c in 0x40..0x7E -> {
                pushParam(last = true)
                state = S_GROUND
                csiDispatch(c)
            }
            else -> state = S_GROUND
        }
    }

    private fun pushParam(last: Boolean = false) {
        if (last && cur < 0 && paramCount == 0 && !nextColon) return
        if (paramCount < params.size) {
            params[paramCount] = if (cur < 0) 0 else cur
            colon[paramCount] = nextColon
            paramCount++
        }
        cur = -1
        nextColon = false
    }

    private fun p(i: Int, def: Int): Int = if (i < paramCount && params[i] > 0) params[i] else def

    private fun csiDispatch(f: Int) {
        if (privMark == '?'.code) {
            when (f) {
                'h'.code -> for (i in 0 until paramCount) setPrivateMode(params[i], true)
                'l'.code -> for (i in 0 until paramCount) setPrivateMode(params[i], false)
            }
            return
        }
        if (privMark == '>'.code) {
            if (f == 'c'.code) reply("\u001b[>41;320;0c")
            return
        }
        if (privMark != 0) return
        if (inter == '!'.code) {
            if (f == 'p'.code) softReset()
            return
        }
        if (inter != 0) return
        when (f.toChar()) {
            '@' -> insertChars(p(0, 1))
            'A' -> moveY(-p(0, 1))
            'B', 'e' -> moveY(p(0, 1))
            'C', 'a' -> { cx = (cx + p(0, 1)).coerceAtMost(cols - 1); wrapPending = false }
            'D' -> { cx = (cx - p(0, 1)).coerceAtLeast(0); wrapPending = false }
            'E' -> { moveY(p(0, 1)); cx = 0 }
            'F' -> { moveY(-p(0, 1)); cx = 0 }
            'G', '`' -> { cx = (p(0, 1) - 1).coerceIn(0, cols - 1); wrapPending = false }
            'H', 'f' -> setCursor(p(1, 1) - 1, p(0, 1) - 1)
            'I' -> tabForward(p(0, 1))
            'J' -> eraseDisplay(if (paramCount > 0) params[0] else 0)
            'K' -> eraseLine(if (paramCount > 0) params[0] else 0)
            'L' -> insertLines(p(0, 1))
            'M' -> deleteLines(p(0, 1))
            'P' -> deleteChars(p(0, 1))
            'S' -> scrollUp(p(0, 1))
            'T' -> scrollDown(p(0, 1))
            'X' -> { screen[cy].fill(cx, cx + p(0, 1), curBg); wrapPending = false }
            'Z' -> tabBackward(p(0, 1))
            'b' -> { val ch = lastPrinted; if (ch != 0) repeat(p(0, 1).coerceAtMost(cols * rows)) { putChar(ch) } }
            'c' -> reply("\u001b[?64;1;2;6;9;15;18;21;22c")
            'd' -> setCursor(cx, p(0, 1) - 1)
            'g' -> { val m = if (paramCount > 0) params[0] else 0; if (m == 0) { if (cx < cols) tabs[cx] = false } else if (m == 3) tabs.fill(false) }
            'h' -> for (i in 0 until paramCount) if (params[i] == 4) insertMode = true
            'l' -> for (i in 0 until paramCount) if (params[i] == 4) insertMode = false
            'm' -> sgr()
            'n' -> {
                when (if (paramCount > 0) params[0] else 0) {
                    5 -> reply("\u001b[0n")
                    6 -> reply("\u001b[${(if (originMode) cy - top else cy) + 1};${cx + 1}R")
                }
            }
            'r' -> {
                val t = p(0, 1) - 1
                val b = p(1, rows) - 1
                if (t in 0 until b && b < rows) {
                    top = t
                    bottom = b
                    setCursor(0, 0)
                }
            }
            's' -> saveCursor()
            'u' -> restoreCursor()
            else -> Unit
        }
    }

    private fun setPrivateMode(mode: Int, on: Boolean) {
        when (mode) {
            1 -> appCursor = on
            6 -> { originMode = on; setCursor(0, 0) }
            7 -> autowrap = on
            25 -> cursorVisible = on
            47, 1047 -> switchScreen(on, save = false)
            1049 -> switchScreen(on, save = true)
            1000, 1002, 1003 -> mouseMode = if (on) mode else if (mouseMode == mode) 0 else mouseMode
            1006 -> mouseSgr = on
            2004 -> bracketedPaste = on
            else -> Unit
        }
    }

    private fun switchScreen(toAlt: Boolean, save: Boolean) {
        if (toAlt == altActive) return
        if (toAlt) {
            if (save) savedMain = capture()
            altActive = true
            screen = altScreen
            for (r in screen) r.fill(0, cols, COLOR_DEFAULT)
            top = 0
            bottom = rows - 1
        } else {
            altActive = false
            screen = mainScreen
            top = 0
            bottom = rows - 1
            if (save) savedMain?.let { restoreFrom(it) }
        }
        wrapPending = false
    }

    private fun sgr() {
        if (paramCount == 0) {
            curFg = COLOR_DEFAULT; curBg = COLOR_DEFAULT; curAttr = 0
            return
        }
        var i = 0
        while (i < paramCount) {
            when (val v = params[i]) {
                0 -> { curFg = COLOR_DEFAULT; curBg = COLOR_DEFAULT; curAttr = 0 }
                1 -> curAttr = curAttr or A_BOLD
                2 -> curAttr = curAttr or A_FAINT
                3 -> curAttr = curAttr or A_ITALIC
                4 -> curAttr = curAttr or A_UNDERLINE
                5, 6 -> curAttr = curAttr or A_BLINK
                7 -> curAttr = curAttr or A_INVERSE
                8 -> curAttr = curAttr or A_INVISIBLE
                9 -> curAttr = curAttr or A_STRIKE
                21 -> curAttr = curAttr or A_UNDERLINE
                22 -> curAttr = curAttr and (A_BOLD or A_FAINT).inv()
                23 -> curAttr = curAttr and A_ITALIC.inv()
                24 -> curAttr = curAttr and A_UNDERLINE.inv()
                25 -> curAttr = curAttr and A_BLINK.inv()
                27 -> curAttr = curAttr and A_INVERSE.inv()
                28 -> curAttr = curAttr and A_INVISIBLE.inv()
                29 -> curAttr = curAttr and A_STRIKE.inv()
                in 30..37 -> curFg = v - 30
                in 40..47 -> curBg = v - 40
                in 90..97 -> curFg = v - 90 + 8
                in 100..107 -> curBg = v - 100 + 8
                39 -> curFg = COLOR_DEFAULT
                49 -> curBg = COLOR_DEFAULT
                38, 48 -> {
                    val isFg = v == 38
                    val mode = if (i + 1 < paramCount) params[i + 1] else 0
                    if (mode == 5 && i + 2 < paramCount) {
                        val idx = params[i + 2].coerceIn(0, 255)
                        if (isFg) curFg = idx else curBg = idx
                        i += 2
                    } else if (mode == 2) {
                        // Dạng `38;2;r;g;b` hoặc dạng dấu hai chấm `38:2::r:g:b` (có thêm tham số vùng màu).
                        var at = i + 2
                        if (colon[i + 1] && i + 5 < paramCount && colon[i + 2]) at++
                        if (at + 2 < paramCount) {
                            val rgb = RGB_FLAG or ((params[at] and 255) shl 16) or ((params[at + 1] and 255) shl 8) or (params[at + 2] and 255)
                            if (isFg) curFg = rgb else curBg = rgb
                            i = at + 2
                        } else {
                            i = paramCount
                        }
                    }
                }
            }
            i++
        }
    }

    // ------------------------------------------------------------------ vẽ ký tự và di chuyển con trỏ

    private fun putChar(cp0: Int) {
        var cp = cp0
        if (gfx[shift] && cp in 0x60..0x7E) cp = DEC_GRAPHICS[cp] ?: cp
        val w = cpWidth(cp)
        if (w == 0) return
        lastPrinted = cp
        if (wrapPending) {
            if (autowrap) {
                screen[cy].wrapped = true
                cx = 0
                index()
            }
            wrapPending = false
        }
        if (w == 2 && cx >= cols - 1) {
            if (!autowrap) return
            screen[cy].fill(cx, cx + 1, curBg)
            screen[cy].wrapped = true
            cx = 0
            index()
        }
        val row = screen[cy]
        if (insertMode) shiftRight(row, cx, w)
        clearWideAround(row, cx)
        if (w == 2) clearWideAround(row, cx + 1)
        setCell(row, cx, cp)
        if (w == 2) {
            setCell(row, cx + 1, WIDE_TAIL)
        }
        cx += w
        if (cx >= cols) {
            cx = cols - 1
            wrapPending = autowrap
        }
    }

    private fun setCell(row: Row, x: Int, cp: Int) {
        row.chars[x] = cp
        row.fg[x] = curFg
        row.bg[x] = curBg
        row.attr[x] = curAttr
    }

    /** Ghi đè nửa của ký tự rộng thì xóa nửa còn lại để không còn nửa ký tự. */
    private fun clearWideAround(row: Row, x: Int) {
        if (x >= cols) return
        if (row.chars[x] == WIDE_TAIL && x > 0) row.chars[x - 1] = 0
        if (x + 1 < cols && row.chars[x + 1] == WIDE_TAIL && cpWidth(row.chars[x]) == 2) row.chars[x + 1] = 0
    }

    private fun shiftRight(row: Row, x: Int, n: Int) {
        for (i in cols - 1 downTo x + n) row.copyCell(i - n, i)
    }

    private fun setCursor(x: Int, y: Int) {
        val ty = if (originMode) (y + top).coerceIn(top, bottom) else y.coerceIn(0, rows - 1)
        cy = ty
        cx = x.coerceIn(0, cols - 1)
        wrapPending = false
    }

    private fun moveY(d: Int) {
        val minY = if (cy >= top) top else 0
        val maxY = if (cy <= bottom) bottom else rows - 1
        cy = (cy + d).coerceIn(minY, maxY)
        wrapPending = false
    }

    private fun index() {
        if (cy == bottom) scrollUp(1) else if (cy < rows - 1) cy++
    }

    private fun reverseIndex() {
        if (cy == top) scrollDown(1) else if (cy > 0) cy--
        wrapPending = false
    }

    private fun newRow() = Row(cols).also { if (curBg != COLOR_DEFAULT) it.fill(0, cols, curBg) }

    private fun scrollUp(n: Int) {
        repeat(n.coerceAtMost(bottom - top + 1)) {
            val removed = screen.removeAt(top)
            if (top == 0 && !altActive) {
                scrollback.add(removed)
                scrollbackAdded++
                if (scrollback.size > maxScrollback) scrollback.removeAt(0)
            }
            screen.add(bottom, newRow())
        }
    }

    private fun scrollDown(n: Int) {
        repeat(n.coerceAtMost(bottom - top + 1)) {
            screen.removeAt(bottom)
            screen.add(top, newRow())
        }
    }

    private fun insertLines(n: Int) {
        if (cy < top || cy > bottom) return
        repeat(n.coerceAtMost(bottom - cy + 1)) {
            screen.removeAt(bottom)
            screen.add(cy, newRow())
        }
        cx = 0
        wrapPending = false
    }

    private fun deleteLines(n: Int) {
        if (cy < top || cy > bottom) return
        repeat(n.coerceAtMost(bottom - cy + 1)) {
            screen.removeAt(cy)
            screen.add(bottom, newRow())
        }
        cx = 0
        wrapPending = false
    }

    private fun insertChars(n: Int) {
        val row = screen[cy]
        val k = n.coerceAtMost(cols - cx)
        for (i in cols - 1 downTo cx + k) row.copyCell(i - k, i)
        row.fill(cx, cx + k, curBg)
        wrapPending = false
    }

    private fun deleteChars(n: Int) {
        val row = screen[cy]
        val k = n.coerceAtMost(cols - cx)
        for (i in cx until cols - k) row.copyCell(i + k, i)
        row.fill(cols - k, cols, curBg)
        wrapPending = false
    }

    private fun eraseLine(mode: Int) {
        val row = screen[cy]
        when (mode) {
            0 -> row.fill(cx, cols, curBg)
            1 -> row.fill(0, cx + 1, curBg)
            2 -> row.fill(0, cols, curBg)
        }
        if (mode != 1) row.wrapped = false
        wrapPending = false
    }

    private fun eraseDisplay(mode: Int) {
        when (mode) {
            0 -> { screen[cy].fill(cx, cols, curBg); for (r in cy + 1 until rows) screen[r].fill(0, cols, curBg) }
            1 -> { for (r in 0 until cy) screen[r].fill(0, cols, curBg); screen[cy].fill(0, cx + 1, curBg) }
            2 -> for (r in 0 until rows) screen[r].fill(0, cols, curBg)
            3 -> scrollback.clear()
        }
        wrapPending = false
    }

    private fun tabForward(n: Int) {
        repeat(n) {
            var x = cx + 1
            while (x < cols - 1 && !tabs[x]) x++
            cx = x.coerceAtMost(cols - 1)
        }
        wrapPending = false
    }

    private fun tabBackward(n: Int) {
        repeat(n) {
            var x = cx - 1
            while (x > 0 && !tabs[x]) x--
            cx = x.coerceAtLeast(0)
        }
        wrapPending = false
    }

    private fun capture() = Saved(cx, cy, curFg, curBg, curAttr, wrapPending, originMode, gfx[0], gfx[1], shift)

    private fun restoreFrom(s: Saved) {
        cx = s.cx.coerceIn(0, cols - 1)
        cy = s.cy.coerceIn(0, rows - 1)
        curFg = s.fg; curBg = s.bg; curAttr = s.attr
        wrapPending = s.wrap
        originMode = s.origin
        gfx[0] = s.g0; gfx[1] = s.g1; shift = s.shift
    }

    private fun saveCursor() {
        if (altActive) savedAlt = capture() else savedMain = capture()
    }

    private fun restoreCursor() {
        (if (altActive) savedAlt else savedMain)?.let { restoreFrom(it) }
    }

    private fun softReset() {
        curFg = COLOR_DEFAULT; curBg = COLOR_DEFAULT; curAttr = 0
        top = 0; bottom = rows - 1
        autowrap = true; originMode = false; insertMode = false; appCursor = false; appKeypad = false; cursorVisible = true
        gfx.fill(false); shift = 0
    }

    private fun reset() {
        softReset()
        switchScreen(false, save = false)
        for (r in mainScreen) r.fill(0, cols, COLOR_DEFAULT)
        scrollback.clear()
        cx = 0; cy = 0; wrapPending = false
        mouseMode = 0; mouseSgr = false; bracketedPaste = false
        tabs.fill(false)
        for (i in 8 until cols step 8) tabs[i] = true
    }

    private fun reply(s: String) = onWrite(s.toByteArray(Charsets.UTF_8))

    // ------------------------------------------------------------------ đổi kích thước

    fun resize(newRows: Int, newCols: Int) {
        synchronized(lock) {
            if (newRows < 1 || newCols < 1 || (newRows == rows && newCols == cols)) return
            val reflow = newCols != cols
            if (reflow) {
                // Đổi số cột (vd. phóng to/thu nhỏ chữ): xếp lại chữ theo chiều rộng mới thay vì cắt bỏ phần dư.
                reflowMain(newRows, newCols)
            } else if (!altActive) {
                // Màn hình chính: giữ nội dung quanh con trỏ, thiếu chỗ thì đẩy dòng đầu vào scrollback, dư chỗ thì kéo lại từ scrollback.
                var cyNow = cy
                while (mainScreen.size > newRows) {
                    // Bớt dòng trống phía dưới con trỏ trước; chỉ khi con trỏ sắp ra khỏi màn hình mới đẩy dòng đầu vào scrollback.
                    if (cyNow < mainScreen.size - 1) {
                        mainScreen.removeAt(mainScreen.size - 1)
                    } else if (cyNow > 0) {
                        scrollback.add(mainScreen.removeAt(0))
                        scrollbackAdded++
                        cyNow--
                    } else {
                        mainScreen.removeAt(mainScreen.size - 1)
                    }
                }
                while (mainScreen.size < newRows) {
                    if (scrollback.isNotEmpty()) {
                        mainScreen.add(0, scrollback.removeAt(scrollback.size - 1))
                        cyNow++
                    } else {
                        mainScreen.add(Row(cols))
                    }
                }
                cy = cyNow
            } else {
                while (mainScreen.size > newRows) mainScreen.removeAt(mainScreen.size - 1)
                while (mainScreen.size < newRows) mainScreen.add(Row(cols))
            }
            // Màn hình phụ (vim, htop...) không xếp lại chữ: chương trình tự vẽ lại khi nhận SIGWINCH.
            while (altScreen.size > newRows) altScreen.removeAt(altScreen.size - 1)
            while (altScreen.size < newRows) altScreen.add(Row(cols))
            for (r in mainScreen) r.resize(newCols)
            for (r in altScreen) r.resize(newCols)
            for (r in scrollback) r.resize(newCols)
            screen = if (altActive) altScreen else mainScreen
            rows = newRows
            cols = newCols
            top = 0
            bottom = rows - 1
            cy = cy.coerceIn(0, rows - 1)
            cx = cx.coerceIn(0, cols - 1)
            wrapPending = false
            tabs = BooleanArray(cols).also { for (i in 8 until cols step 8) it[i] = true }
        }
    }

    // ------------------------------------------------------------------ xếp lại chữ khi đổi số cột

    private fun isBlankCell(r: Row, i: Int) = r.chars[i] == 0 && r.bg[i] == COLOR_DEFAULT && r.attr[i] == 0

    private fun isBlankRow(r: Row): Boolean {
        for (i in 0 until r.size) if (!isBlankCell(r, i)) return false
        return true
    }

    private fun isWideHead(cp: Int) = cp > 0 && cpWidth(cp) == 2

    /** Bộ đệm ô tăng dần dùng để ghép các dòng bị tự xuống dòng thành một dòng logic. */
    private class CellBuf {
        var ch = IntArray(256)
        var fg = IntArray(256)
        var bg = IntArray(256)
        var at = IntArray(256)
        var len = 0

        private fun ensure(n: Int) {
            if (n <= ch.size) return
            val m = maxOf(n, ch.size * 2)
            ch = ch.copyOf(m)
            fg = fg.copyOf(m)
            bg = bg.copyOf(m)
            at = at.copyOf(m)
        }

        fun append(r: Row, n: Int) {
            ensure(len + n)
            System.arraycopy(r.chars, 0, ch, len, n)
            System.arraycopy(r.fg, 0, fg, len, n)
            System.arraycopy(r.bg, 0, bg, len, n)
            System.arraycopy(r.attr, 0, at, len, n)
            len += n
        }

        fun padTo(n: Int) {
            if (n <= len) return
            ensure(n)
            for (k in len until n) {
                ch[k] = 0
                fg[k] = COLOR_DEFAULT
                bg[k] = COLOR_DEFAULT
                at[k] = 0
            }
            len = n
        }
    }

    /**
     * Xếp lại toàn bộ màn hình chính và scrollback theo [newCols] cột: các dòng bị tự xuống dòng (Row.wrapped) được nối lại
     * thành dòng logic rồi cắt lại theo chiều rộng mới, nên thu hẹp thì chữ xuống dòng, nới rộng thì chữ nối lại.
     * Con trỏ được đưa theo đúng ký tự cũ. Dòng trống dưới cùng bị bỏ, phần thừa phía trên chuyển vào scrollback.
     */
    private fun reflowMain(newRows: Int, newCols: Int) {
        val oldCols = cols
        // Khi đang ở màn hình phụ, con trỏ của màn hình chính nằm trong savedMain.
        val sv = if (altActive) savedMain else null
        val curX = if (altActive) (sv?.cx ?: 0) else cx
        val curY = if (altActive) (sv?.cy ?: 0) else cy
        val pend = if (altActive) (sv?.wrap ?: false) else wrapPending

        val old = ArrayList<Row>(scrollback.size + mainScreen.size)
        old.addAll(scrollback)
        old.addAll(mainScreen)
        val curRow = scrollback.size + curY.coerceIn(0, mainScreen.size - 1)
        val curCol = curX.coerceIn(0, oldCols - 1) + if (pend) 1 else 0

        // Dòng cuối có nội dung (hoặc chứa con trỏ); các dòng trống phía dưới bị bỏ.
        var last = curRow
        for (i in old.size - 1 downTo curRow + 1) {
            if (!isBlankRow(old[i])) {
                last = i
                break
            }
        }

        val out = ArrayList<Row>()
        val buf = CellBuf()
        var newCurRow = 0
        var newCurCol = 0
        var i = 0
        while (i <= last) {
            var j = i
            while (j < old.size - 1 && old[j].wrapped) j++
            buf.len = 0
            var cursorPos = -1
            for (k in i..j) {
                val r = old[k]
                var n = r.size
                if (k < j) {
                    // Dòng bị tự xuống dòng: bỏ ô đệm trống ở cuối nếu ký tự rộng bị đẩy xuống dòng sau.
                    if (n > 0 && r.chars[n - 1] == 0 && isWideHead(old[k + 1].chars[0])) n--
                } else {
                    while (n > 0 && isBlankCell(r, n - 1)) n--
                }
                if (k == curRow) cursorPos = buf.len + curCol
                buf.append(r, n)
            }
            if (cursorPos >= 0) buf.padTo(cursorPos + 1)

            val len = buf.len
            if (len == 0) {
                out.add(Row(newCols))
            } else {
                var start = 0
                while (start < len) {
                    var end = minOf(start + newCols, len)
                    // Không tách đôi ký tự rộng: nửa đầu ở cuối dòng thì đẩy cả ký tự xuống dòng sau.
                    if (end < len && end - start > 1 && buf.ch[end] == WIDE_TAIL) end--
                    val row = Row(newCols)
                    val n = end - start
                    System.arraycopy(buf.ch, start, row.chars, 0, n)
                    System.arraycopy(buf.fg, start, row.fg, 0, n)
                    System.arraycopy(buf.bg, start, row.bg, 0, n)
                    System.arraycopy(buf.at, start, row.attr, 0, n)
                    row.wrapped = end < len
                    if (cursorPos in start until end) {
                        newCurRow = out.size
                        newCurCol = cursorPos - start
                    }
                    out.add(row)
                    start = end
                }
            }
            i = j + 1
        }

        // Neo phần dưới cùng của nội dung vào đáy màn hình, nhưng luôn giữ con trỏ trong màn hình.
        val total = out.size
        val firstShown = (total - newRows).coerceAtLeast(0).coerceAtMost(newCurRow)
        val newScroll = ArrayList<Row>(out.subList(0, firstShown))
        if (newScroll.size > maxScrollback) newScroll.subList(0, newScroll.size - maxScrollback).clear()
        val newScreen = ArrayList<Row>(out.subList(firstShown, minOf(total, firstShown + newRows)))
        while (newScreen.size < newRows) newScreen.add(Row(newCols))

        scrollback.clear()
        scrollback.addAll(newScroll)
        mainScreen = newScreen

        val newCy = (newCurRow - firstShown).coerceIn(0, newRows - 1)
        val newCx = newCurCol.coerceIn(0, newCols - 1)
        if (altActive) {
            if (sv != null) savedMain = Saved(newCx, newCy, sv.fg, sv.bg, sv.attr, false, sv.origin, sv.g0, sv.g1, sv.shift)
        } else {
            cy = newCy
            cx = newCx
        }
    }

    // ------------------------------------------------------------------ chuột và văn bản

    /** Gửi sự kiện chuột cho chương trình (khi nó bật chế độ chuột). [button]: 0 trái, 1 giữa, 2 phải, 64 cuộn lên, 65 cuộn xuống. x, y từ 0. */
    fun sendMouse(button: Int, x: Int, y: Int, press: Boolean) {
        if (mouseMode == 0) return
        val cx1 = x + 1
        val cy1 = y + 1
        if (mouseSgr) {
            reply("\u001b[<$button;$cx1;$cy1${if (press) 'M' else 'm'}")
        } else if (cx1 <= 222 && cy1 <= 222) {
            val b = if (press) button else 3
            onWrite(byteArrayOf(0x1B, '['.code.toByte(), 'M'.code.toByte(), (32 + b).toByte(), (32 + cx1).toByte(), (32 + cy1).toByte()))
        }
    }

    /** Văn bản từ ô ([r1], [c1]) tới ô ([r2], [c2]) (chỉ số dòng toàn cục, gồm cả hai đầu), bỏ khoảng trắng cuối dòng. */
    fun text(r1: Int, c1: Int, r2: Int, c2: Int): String = synchronized(lock) {
        val sb = StringBuilder()
        for (r in r1.coerceAtLeast(0)..r2.coerceAtMost(totalLines - 1)) {
            val row = lineAt(r)
            val from = if (r == r1) c1.coerceIn(0, cols) else 0
            val to = if (r == r2) (c2 + 1).coerceIn(0, cols) else cols
            val line = StringBuilder()
            for (x in from until to) {
                val ch = row.chars[x]
                if (ch == WIDE_TAIL) continue
                line.appendCodePoint(if (ch == 0) ' '.code else ch)
            }
            val trimmed = if (r == r2 && to < cols) line.toString() else line.toString().trimEnd()
            sb.append(trimmed)
            if (r != r2 && !row.wrapped) sb.append('\n')
        }
        sb.toString()
    }

    /** Xóa màn hình và scrollback (menu "Xóa màn hình"); con trỏ về góc trên. */
    fun clearAll() {
        synchronized(lock) {
            if (!altActive) {
                eraseDisplay(2)
                eraseDisplay(3)
                cx = 0
                cy = 0
                wrapPending = false
            }
        }
    }

    fun allText(): String = text(0, 0, totalLines - 1, cols - 1).trimEnd()

    private companion object {
        const val S_GROUND = 0
        const val S_ESC = 1
        const val S_ESC_INTER = 2
        const val S_CSI = 3
        const val S_OSC = 4
        const val S_OSC_ESC = 5
        const val S_STRING = 6
        const val S_STRING_ESC = 7
        const val S_CHARSET = 8
    }
}
