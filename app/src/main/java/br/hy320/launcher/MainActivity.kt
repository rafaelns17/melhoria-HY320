package br.hy320.launcher

import android.app.Activity
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Dialog
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
import android.provider.Settings
import android.util.LruCache
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class App(val pkg: String, val label: String)

/** Grade de apps. Só as views visíveis existem; os ícones ficam num cache pequeno. */
class AppAdapter(
    private val hidden: () -> Set<String>,
    private val onOpen: (App) -> Unit,
    private val onMenu: (App) -> Unit,
) : RecyclerView.Adapter<AppAdapter.VH>() {
    var items: List<App> = emptyList()
    private val icons = object : LruCache<String, Drawable>(30) {}

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
    }

    override fun onCreateViewHolder(p: ViewGroup, t: Int) =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_app, p, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, i: Int) {
        val a = items[i]
        h.label.text = a.label
        val ic = icons[a.pkg] ?: runCatching { h.itemView.context.packageManager.getApplicationIcon(a.pkg) }
            .getOrNull()?.also { icons.put(a.pkg, it) }
        h.icon.setImageDrawable(ic)
        h.itemView.alpha = if (a.pkg in hidden()) 0.4f else 1f
        h.itemView.setOnClickListener { onOpen(a) }
        h.itemView.setOnLongClickListener { onMenu(a); true }   // OK longo
        h.itemView.setOnKeyListener { _, k, e ->                // ou a tecla Menu do controle
            if (k == KeyEvent.KEYCODE_MENU && e.action == KeyEvent.ACTION_UP) { onMenu(a); true } else false
        }
    }
}

class MainActivity : Activity() {
    companion object { var front: MainActivity? = null }

    private val h = Handler(Looper.getMainLooper())
    private val prefs by lazy { Prefs(this) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val cm by lazy { getSystemService(ConnectivityManager::class.java) }
    private val loc: Locale = Locale.forLanguageTag("pt-BR")
    private var apps = listOf<App>()
    private var showHidden = false
    private var sig = ""
    private var dlg: Dialog? = null

    private fun <T : View> lz(i: Int): Lazy<T> = lazy { findViewById<T>(i) }
    private val clock by lz<TextView>(R.id.clock)
    private val date by lz<TextView>(R.id.date)
    private val vol by lz<TextView>(R.id.vol)
    private val wifi by lz<TextView>(R.id.wifi)
    private val bt by lz<TextView>(R.id.bt)
    private val ram by lz<TextView>(R.id.ram)
    private val hdmi by lz<TextView>(R.id.hdmi)
    private val mirror by lz<TextView>(R.id.mirror)
    private val sleep by lz<TextView>(R.id.sleep)
    private val remote by lz<TextView>(R.id.remote)
    private val usb by lz<TextView>(R.id.usb)
    private val favLabel by lz<TextView>(R.id.favLabel)
    private val favGrid by lz<RecyclerView>(R.id.favs)
    private val allGrid by lz<RecyclerView>(R.id.all)
    private val toggle by lz<TextView>(R.id.toggle)

    private val favAd by lazy { AppAdapter({ prefs.set("hidden") }, { launch(it) }, { appMenu(it) }) }
    private val allAd by lazy { AppAdapter({ prefs.set("hidden") }, { launch(it) }, { appMenu(it) }) }

    private val tick = object : Runnable {
        override fun run() { update(); h.postDelayed(this, 5000) }
    }

    private val usbRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            h.postDelayed({ refreshUsb() }, 800)   // o estado do volume demora um instante
            if (i.action == Intent.ACTION_MEDIA_MOUNTED) toast("Pendrive conectado")
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_main)

        for (g in listOf(favGrid, allGrid)) {
            g.layoutManager = GridLayoutManager(this, 4)
            g.itemAnimator = null
            g.setHasFixedSize(true)
        }
        favGrid.adapter = favAd
        allGrid.adapter = allAd

