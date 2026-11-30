package br.hy320.launcher

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import android.view.KeyEvent
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/** Liga/desliga o controle pelo celular. Desligado: nenhum socket, nenhuma thread, nenhum serviço. */
object Remote {
    /** Endereço com token, ou null quando desligado. */
    var url: String? = null
        private set
    @Volatile var clients = 0
        private set

    private var server: RemoteServer? = null
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var ctx: Context

    private val keys = mapOf(
        "UP" to KeyEvent.KEYCODE_DPAD_UP, "DOWN" to KeyEvent.KEYCODE_DPAD_DOWN,
        "LEFT" to KeyEvent.KEYCODE_DPAD_LEFT, "RIGHT" to KeyEvent.KEYCODE_DPAD_RIGHT,
        "OK" to KeyEvent.KEYCODE_DPAD_CENTER,
    )

    /** false = sem rede ou porta indisponível. */
    fun start(c: Context): Boolean {
        ctx = c.applicationContext
        val ip = ip() ?: return false
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        val token = (1..8).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
        val html = ctx.assets.open("remote.html").readBytes()
        val s = try { RemoteServer(html, token, { m -> onMessage(m) }, { n -> onCount(n) }) } catch (e: IOException) { return false }
        s.start()
        server = s
        url = "http://$ip:${s.port}/?k=$token"
        ctx.startForegroundService(Intent(ctx, KeepAlive::class.java))
        return true
    }

    fun stop() {
        server?.close()
        server = null; url = null; clients = 0
        ctx.stopService(Intent(ctx, KeepAlive::class.java))
        Access.inst?.release()
    }

    /** Envia texto ao celular (de qualquer thread). */
    fun send(text: String) { server?.send(text) }

    private fun ip(): String? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        return cm.getLinkProperties(cm.activeNetwork)?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
    }

    private fun onCount(n: Int) {
        ui.post {
            clients = n
            val a = Access.inst
            a?.hideKb(n > 0)                   // com o celular conectado, o teclado do projetor fica escondido
            if (n > 0) {
                send(if (a != null) "ax:1" else "ax:0")
                a?.check(true)
            }
        }
    }

    private fun onMessage(m: String) { ui.post { handle(m) } }

    private fun handle(m: String) {
        if (m.length < 2) return
        val a = Access.inst
        a?.unblack()
        val v = m.substring(2)
        runCatching {
            when (m[0]) {
                'k' -> key(v)
                'm' -> v.split(",").let { a?.move(it[0].toFloat(), it[1].toFloat()) }
                't' -> a?.tap()
                's' -> a?.scroll(v.toFloat())
                'x' -> a?.setText(v)
                'e' -> a?.enter()
                else -> {}
            }
        }
    }

    private fun key(v: String) {
        val a = Access.inst
        when (v) {
            "HOME" -> if (a != null) a.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            else ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "BACK" -> if (a != null) a.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) else MainActivity.front?.back()
            "VOLUP", "VOLDN" -> ctx.getSystemService(AudioManager::class.java).adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (v == "VOLUP") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI,
            )
            // shortcut: setas/OK só movem o foco dentro do launcher; nos outros apps use o Touchpad.
            else -> keys[v]?.let { MainActivity.front?.press(it) }
        }
    }
}

/** Servidor HTTP + WebSocket em ServerSocket puro: entrega a página e recebe os comandos. */
class RemoteServer(
    private val html: ByteArray,
    private val token: String,
    private val onMsg: (String) -> Unit,
    private val onCount: (Int) -> Unit,
) {
    private val ss: ServerSocket = try { ServerSocket(8080) } catch (e: IOException) { ServerSocket(0) }
    val port: Int get() = ss.localPort
    private val clients = CopyOnWriteArrayList<Socket>()
    private val out = Executors.newSingleThreadExecutor()   // escrita em rede nunca na thread principal

    fun start() {
        thread(isDaemon = true) {
            try {
                while (true) {
                    val s = ss.accept()
                    thread(isDaemon = true) { try { serve(s) } catch (_: Exception) {} }
                }
            } catch (_: IOException) {}
        }
    }

    fun close() {
        runCatching { ss.close() }
        clients.forEach { runCatching { it.close() } }
        out.shutdown()
    }

    fun send(text: String) {
        val f = frame(0x81, text.toByteArray())
        runCatching { out.execute { clients.forEach { c -> runCatching { synchronized(c) { c.getOutputStream().write(f) } } } } }
    }

    private fun serve(s: Socket) {
        s.use {
            s.keepAlive = true
            val inp = DataInputStream(BufferedInputStream(s.getInputStream()))
            val os = s.getOutputStream()
            val lines = readHead(inp).split("\r\n")
            val path = lines[0].split(" ").getOrNull(1) ?: return
            // Sem o token do QR Code, ninguém na rede Wi-Fi controla o projetor.
            if (path.substringAfter("k=", "").substringBefore("&") != token) {
                os.write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                return
            }
            val key = lines.firstOrNull { it.startsWith("Sec-WebSocket-Key:", true) }?.substringAfter(':')?.trim()
            if (key == null) {
                os.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n".toByteArray())
                os.write(html)
                return
            }
            val acc = Base64.encodeToString(
                MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()),
                Base64.NO_WRAP,
            )
            os.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $acc\r\n\r\n".toByteArray())
            clients.add(s); onCount(clients.size)
            try { loop(inp, s) } finally { clients.remove(s); onCount(clients.size) }
        }
    }

    private fun readHead(i: DataInputStream): String {
        val sb = StringBuilder()
        while (!sb.endsWith("\r\n\r\n") && sb.length < 8192) {
            val b = i.read()
            if (b < 0) break
            sb.append(b.toChar())
        }
        return sb.toString()
    }

    private fun loop(i: DataInputStream, s: Socket) {
        while (true) {
            val b0 = i.read()
            val b1 = i.read()
            if (b0 < 0 || b1 < 0) return
            var len = b1 and 0x7F
            if (len == 126) len = (i.read() shl 8) or i.read() else if (len == 127) return
            val masked = (b1 and 0x80) != 0
            val mask = ByteArray(4)
            if (masked) i.readFully(mask)
            val p = ByteArray(len)
            i.readFully(p)
            if (masked) for (k in p.indices) p[k] = (p[k].toInt() xor mask[k % 4].toInt()).toByte()
            when (b0 and 0x0F) {
                8 -> return
                9 -> synchronized(s) { s.getOutputStream().write(frame(0x8A, p)) }   // ping -> pong
                1 -> onMsg(String(p))
            }
        }
    }

    private fun frame(op: Int, p: ByteArray): ByteArray {
        val h = if (p.size < 126) byteArrayOf(op.toByte(), p.size.toByte())
        else byteArrayOf(op.toByte(), 126, (p.size shr 8).toByte(), p.size.toByte())
        return h + p
    }
}

/** Só existe para o Android manter o processo vivo enquanto o servidor está ligado. */
class KeepAlive : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("remote", "Controle pelo celular", NotificationManager.IMPORTANCE_MIN))
        startForeground(
            1,
            Notification.Builder(this, "remote")
                .setSmallIcon(android.R.drawable.ic_menu_share)
                .setContentTitle("Controle pelo celular ligado")
                .build(),
        )
        return START_NOT_STICKY
    }
}