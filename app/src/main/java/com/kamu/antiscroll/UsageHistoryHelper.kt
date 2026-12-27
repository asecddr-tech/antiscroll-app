package com.kamu.antiscroll

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object UsageHistoryHelper {

    private val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun addUsageMs(context: Context, prefsKey: String, deltaMs: Long) {
        if (deltaMs <= 0L) return
        val prefs = context.getSharedPreferences("antiscroll_history", Context.MODE_PRIVATE)
        val today = formatter.format(Calendar.getInstance().time)
        val key = "hist_${today}_$prefsKey"
        val current = prefs.getLong(key, 0L)
        prefs.edit().putLong(key, current + deltaMs).apply()
    }

    fun getTotalMs(context: Context, days: Int, appKeys: List<String>): Long {
        val prefs = context.getSharedPreferences("antiscroll_history", Context.MODE_PRIVATE)
        val cal = Calendar.getInstance()
        var total = 0L

        for (i in 0 until days) {
            val dayStr = formatter.format(cal.time)
            for (key in appKeys) {
                total += prefs.getLong("hist_${dayStr}_$key", 0L)
            }
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return total
    }

    fun formatDuration(ms: Long): String {
        val totalMin = ms / 60_000L
        val hours = totalMin / 60L
        val mins = totalMin % 60L
        return if (hours > 0L) "${hours}j ${mins}m" else "${mins}m"
    }
}