        hdmi.setOnClickListener { bound("hdmi", "Entrada HDMI") }
        hdmi.setOnLongClickListener { choose("hdmi", "Entrada HDMI"); true }
        mirror.setOnClickListener { bound("mirror", "Espelhar tela") }
        mirror.setOnLongClickListener { choose("mirror", "Espelhar tela"); true }
        sleep.setOnClickListener { sleepMenu() }
        remote.setOnClickListener { remoteDialog() }
        usb.setOnClickListener { files() }
        click(R.id.dev) { devOptions() }
        click(R.id.calib) { startActivity(Intent(this, CalibActivity::class.java)) }
        click(R.id.settings) { go(Settings.ACTION_SETTINGS) }
        click(R.id.apps) { go(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, Settings.ACTION_APPLICATION_SETTINGS) }
        click(R.id.wifiset) { go(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS) }
        click(R.id.btset) { go(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS) }
        bt.setOnClickListener { go(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS) }
        ram.setOnClickListener { clean() }
        toggle.setOnClickListener { showHidden = !showHidden; refresh() }
        vol.setOnKeyListener { _, k, e ->   // ← → no volume = ajuste rápido
            if (e.action == KeyEvent.ACTION_DOWN && (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                audio.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    if (k == KeyEvent.KEYCODE_DPAD_RIGHT) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    0,
                )
                update()
                true
            } else false
        }

        val f = IntentFilter()
        listOf(
            Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED, Intent.ACTION_MEDIA_REMOVED,
            Intent.ACTION_MEDIA_EJECT, Intent.ACTION_MEDIA_BAD_REMOVAL,
        ).forEach { f.addAction(it) }
        f.addDataScheme("file")
        registerReceiver(usbRx, f)

