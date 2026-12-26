package com.kamu.antiscroll

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BlockerService : AccessibilityService() {

    private val packageToKey = mapOf(
        "com.instagram.android" to "instagram",
        "com.zhiliaoapp.musically" to "tiktok",
        "com.ss.android.ugc.trill" to "tiktok",
        "com.zhiliaoapp.musically.go" to "tiktok_lite",
        "com.google.android.youtube" to "youtube"
    )

    private var activeKey: String? = null
    private var lastTickMs: Long = 0L
    private var lastToastMs: Long = 0L
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            val key = activeKey ?: return
            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            val isEnabled = prefs.getBoolean("enabled_$key", true)
            if (!isEnabled) {
                activeKey = null
                lastTickMs = 0L
                return
            }

            val now = System.currentTimeMillis()
            val delta = if (lastTickMs > 0L) (now - lastTickMs).coerceIn(0L, 10_000L) else 0L
            lastTickMs = now

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val savedDate = prefs.getString("date", today)
            val prevUsed = if (savedDate == today) prefs.getLong("used_$key", 0L) else 0L
            val newUsed = if (savedDate == today) prevUsed + delta else delta

            val editor = prefs.edit()
            if (savedDate != today) {
                editor.clear()
                // Pertahankan setting enabled & limit saat ganti hari
                for (k in setOf("instagram", "tiktok", "tiktok_lite", "youtube")) {
                    editor.putBoolean("enabled_$k", prefs.getBoolean("enabled_$k", true))
                    editor.putInt("limit_$k", prefs.getInt("limit_$k", 30))
                }
            }
            editor.putString("date", today)
                .putLong("used_$key", newUsed)
                .apply()

            val limitMin = prefs.getInt("limit_$key", 30).coerceAtLeast(1)
            val limitMs = limitMin * 60_000L

            if (newUsed >= limitMs) {
                kickToHome(key, limitMin)
                activeKey = null
                lastTickMs = 0L
                return
            }
            handler.postDelayed(this, 2_000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeKey = null
        lastTickMs = 0L
        handler.removeCallbacks(ticker)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val key = packageToKey[pkg]

        if (key != null) {
            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            if (!prefs.getBoolean("enabled_$key", true)) {
                activeKey = null
                lastTickMs = 0L
                handler.removeCallbacks(ticker)
                return
            }

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val savedDate = prefs.getString("date", today)
            val usedMs = if (savedDate == today) prefs.getLong("used_$key", 0L) else 0L
            val limitMin = prefs.getInt("limit_$key", 30).coerceAtLeast(1)
            val limitMs = limitMin * 60_000L

            if (usedMs >= limitMs) {
                kickToHome(key, limitMin)
                activeKey = null
                lastTickMs = 0L
                handler.removeCallbacks(ticker)
                return
            }

            if (activeKey != key || lastTickMs == 0L) {
                activeKey = key
                lastTickMs = System.currentTimeMillis()
                handler.removeCallbacks(ticker)
                handler.postDelayed(ticker, 2_000L)
            }
        } else if (pkg != packageName && !isSystemOverlay(pkg)) {
            activeKey = null
            lastTickMs = 0L
            handler.removeCallbacks(ticker)
        }
    }

    private fun isSystemOverlay(pkg: String): Boolean {
        return pkg == "com.android.systemui" || pkg.startsWith("com.coloros.") || pkg.startsWith("com.oppo.")
    }

    private fun kickToHome(key: String, limitMin: Int) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val now = System.currentTimeMillis()
        if (now - lastToastMs > 2_000L) {
            lastToastMs = now
            Toast.makeText(
                this@BlockerService,
                "Kuota $key ($limitMin menit) habis hari ini.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onInterrupt() {
        handler.removeCallbacks(ticker)
        activeKey = null
        lastTickMs = 0L
    }
}
