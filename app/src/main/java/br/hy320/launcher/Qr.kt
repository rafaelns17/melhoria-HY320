package br.hy320.launcher

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Gerador de QR Code mínimo, sem biblioteca: modo byte, correção L, versões 1-5 (até 106 bytes).
 * shortcut: máscara fixa 0 (válida, só não é a de menor penalidade); se algum leitor falhar, implementar a escolha de máscara.
 */
object Qr {
    private val DATA = intArrayOf(0, 19, 34, 55, 80, 108)   // palavras de dados por versão (nível L)
    private val ECC = intArrayOf(0, 7, 10, 15, 20, 26)      // palavras de correção por versão

    fun bitmap(text: String): Bitmap {
        val m = encode(text)
        val n = m.size
        val s = 8      // pixels por módulo
        val b = 4      // margem branca (zona silenciosa)
        val dim = (n + 2 * b) * s
        val px = IntArray(dim * dim) { Color.WHITE }
        for (y in 0 until n) for (x in 0 until n) if (m[y][x]) {
            for (dy in 0 until s) for (dx in 0 until s) px[((y + b) * s + dy) * dim + (x + b) * s + dx] = Color.BLACK
        }
        return Bitmap.createBitmap(px, dim, dim, Bitmap.Config.ARGB_8888)
    }

    fun encode(text: String): Array<BooleanArray> {
        val bytes = text.toByteArray()
        val ver = (1..5).firstOrNull { bytes.size <= DATA[it] - 2 } ?: error("texto longo demais para o QR")
        val size = 17 + 4 * ver

        // 1) bits dos dados: modo byte (0100) + tamanho (8 bits) + bytes + terminador + preenchimento
        val bits = ArrayList<Int>()
        fun put(v: Int, n: Int) { for (i in n - 1 downTo 0) bits.add((v ushr i) and 1) }
        put(4, 4); put(bytes.size, 8)
        for (b in bytes) put(b.toInt() and 0xFF, 8)
        put(0, minOf(4, DATA[ver] * 8 - bits.size))
        while (bits.size % 8 != 0) bits.add(0)
        val data = IntArray(DATA[ver])
        for (i in bits.indices) data[i / 8] = data[i / 8] or (bits[i] shl (7 - i % 8))
        var n = bits.size / 8
        var pad = 0xEC
        while (n < data.size) { data[n++] = pad; pad = pad xor 0xFD }
        val cw = data + rs(data, ECC[ver])

        // 2) padrões fixos
        val m = Array(size) { BooleanArray(size) }
        val fn = Array(size) { BooleanArray(size) }   // true = módulo de função (não recebe dados)
        fun set(x: Int, y: Int, dark: Boolean) { m[y][x] = dark; fn[y][x] = true }
        for (i in 0 until size) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
        fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx; val y = cy + dy
                if (x in 0 until size && y in 0 until size) {
                    val d = maxOf(abs(dx), abs(dy))
                    set(x, y, d != 2 && d != 4)
                }
            }
        }
        finder(3, 3); finder(size - 4, 3); finder(3, size - 4)
        if (ver > 1) {
            val c = size - 7
            for (dy in -2..2) for (dx in -2..2) set(c + dx, c + dy, maxOf(abs(dx), abs(dy)) != 1)
        }
        // informação de formato: nível L (01) + máscara 0
        val fmt = 8
        var r = fmt
        repeat(10) { r = (r shl 1) xor ((r ushr 9) * 0x537) }
        val fb = ((fmt shl 10) or r) xor 0x5412
        fun bit(i: Int) = ((fb ushr i) and 1) != 0
        for (i in 0..5) set(8, i, bit(i))
        set(8, 7, bit(6)); set(8, 8, bit(7)); set(7, 8, bit(8))
        for (i in 9..14) set(14 - i, 8, bit(i))
        for (i in 0..7) set(size - 1 - i, 8, bit(i))
        for (i in 8..14) set(8, size - 15 + i, bit(i))
        set(8, size - 8, true)

        // 3) dados em zigue-zague
        var k = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (v in 0 until size) for (j in 0..1) {
                val x = right - j
                val y = if (((right + 1) and 2) == 0) size - 1 - v else v
                if (!fn[y][x] && k < cw.size * 8) {
                    m[y][x] = ((cw[k ushr 3] ushr (7 - (k and 7))) and 1) != 0
                    k++
                }
            }
            right -= 2
        }
        // 4) máscara 0
        for (y in 0 until size) for (x in 0 until size) if (!fn[y][x] && (x + y) % 2 == 0) m[y][x] = !m[y][x]
        return m
    }

    private fun mul(a: Int, b: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((b ushr i) and 1) * a)
        }
        return z
    }

    private fun rs(data: IntArray, n: Int): IntArray {
        val div = IntArray(n)
        div[n - 1] = 1
        var root = 1
        for (i in 0 until n) {
            for (j in 0 until n) {
                div[j] = mul(div[j], root)
                if (j + 1 < n) div[j] = div[j] xor div[j + 1]
            }
            root = mul(root, 2)
        }
        val r = IntArray(n)
        for (b in data) {
            val f = b xor r[0]
            System.arraycopy(r, 1, r, 0, n - 1)
            r[n - 1] = 0
            for (i in 0 until n) r[i] = r[i] xor mul(div[i], f)
        }
        return r
    }
}