        updateBound()
        hdmi.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        front = this
        loadApps()
        refresh()
        refreshUsb()
        tick.run()          // atualiza agora e a cada 5 s, só com a tela do launcher visível
    }

    override fun onPause() {
        super.onPause()
        if (front === this) front = null
        h.removeCallbacks(tick)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(usbRx)
    }

    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (f) window.insetsController?.hide(WindowInsets.Type.systemBars())
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* o launcher não sai do launcher */ }

    // ---------- chamadas pelo controle do celular ----------

    /** Setas e OK vindos do celular: move o foco como o controle IR faria. */
    fun press(code: Int) {
        val win = dlg?.takeIf { it.isShowing }?.window ?: window
        val cur = win.currentFocus
        if (cur == null) { hdmi.requestFocus(); return }
        if (code == KeyEvent.KEYCODE_DPAD_CENTER) { cur.performClick(); return }
        if (cur.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))) return   // ex.: ← → no volume
        val dir = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
            else -> View.FOCUS_RIGHT
        }
        cur.focusSearch(dir)?.requestFocus(dir)
    }

    fun back() { dlg?.takeIf { it.isShowing }?.dismiss() }

    // ---------- barra superior ----------

    private fun update() {
        val now = Date()
        clock.text = SimpleDateFormat("HH:mm", loc).format(now)
        date.text = SimpleDateFormat("EEE, d 'de' MMM", loc).format(now)

        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        vol.text = "‹  Volume ${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}/$max  ›"

        val onWifi = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        wifi.text = if (onWifi) "Wi-Fi conectado" else "Sem Wi-Fi"

        @Suppress("DEPRECATION")
        val ad = BluetoothAdapter.getDefaultAdapter()
        bt.text = when {
            ad == null || !ad.isEnabled -> "Bluetooth desligado"
            ad.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED -> "Bluetooth conectado"
            else -> "Conectar Bluetooth"
        }

        val mi = ActivityManager.MemoryInfo()
        getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        val mb = mi.availMem shr 20
        ram.text = "RAM livre: $mb MB"
        // shortcut: limites de cor (250/120 MB) são chute para 1 GB; ajuste depois de ver os números reais do aparelho.
        ram.setTextColor(
            when {
                mb >= 250 -> 0xFF3DDC84.toInt()
                mb >= 120 -> 0xFFFFC400.toInt()
                else -> 0xFFFF5252.toInt()
            },
        )

        remote.setTextColor(if (Remote.url != null) 0xFF4DA3FF.toInt() else 0xFFE6E6E6.toInt())
        showSleep()
    }

    private fun showSleep() {
        val at = prefs.long("sleepAt")
        sleep.text = if (at > System.currentTimeMillis()) "Dormir às " + SimpleDateFormat("HH:mm", loc).format(Date(at)) else "Dormir"
    }

    // ---------- apps ----------

    private fun loadApps() {
        val seen = HashSet<String>()
        apps = listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER)
            .flatMap { packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
            .filter { it.activityInfo.packageName != packageName && seen.add(it.activityInfo.packageName) }
            .map { App(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    private fun refresh() {
        val hidden = prefs.set("hidden")
        val favs = prefs.set("favs")
        val s = "${apps.map { it.pkg }}$hidden$favs$showHidden"
        if (s == sig) return   // nada mudou: não mexe na lista (preserva o foco)
        sig = s
        favAd.items = apps.filter { it.pkg in favs && it.pkg !in hidden }
        allAd.items = apps.filter { showHidden || it.pkg !in hidden }
        favAd.notifyDataSetChanged()
        allAd.notifyDataSetChanged()
        val none = favAd.items.isEmpty()
        favLabel.visibility = if (none) View.GONE else View.VISIBLE
        favGrid.visibility = if (none) View.GONE else View.VISIBLE
        toggle.text = if (showHidden) "Esconder ocultos" else "Mostrar ocultos"
    }

    private fun launch(a: App) {
        val i = packageManager.getLaunchIntentForPackage(a.pkg)
        if (i != null) startActivity(i) else toast("Não foi possível abrir ${a.label}")
    }

    private fun appMenu(a: App) {
        val fav = a.pkg in prefs.set("favs")
        val hid = a.pkg in prefs.set("hidden")
        pick(
            a.label,
            listOf(
                "Abrir" to { launch(a) },
                (if (fav) "Tirar dos favoritos" else "Favoritar") to { prefs.toggle("favs", a.pkg); refresh() },
                (if (hid) "Mostrar" else "Ocultar") to { prefs.toggle("hidden", a.pkg); refresh() },
            ),
        )
    }

    // ---------- cartões do painel rápido ----------

    private fun updateBound() {
        hdmi.text = "Entrada HDMI" + if (prefs.str("hdmi") == null) "\nEscolher app" else ""
        mirror.text = "Espelhar tela" + if (prefs.str("mirror") == null) "\nEscolher app" else ""
    }

    /** Abre o app vinculado; na primeira vez (ou se foi desinstalado) pede para escolher. */
    private fun bound(key: String, name: String) {
        val p = prefs.str(key)
        val a = apps.firstOrNull { it.pkg == p }
        if (a != null) launch(a) else choose(key, name)
    }

    private fun choose(key: String, name: String) {
        pick(
            "Escolher app: $name",
            apps.map { a -> a.label to { prefs.put(key, a.pkg); updateBound(); launch(a) } },
        )
    }

    private fun devOptions() {
        val on = Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        if (on) {
            go(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_SETTINGS)
        } else {
            toast("Menu bloqueado. Abrindo Informações do aparelho…")
            go(Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_SETTINGS)
        }
    }

    private fun clean() {
        val am = getSystemService(ActivityManager::class.java)
        apps.forEach { am.killBackgroundProcesses(it.pkg) }   // só encerra o que o Android permite
        toast("Processos secundários encerrados")
        h.postDelayed({ update() }, 800)
        go(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, Settings.ACTION_APPLICATION_SETTINGS)
    }

    private fun refreshUsb() {
        val has = getSystemService(StorageManager::class.java).storageVolumes
            .any { it.isRemovable && it.state == Environment.MEDIA_MOUNTED }
        usb.visibility = if (has) View.VISIBLE else View.GONE
    }

    private fun files() {
        try {
            startActivity(Intent().setClassName("com.android.documentsui", "com.android.documentsui.files.FilesActivity"))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"))
            } catch (e2: Exception) {
                toast("Nenhum gerenciador de arquivos encontrado")
            }
        }
    }

    // ---------- Sleep Timer ----------

    private fun sleepPi() = PendingIntent.getBroadcast(
        this, 0, Intent(this, SleepReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun sleepMenu() {
        val opts = listOf(15, 30, 60).map { m -> "$m min" to { setSleep(m) } } + ("Cancelar" to { cancelSleep() })
        pick("Dormir em…", opts)
    }

    private fun setSleep(min: Int) {
        val at = System.currentTimeMillis() + min * 60_000L
        getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, sleepPi())
        prefs.putLong("sleepAt", at)
        showSleep()
        toast("A tela apaga em $min min")
    }

    private fun cancelSleep() {
        getSystemService(AlarmManager::class.java).cancel(sleepPi())
        prefs.putLong("sleepAt", 0)
        showSleep()
    }

    // ---------- Controle pelo celular ----------

    private fun remoteDialog() {
        val v = layoutInflater.inflate(R.layout.dialog_remote, null)
        val sw = v.findViewById<TextView>(R.id.sw)
        val qr = v.findViewById<ImageView>(R.id.qr)
        val url = v.findViewById<TextView>(R.id.url)
        val hint = v.findViewById<TextView>(R.id.hint)
        fun draw() {
            val u = Remote.url
            sw.text = if (u != null) "Ligado · OK para desligar" else "Desligado · OK para ligar"
            qr.setImageBitmap(u?.let { Qr.bitmap(it) })
            url.text = u?.removePrefix("http://")?.substringBefore("/") ?: ""
            hint.text = if (u != null) "Aponte a câmera do celular para o QR Code\nVoltar para fechar" else "Voltar para fechar"
        }
        sw.setOnClickListener {
            if (Remote.url != null) Remote.stop() else if (!Remote.start(this)) toast("Conecte ao Wi-Fi primeiro")
            draw()
            update()
        }
        draw()
        show(Dialog(this, android.R.style.Theme_Material_Dialog_NoActionBar).apply { setContentView(v) })
        sw.requestFocus()
    }

    // ---------- utilidades ----------

    private fun click(id: Int, f: () -> Unit) = findViewById<View>(id).setOnClickListener { f() }

    private fun go(vararg actions: String) {
        for (a in actions) {
            try {
                startActivity(Intent(a))
                return
            } catch (_: Exception) {}
        }
        toast("Não foi possível abrir")
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun show(d: Dialog) {
        dlg = d
        d.setOnDismissListener { if (dlg === d) dlg = null }
        d.window?.setBackgroundDrawable(ColorDrawable(0xFF0E0E10.toInt()))
        d.show()
    }

    /** Lista de opções grandes, navegável por D-Pad. */
    private fun pick(title: String, opts: List<Pair<String, () -> Unit>>) {
        val d = Dialog(this, android.R.style.Theme_Material_Dialog_NoActionBar)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(16))
        }
        col.addView(TextView(this).apply {
            text = title
            textSize = 24f
            setTextColor(0xFF9A9AA2.toInt())
            setPadding(0, 0, 0, dp(8))
        })
        for ((t, f) in opts) {
            col.addView(TextView(this).apply {
                text = t
                textSize = 22f
                setTextColor(Color.parseColor("#E6E6E6"))
                gravity = android.view.Gravity.CENTER
                background = getDrawable(R.drawable.card)
                isFocusable = true
                isClickable = true
                layoutParams = LinearLayout.LayoutParams(dp(460), dp(60)).apply { setMargins(0, dp(5), 0, dp(5)) }
                setOnClickListener { d.dismiss(); f() }
            })
        }
        d.setContentView(ScrollView(this).apply { addView(col) })
        show(d)
        col.getChildAt(1)?.requestFocus()
    }
}
