package com.antiscroll.app // Sesuaikan bila package di repo kamu berbeda

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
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
        // Fallback jika file video belum ada atau gagal diputar
        val fallbackResId = resources.getIdentifier("banner_fallback", "drawable", packageName)
        if (fallbackResId != 0) {
            Glide.with(this)
                .load(fallbackResId)
                .centerCrop()
                .into(ivPosterBanner)
        }
    }

    private fun setupBannerVideo() {
        val videoResId = resources.getIdentifier("banner_loop", "raw", packageName)
        if (videoResId == 0) {
            showFallbackBanner()
            return
        }

        val uri = Uri.parse("android.resource://$packageName/$videoResId")
        vvBannerLoop.setVideoURI(uri)

        vvBannerLoop.setOnPreparedListener { mediaPlayer ->
            mediaPlayer.isLooping = true
            mediaPlayer.setVolume(0f, 0f)
            isBannerVideoReady = true
            ivPosterBanner.visibility = View.GONE
            vvBannerLoop.visibility = View.VISIBLE
            vvBannerLoop.start()
        }

        vvBannerLoop.setOnErrorListener { _, _, _ ->
            showFallbackBanner()
            true
        }
    }

    private fun showFallbackBanner() {
        isBannerVideoReady = false
        vvBannerLoop.visibility = View.GONE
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
            PetOverlayManager.toggle(this)
        }

        btnHistory.setOnClickListener {
            val summary = UsageHistoryHelper.buildSummaryText(this)
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Riwayat penggunaan")
                .setMessage(summary)
                .setPositiveButton("Tutup", null)
                .show()
        }

        btnAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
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
        // Pertahankan rendering kartu aplikasi (Instagram, TikTok, dll.) sesuai helper/adapter yang sudah ada
    }

    override fun onResume() {
        super.onResume()
        if (isBannerVideoReady && !vvBannerLoop.isPlaying) {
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
