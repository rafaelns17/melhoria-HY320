package br.hy320.launcher

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Serviço de acessibilidade OPCIONAL (ligado pelo usuário em Configurações > Acessibilidade).
 * Faz o que o Android só permite assim, sem root: cursor/toque/rolagem, Voltar/Início globais,
 * digitar texto em outros apps e tela preta por cima de qualquer app.
 */
class Access : AccessibilityService() {
    companion object { var inst: Access? = null }

    private val h = Handler(Looper.getMainLooper())
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private var cx = 0f
    private var cy = 0f
    private var cursor: View? = null
    private var black: View? = null
    private var kbKey = ""
    private val hideCursor = Runnable { cursor?.let { runCatching { wm.removeView(it) } }; cursor = null }

    override fun onServiceConnected() {
        inst = this
        val d = resources.displayMetrics
        cx = d.widthPixels / 2f; cy = d.heightPixels / 2f
    }

    override fun onUnbind(intent: Intent?): Boolean {
        release(); unblack(); inst = null
        return false
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (Remote.clients > 0) check(false)
    }

    // ---------- teclado: o celular só mostra o campo de texto quando há um campo editável em foco ----------

    /** Avisa o celular se há (ou deixou de haver) um campo de texto em foco. force = reenviar mesmo sem mudança. */
    fun check(force: Boolean) {
        val n = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val editable = n != null && n.isEditable
        val key = if (editable) "1${n.hashCode()}" else "0"   // muda ao trocar de campo, não a cada letra digitada
        if (!force && key == kbKey) return
        kbKey = key
        Remote.send(if (editable) "kb1:" + (n?.text ?: "") else "kb0:")
    }

    /** Com o celular conectado esconde o teclado da tela do projetor; desconectado, volta ao normal. */
    fun hideKb(hide: Boolean) {
        runCatching {
            softKeyboardController.setShowMode(if (hide) SHOW_MODE_HIDDEN else SHOW_MODE_AUTO)
        }
    }

    fun setText(t: String) {
        val n = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return
        n.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t) },
        )
    }

    fun enter() {
        rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
    }

    // ---------- cursor / toque / rolagem ----------

    fun move(dx: Float, dy: Float) {
        val d = resources.displayMetrics
        cx = (cx + dx).coerceIn(0f, d.widthPixels - 1f)
        cy = (cy + dy).coerceIn(0f, d.heightPixels - 1f)
        val lp = cursor?.layoutParams as? WindowManager.LayoutParams ?: addCursor()
        lp.x = (cx - 18).toInt(); lp.y = (cy - 18).toInt()
        cursor?.let { wm.updateViewLayout(it, lp) }
        h.removeCallbacks(hideCursor)
        h.postDelayed(hideCursor, 4000)   // o cursor some sozinho para não ficar na imagem
    }

    private fun addCursor(): WindowManager.LayoutParams {
        val v = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF4DA3FF.toInt())
                setStroke(4, Color.WHITE)
            }
        }
        val lp = WindowManager.LayoutParams(
            36, 36, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.START
        wm.addView(v, lp)
        cursor = v
        return lp
    }

    fun tap() = gesture(cx, cy, cx, cy, 60)

    /** dy > 0 = dedo desceu no celular = conteúdo sobe, como no toque normal. */
    fun scroll(dy: Float) {
        val maxY = resources.displayMetrics.heightPixels - 1f
        gesture(cx, cy, cx, (cy - dy * 3).coerceIn(0f, maxY), 250)
    }

    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val p = Path().apply { moveTo(x1, y1); if (x1 != x2 || y1 != y2) lineTo(x2, y2) }
        dispatchGesture(
            GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build(),
            null, null,
        )
    }

    fun release() {
        hideCursor.run()
        hideKb(false)
    }

    // ---------- tela preta (Sleep Timer) ----------

    fun blackout() {
        if (black != null) return
        val v = View(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, _, e -> if (e.action == KeyEvent.ACTION_UP) unblack(); true }
            setOnClickListener { unblack() }
        }
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        wm.addView(
            v,
            WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.OPAQUE,
            ),
        )
        black = v
        v.post { v.requestFocus() }   // para qualquer tecla do controle IR acordar a tela
    }

    fun unblack() {
        black?.let { runCatching { wm.removeView(it) } }
        black = null
    }
}
