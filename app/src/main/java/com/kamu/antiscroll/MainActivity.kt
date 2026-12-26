package com.kamu.antiscroll

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val btnAccessibility = findViewById<Button>(R.id.btnAccessibility)

        val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val savedDate = prefs.getString("date", today)
        val usedMs = if (savedDate == today) prefs.getLong("used_ms", 0L) else 0L
        val usedMin = usedMs / 60_000L

        tvStatus.text = "Kuota hari ini: $usedMin / 30 menit"

        btnAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }
}
