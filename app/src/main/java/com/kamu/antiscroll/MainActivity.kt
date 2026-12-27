package com.kamu.antiscroll

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class MainActivity : AppCompatActivity() {

    private lateinit var vvBannerLoop: VideoView
    private lateinit var ivPosterBanner: ImageView
    private lateinit var vFadeBottom: View
    private lateinit var btnPetOverlay: Button
    private lateinit var btnHistory: Button
    private lateinit var containerApps: LinearLayout
    private lateinit var panelAccessibilityPrompt: LinearLayout
    private lateinit var btnAccessibility: Button

    private var isBannerVideoReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupSocialLinks()
        setupActionButtons()
        setupBannerVideoOnly()
        renderAppCards()
        updateAccessibilityPanel()
    }

    private fun bindViews() {
        vvBannerLoop = findViewById(R.id.vvBannerLoop)
        ivPosterBanner = findViewById(R.id.ivPosterBanner)
        vFadeBottom = findViewById(R.id.vFadeBottom)
        btnPetOverlay = findViewById(R.id.btnPetOverlay)
        btnHistory = findViewById(R.id.btnHistory)
        containerApps = findViewById(R.id.containerApps)
        panelAccessibilityPrompt = findViewById(R.id.panelAccessibilityPrompt)
        btnAccessibility = findViewById(R.id.btnAccessibility)
    }

    private fun setupBannerVideoOnly() {
        ivPosterBanner.visibility = View.GONE

        val videoResId = resources.getIdentifier("banner_loop", "raw", packageName)
        if (videoResId == 0) {
            vvBannerLoop.visibility = View.GONE
            Toast.makeText(this, "banner_loop.mp4 tidak ditemukan di res/raw", Toast.LENGTH_SHORT).show()
            return
        }

        vvBannerLoop.setZOrderMediaOverlay(false)
        vvBannerLoop.visibility = View.VISIBLE
        vFadeBottom.bringToFront()
        vvBannerLoop.setVideoURI(Uri.parse("android.resource://$packageName/$videoResId"))

        vvBannerLoop.setOnPreparedListener { mediaPlayer: MediaPlayer ->
            mediaPlayer.isLooping = true
            mediaPlayer.setVolume(0f, 0f)
            isBannerVideoReady = true
            vFadeBottom.bringToFront()
            vvBannerLoop.start()
        }

        vvBannerLoop.setOnErrorListener { _, what, extra ->
            isBannerVideoReady = false
            Toast.makeText(this, "Gagal memutar banner_loop.mp4 ($what/$extra)", Toast.LENGTH_SHORT).show()
            true
        }
    }

    private fun setupActionButtons() {
        btnPetOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                return@setOnClickListener
            }

            val handled = invokeHelperMethod(
                className = "com.kamu.antiscroll.PetOverlayManager",
                methodNames = listOf("toggle", "toggleOverlay", "showOrHide", "show")
            )
            if (!handled) {
                Toast.makeText(this, "Pet overlay belum terhubung", Toast.LENGTH_SHORT).show()
            }
        }

        btnHistory.setOnClickListener {
            val summary: CharSequence = invokeHelperText(
                className = "com.kamu.antiscroll.UsageHistoryHelper",
                methodNames = listOf("buildSummaryText", "getSummaryText", "getSummary")
            ) ?: "Belum ada data riwayat penggunaan."

            AlertDialog.Builder(this)
                .setTitle("Riwayat penggunaan")
                .setMessage(summary)
                .setPositiveButton("Tutup", null)
                .show()
        }

        btnAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun renderAppCards() {
        containerApps.removeAllViews()

        val defaultTargets = listOf(
            "YouTube" to "com.google.android.youtube",
            "TikTok" to "com.zhiliaoapp.musically",
            "Instagram" to "com.instagram.android",
            "WhatsApp" to "com.whatsapp"
        )

        val inflater = LayoutInflater.from(this)
        val itemLayoutId = resources.getIdentifier("item_app_limit", "layout", packageName)
        if (itemLayoutId == 0) return

        for ((label, pkg) in defaultTargets) {
            val row = inflater.inflate(itemLayoutId, containerApps, false)

            val tvNameId = resources.getIdentifier("tvAppName", "id", packageName)
            val tvLimitId = resources.getIdentifier("tvLimitInfo", "id", packageName)
            val swId = resources.getIdentifier("switchLimit", "id", packageName)

            if (tvNameId != 0) row.findViewById<TextView>(tvNameId)?.text = label
            if (tvLimitId != 0) row.findViewById<TextView>(tvLimitId)?.text = "Batas belum diatur"

            val sw = if (swId != 0) row.findViewById<SwitchCompat>(swId) else null
            sw?.setOnCheckedChangeListener { _, isChecked ->
                Toast.makeText(
                    this,
                    if (isChecked) "$label aktif" else "$label nonaktif",
                    Toast.LENGTH_SHORT
                ).show()
            }

            row.setOnClickListener {
                val intent = packageManager.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    startActivity(intent)
                } else {
                    Toast.makeText(this, "$label tidak terpasang", Toast.LENGTH_SHORT).show()
                }
            }

            containerApps.addView(row)
        }
    }

    private fun updateAccessibilityPanel() {
        val enabled = isAccessibilityServiceEnabled()
        panelAccessibilityPrompt.visibility = if (enabled) View.GONE else View.VISIBLE
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any { service ->
            val info = service.resolveInfo?.serviceInfo ?: return@any false
            info.packageName == packageName ||
                ComponentName(info.packageName, info.name).packageName == packageName
        }
    }

    private fun invokeHelperMethod(className: String, methodNames: List<String>): Boolean {
        return try {
            val clazz = Class.forName(className)
            val instance = runCatching { clazz.getField("INSTANCE").get(null) }.getOrNull()
            for (name in methodNames) {
                val method = clazz.methods.firstOrNull {
                    it.name == name && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0].isAssignableFrom(this::class.java)
                }
                if (method != null) {
                    method.invoke(instance, this)
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun invokeHelperText(className: String, methodNames: List<String>): CharSequence? {
        return try {
            val clazz = Class.forName(className)
            val instance = runCatching { clazz.getField("INSTANCE").get(null) }.getOrNull()
            for (name in methodNames) {
                val method = clazz.methods.firstOrNull {
                    it.name == name && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0].isAssignableFrom(this::class.java)
                }
                if (method != null) {
                    return method.invoke(instance, this)?.toString()
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun setupSocialLinks() {
        findViewById<TextView>(R.id.btnSocialYt).setOnClickListener { openUrl("https://youtube.com") }
        findViewById<TextView>(R.id.btnSocialTt).setOnClickListener { openUrl("https://tiktok.com") }
        findViewById<TextView>(R.id.btnSocialIg).setOnClickListener { openUrl("https://instagram.com") }
        findViewById<TextView>(R.id.btnSocialWa).setOnClickListener { openUrl("https://whatsapp.com") }
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun onResume() {
        super.onResume()
        updateAccessibilityPanel()
        if (isBannerVideoReady && !vvBannerLoop.isPlaying) {
            vvBannerLoop.start()
        }
    }

    override fun onPause() {
        super.onPause()
        if (vvBannerLoop.isPlaying) {
            vvBannerLoop.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        vvBannerLoop.stopPlayback()
    }
}
