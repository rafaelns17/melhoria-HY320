package br.hy320.launcher

import android.content.Context

/** Favoritos, ocultos, apps vinculados (HDMI/espelhar) e hora do timer de sono. */
class Prefs(c: Context) {
    private val sp = c.getSharedPreferences("p", Context.MODE_PRIVATE)

    fun set(k: String): Set<String> = sp.getStringSet(k, emptySet())!!.toSet()

    fun toggle(k: String, v: String) {
        val s = set(k).toMutableSet()
        if (!s.add(v)) s.remove(v)
        sp.edit().putStringSet(k, s).apply()
    }

    fun str(k: String): String? = sp.getString(k, null)
    fun put(k: String, v: String) = sp.edit().putString(k, v).apply()
    fun long(k: String): Long = sp.getLong(k, 0L)
    fun putLong(k: String, v: Long) = sp.edit().putLong(k, v).apply()
}
