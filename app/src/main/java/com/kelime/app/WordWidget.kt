package com.kelime.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject

object Store {
    fun p(c: Context) = c.getSharedPreferences("w", Context.MODE_PRIVATE)

    fun save(c: Context, j: String) {
        val o = JSONObject(j)
        p(c).edit().putString("j", j).putLong("t", o.optLong("t")).putLong("i", o.optLong("i")).putInt("fl", -1).apply()
    }

    fun pos(c: Context): String = "{\"t\":${p(c).getLong("t", 0)},\"i\":${p(c).getLong("i", 0)}}"

    class Cur(val idx: Int, val n: Int, val en: String, val tr: String, val cat: String, val rev: Boolean, val iv: Long)

    fun cur(c: Context): Cur? {
        val s = p(c)
        val j = s.getString("j", null) ?: return null
        return try {
            val o = JSONObject(j)
            val l = o.getJSONArray("L")
            val n = l.length()
            if (!o.optBoolean("on") || n == 0) return null
            val iv = maxOf(60000L, o.optLong("iv", 1800000L))
            val steps = Math.floorDiv(System.currentTimeMillis() - s.getLong("t", 0), iv)
            val idx = Math.floorMod(s.getLong("i", 0) + steps, n.toLong()).toInt()
            val w = l.getJSONObject(idx)
            Cur(idx, n, w.optString("en"), w.optString("tr"), w.optString("cat"), o.optInt("rev") == 1, iv)
        } catch (e: Exception) {
            null
        }
    }
}

class WordWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        refresh(c)
    }

    override fun onReceive(c: Context, i: Intent) {
        val s = Store.p(c)
        when (i.action) {
            "kw.NEXT" -> Store.cur(c)?.let {
                s.edit().putLong("t", System.currentTimeMillis()).putLong("i", (it.idx + 1).toLong()).putInt("fl", -1).apply()
            }
            "kw.FLIP" -> Store.cur(c)?.let {
                s.edit().putInt("fl", if (s.getInt("fl", -1) == it.idx) -1 else it.idx).apply()
            }
        }
        super.onReceive(c, i)
        if (i.action != AppWidgetManager.ACTION_APPWIDGET_UPDATE) refresh(c)
    }

    companion object {
        private const val F = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        private fun act(c: Context, a: String, code: Int) =
            PendingIntent.getBroadcast(c, code, Intent(c, WordWidget::class.java).setAction(a), F)

        private fun schedule(c: Context, cu: Store.Cur?, has: Boolean) {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = act(c, "kw.TICK", 9)
            am.cancel(pi)
            if (cu == null || !has) return
            val el = System.currentTimeMillis() - Store.p(c).getLong("t", 0)
            val rem = cu.iv - Math.floorMod(el, cu.iv)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + rem + 500, pi)
        }

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, WordWidget::class.java))
            val cu = Store.cur(c)
            schedule(c, cu, ids.isNotEmpty())
            if (ids.isEmpty()) return
            val v = RemoteViews(c.packageName, R.layout.widget)
            if (cu == null) {
                v.setTextViewText(R.id.cat, "")
                v.setTextViewText(R.id.word, "Widget kapalı")
                v.setTextViewText(R.id.hint, "Uygulama → Ayarlar → Widget açık")
            } else {
                val flipped = Store.p(c).getInt("fl", -1) == cu.idx
                val front = if (cu.rev) cu.tr else cu.en
                val back = if (cu.rev) cu.en else cu.tr
                v.setTextViewText(R.id.cat, "${cu.cat} · ${cu.idx + 1}/${cu.n}")
                v.setTextViewText(R.id.word, if (flipped) back else front)
                v.setTextViewText(R.id.hint, if (flipped) "" else "Anlam için dokun")
            }
            v.setOnClickPendingIntent(R.id.root, act(c, "kw.FLIP", 1))
            v.setOnClickPendingIntent(R.id.next, act(c, "kw.NEXT", 2))
            v.setOnClickPendingIntent(R.id.cat, PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), F))
            m.updateAppWidget(ids, v)
        }
    }
}
