package br.hy320.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets

/** Dispara no fim do Sleep Timer: pausa a mídia e apaga a imagem. */
class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val am = c.getSystemService(AudioManager::class.java)
        for (a in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            am.dispatchMediaKeyEvent(KeyEvent(a, KeyEvent.KEYCODE_MEDIA_PAUSE))
        }
        val acc = Access.inst
        // Com a acessibilidade ligada a tela preta cobre qualquer app. Sem ela, usa uma Activity preta.
        // shortcut: sem acessibilidade o Android 11 pode bloquear essa Activity se o launcher não estiver na frente.
        if (acc != null) acc.blackout()
        else c.startActivity(Intent(c, BlackActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Tela 100% preta; qualquer tecla ou toque fecha. */
class BlackActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(View(this).apply { setBackgroundColor(Color.BLACK) })
    }

    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (f) window.insetsController?.hide(WindowInsets.Type.systemBars())
    }

    override fun onKeyUp(k: Int, e: KeyEvent?): Boolean { finish(); return true }
    override fun onTouchEvent(e: android.view.MotionEvent?): Boolean { finish(); return true }
}

/** Calibração de foco e alinhamento. Voltar sai. */
class CalibActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(CalibView(this))
    }

    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (f) window.insetsController?.hide(WindowInsets.Type.systemBars())
    }
}

private class CalibView(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER }
    private var hint = true

    init { postDelayed({ hint = false; invalidate() }, 3000) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sp = resources.displayMetrics.scaledDensity
        c.drawColor(Color.BLACK)

        // grade 16x9 (quadrados em tela 16:9 = fácil ver trapézio/distorção)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        for (i in 0..16) c.drawLine(w * i / 16, 0f, w * i / 16, h, p)
        for (i in 0..9) c.drawLine(0f, h * i / 9, w, h * i / 9, p)
        c.drawLine(0f, 0f, w, h, p)
        c.drawLine(w, 0f, 0f, h, p)
        c.drawCircle(w / 2, h / 2, h / 2.2f, p)
        p.strokeWidth = 10f
        c.drawRect(5f, 5f, w - 5, h - 5, p)

        // textos em vários tamanhos, sobre fundo preto para dar para ler
        val sizes = listOf(12f, 16f, 24f, 32f, 48f)
        val total = sizes.sumOf { (it * sp * 1.35f).toDouble() }.toFloat()
        p.style = Paint.Style.FILL
        p.color = Color.BLACK
        c.drawRect(w * 0.22f, h / 2 - total / 2 - 16, w * 0.78f, h / 2 + total / 2 + 16, p)
        p.color = Color.WHITE
        var y = h / 2 - total / 2
        for (s in sizes) {
            p.textSize = s * sp
            y += s * sp * 1.1f
            c.drawText("Foco e alinhamento · ${s.toInt()}sp", w / 2, y, p)
            y += s * sp * 0.25f
        }
        if (hint) {
            p.textSize = 22 * sp
            val ty = h - 40 * sp
            p.color = Color.BLACK
            c.drawRect(w * 0.3f, ty - 30 * sp, w * 0.7f, ty + 12 * sp, p)
            p.color = Color.WHITE
            c.drawText("Voltar para sair", w / 2, ty, p)
        }
    }
}
