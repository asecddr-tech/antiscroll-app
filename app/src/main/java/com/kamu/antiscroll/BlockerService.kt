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
    private var sessionStartMs: Long = 0L
    private var lastToastMs: Long = 0L
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            val currentFg = rootInActiveWindow?.packageName?.toString()
            if (currentFg == null || currentFg !in targetPackages) {
                activePkg = null
                return
            }

            val now = System.currentTimeMillis()
            val delta = (now - sessionStartMs).coerceAtLeast(0L)
            sessionStartMs = now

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
                kickToHome(currentFg)
                activePkg = null
                return
            }
            handler.postDelayed(this, 1_000L)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        if (pkg in targetPackages) {
            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val savedDate = prefs.getString("date", today)
            val usedMs = if (savedDate == today) prefs.getLong("used_ms", 0L) else 0L

            if (usedMs >= limitMs) {
                kickToHome(pkg)
                activePkg = null
                handler.removeCallbacks(ticker)
                return
            }

            if (activePkg != pkg) {
                activePkg = pkg
                sessionStartMs = System.currentTimeMillis()
                handler.removeCallbacks(ticker)
                handler.postDelayed(ticker, 1_000L)
            }
        } else if (pkg != packageName) {
            // Keluar dari sosmed (misal ke PUBG, Home, atau aplikasi lain) -> hentikan timer
            activePkg = null
            handler.removeCallbacks(ticker)
        }
    }

    private fun kickToHome(pkg: String) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val now = System.currentTimeMillis()
        if (now - lastToastMs > 3_000L) {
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
    }
}
