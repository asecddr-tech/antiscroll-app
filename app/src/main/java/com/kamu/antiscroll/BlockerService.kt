package com.kamu.antiscroll

import android.accessibilityservice.AccessibilityService
import android.os.Handl vser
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
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            val pkg = activePkg ?: return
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

            if (newUsed >= limitMs && pkg in targetPackages) {
              performGlobalAction(GLOBAL_ACTION_HOME)
                Toast.makeText(this@BlockerService, "Kuota sosmed 30 menit habis.", Toast.LENGTH_SHORT).show()
                activePkg = null
                return
            }
            handler.postDelayed(this, 5_000L)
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
                performGlobalAction(GLOBAL_ACTION_HOME)
                Toast.makeText(this, "Kuota sosmed 30 menit sudah habis hari ini.", Toast.LENGTH_SHORT).show()
                activePkg = null
                handler.removeCallbacks(ticker)
                return
            }

            if (activePkg != pkg) {
                activePkg = pkg
                sessionStartMs = System.currentTimeMillis()
                handler.removeCallbacks(ticker)
                handler.postDelayed(ticker, 5_000L)
            }
        } else if (pkg != packageName) {
            activePkg = null
            handler.removeCallbacks(ticker)
        }
    }

    override fun onInterrupt() {
        handler.removeCallbacks(ticker)
    }
}
