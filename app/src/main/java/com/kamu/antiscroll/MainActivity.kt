package com.kamu.antiscroll

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide

class MainActivity : AppCompatActivity() {

    private lateinit var vvBannerLoop: VideoView
    private lateinit var ivPosterBanner: ImageView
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
        setupBannerFallbackImage()
        setupBannerVideo()
        renderAppCards()
    }

    private fun bindViews() {
        vvBannerLoop = findViewById(R.id.vvBannerLoop)
        ivPosterBanner = findViewById(R.id.ivPosterBanner)
        btnPetOverlay = findViewById(R.id.btnPetOverlay)
        btnHistory = findViewById(R.id.btnHistory)
        containerApps = findViewById(R.id.containerApps)
        panelAccessibilityPrompt = findViewById(R.id.panelAccessibilityPrompt)
        btnAccessibility = findViewById(R.id.btnAccessibility)
    }

    private fun setupBannerFallbackImage() {
        ivPosterBanner.visibility = View.VISIBLE
        val posterResId = resources.getIdentifier("poster_banner", "drawable", packageName)
        val targetRes = if (posterResId != 0) posterResId else R.drawable.poster_banner
        Glide.with(this)
            .load(targetRes)
            .centerCrop()
            .into(ivPosterBanner)
    }

    private fun setupBannerVideo() {
        val videoResId = resources.getIdentifier("banner_loop", "raw", packageName)
        if (videoResId == 0) {
            showFallbackBanner()
            return
        }

        vvBannerLoop.setZOrderMediaOverlay(false)
        vvBannerLoop.alpha = 0f
        vvBannerLoop.visibility = View.VISIBLE

        val uri = Uri.parse("android.resource://$packageName/$videoResId")
        vvBannerLoop.setVideoURI(uri)

        vvBannerLoop.setOnPreparedListener { mediaPlayer ->
            mediaPlayer.isLooping = true
            mediaPlayer.setVolume(0f, 0f)
            mediaPlayer.setOnInfoListener { _, what, _ ->
                if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    isBannerVideoReady = true
                    vvBannerLoop.animate().alpha(1f).setDuration(220).start()
                    ivPosterBanner.animate().alpha(0f).setDuration(220).withEndAction {
                        ivPosterBanner.visibility = View.GONE
                    }.start()
                }
                true
            }
            vvBannerLoop.start()
            vvBannerLoop.postDelayed({
                if (vvBannerLoop.isPlaying && !isBannerVideoReady) {
                    isBannerVideoReady = true
                    vvBannerLoop.alpha = 1f
                    ivPosterBanner.alpha = 0f
                    ivPosterBanner.visibility = View.GONE
                }
            }, 400)
        }

        vvBannerLoop.setOnErrorListener { _, _, _ ->
            showFallbackBanner()
            true
        }
    }

    private fun showFallbackBanner() {
        isBannerVideoReady = false
        vvBannerLoop.stopPlayback()
        vvBannerLoop.alpha = 0f
        vvBannerLoop.visibility = View.GONE
        ivPosterBanner.alpha = 1f
        ivPosterBanner.visibility = View.VISIBLE
    }

    private fun setupActionButtons() {
        btnPetOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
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
        findViewById<TextView>(R.id.btnSocialYt).setOnClickListener {
            openUrl("https://youtube.com")
        }
        findViewById<TextView>(R.id.btnSocialTt).setOnClickListener {
            openUrl("https://tiktok.com")
        }
        findViewById<TextView>(R.id.btnSocialIg).setOnClickListener {
            openUrl("https://instagram.com")
        }
        findViewById<TextView>(R.id.btnSocialWa).setOnClickListener {
            openUrl("https://whatsapp.com")
        }
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun renderAppCards() {
        containerApps.removeAllViews()
    }

    override fun onResume() {
        super.onResume()
        if (isBannerVideoReady && !vvBannerLoop.isPlaying) {
            vvBannerLoop.alpha = 1f
            vvBannerLoop.visibility = View.VISIBLE
            ivPosterBanner.visibility = View.GONE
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
