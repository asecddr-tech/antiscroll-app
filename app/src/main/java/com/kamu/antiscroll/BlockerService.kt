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

    private val limitMs = 30L * 60L * 1000L
    private val targetPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.twitter.android"
    )

    private var activePkg: String? = null
    private var lastTickMs: Long = 0L
    private var lastToastMs: Long = 0L
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            val pkg = activePkg
            if (pkg == null || pkg !in targetPackages) return

            val now = System.currentTimeMillis()
            val delta = if (lastTickMs > 0L) (now - lastTickMs).coerceIn(0L, 10_000L) else 0L
            lastTickMs = now

            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val savedDate = prefs.getString("date", today)
            val prevUsed = if (savedDate == today) prefs.getLong("used_ms", 0L) else 0L
            val newUsed = prevUsed + delta

            prefs.edit()
                .putString("date", today)
                .putLong("used_ms", newUsed)
                .apply()

            if (newUsed >= limitMs) {
                kickToHome()
                activePkg = null
                lastTickMs = 0L
                return
            }
            handler.postDelayed(this, 2_000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activePkg = null
        lastTickMs = 0L
        handler.removeCallbacks(ticker)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return

        if (pkg in targetPackages) {
            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val savedDate = prefs.getString("date", today)
            val usedMs = if (savedDate == today) prefs.getLong("used_ms", 0L) else 0L

            if (usedMs >= limitMs) {
                kickToHome()
                activePkg = null
                lastTickMs = 0L
                handler.removeCallbacks(ticker)
                return
            }

            if (activePkg != pkg || lastTickMs == 0L) {
                activePkg = pkg
                lastTickMs = System.currentTimeMillis()
                handler.removeCallbacks(ticker)
                handler.postDelayed(ticker, 2_000L)
            }
        } else if (pkg != packageName && !isSystemOverlay(pkg)) {
            activePkg = null
            lastTickMs = 0L
            handler.removeCallbacks(ticker)
        }
    }

    private fun isSystemOverlay(pkg: String): Boolean {
        return pkg == "com.android.systemui" || pkg.startsWith("com.coloros.") || pkg.startsWith("com.oppo.")
    }

    private fun kickToHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val now = System.currentTimeMillis()
        if (now - lastToastMs > 2_000L) {
            lastToastMs = now
            Toast.makeText(
                this@BlockerService,
                "Kuota sosmed 30 menit sudah habis hari ini.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onInterrupt() {
        handler.removeCallbacks(ticker)
        activePkg = null
        lastTickMs = 0L
    }
}
