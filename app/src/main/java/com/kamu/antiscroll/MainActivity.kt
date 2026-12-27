package com.kamu.antiscroll

import android.app.AlertDialog
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.ColorDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.bumptech.glide.Glide
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class AppLimitConfig(
    val label: String,
    val prefsKey: String,
    val packages: List<String>
)

class MainActivity : AppCompatActivity() {

    private lateinit var containerApps: LinearLayout
    private lateinit var ivPosterBanner: ImageView
    private lateinit var tvBannerLoop: TextureView
    private lateinit var vFadeBottom: View
    private lateinit var panelAccessibilityPrompt: View
    private lateinit var btnPetOverlay: Button

    private var mediaPlayer: MediaPlayer? = null
    private var videoSurface: Surface? = null
    private var pendingVideoUri: Uri? = null
    private var isBannerVideoPrepared = false

    private val trackedApps = listOf(
        AppLimitConfig("Instagram", "instagram", listOf("com.instagram.android")),
        AppLimitConfig("TikTok", "tiktok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")),
        AppLimitConfig("TikTok Lite", "tiktok_lite", listOf("com.zhiliaoapp.musically.go")),
        AppLimitConfig("YouTube", "youtube", listOf("com.google.android.youtube"))
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        containerApps = findViewById(R.id.containerApps)
        ivPosterBanner = findViewById(R.id.ivPosterBanner)
        tvBannerLoop = findViewById(R.id.tvBannerLoop)
        vFadeBottom = findViewById(R.id.vFadeBottom)
        panelAccessibilityPrompt = findViewById(R.id.panelAccessibilityPrompt)
        btnPetOverlay = findViewById(R.id.btnPetOverlay)

        val btnAccessibility = findViewById<Button>(R.id.btnAccessibility)
        val btnHistory = findViewById<Button>(R.id.btnHistory)
        val btnSocialYt = findViewById<TextView>(R.id.btnSocialYt)
        val btnSocialTt = findViewById<TextView>(R.id.btnSocialTt)
        val btnSocialIg = findViewById<TextView>(R.id.btnSocialIg)
        val btnSocialWa = findViewById<TextView>(R.id.btnSocialWa)

        setupBannerFallbackImage()
        setupBannerTextureVideo()

        btnAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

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
            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            val next = !prefs.getBoolean("pet_overlay_enabled", true)
            prefs.edit().putBoolean("pet_overlay_enabled", next).apply()
            updatePetButtonLabel()
            Toast.makeText(
                this,
                if (next) "Pet overlay diaktifkan" else "Pet overlay dimatikan",
                Toast.LENGTH_SHORT
            ).show()
        }

        btnHistory.setOnClickListener {
            showHistoryDialog()
        }

        btnSocialYt.setOnClickListener { openUrl("https://youtube.com") }
        btnSocialTt.setOnClickListener { openUrl("https://tiktok.com") }
        btnSocialIg.setOnClickListener { openUrl("https://instagram.com") }
        btnSocialWa.setOnClickListener { openUrl("https://whatsapp.com/channel") }

        updatePetButtonLabel()
        updateAccessibilityPrompt()
        renderAppList()
    }

    private fun setupBannerFallbackImage() {
        ivPosterBanner.visibility = View.VISIBLE
        val gifResId = resources.getIdentifier("header_loop", "drawable", packageName)
        if (gifResId != 0) {
            Glide.with(this).asGif().load(gifResId).into(ivPosterBanner)
            return
        }

        val posterResId = resources.getIdentifier("poster_banner", "drawable", packageName)
        if (posterResId != 0) {
            ivPosterBanner.setImageResource(posterResId)
        }
    }

    private fun setupBannerTextureVideo() {
        val videoResId = resources.getIdentifier("banner_loop", "raw", packageName)
        if (videoResId == 0) {
            showFallbackBanner()
            return
        }

        pendingVideoUri = Uri.parse("android.resource://$packageName/$videoResId")
        tvBannerLoop.alpha = 0f
        tvBannerLoop.visibility = View.VISIBLE

        tvBannerLoop.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                startMediaPlayerOnSurface(surface, width, height)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                mediaPlayer?.let { mp ->
                    if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                        applyCenterCropTransform(width, height, mp.videoWidth, mp.videoHeight)
                    }
                }
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                releaseMediaPlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }

        if (tvBannerLoop.isAvailable) {
            val surface = tvBannerLoop.surfaceTexture
            if (surface != null) {
                startMediaPlayerOnSurface(surface, tvBannerLoop.width, tvBannerLoop.height)
            }
        }
    }

    private fun startMediaPlayerOnSurface(surfaceTexture: SurfaceTexture, viewW: Int, viewH: Int) {
        val uri = pendingVideoUri ?: return
        releaseMediaPlayer()
        isBannerVideoPrepared = false

        try {
            val surf = Surface(surfaceTexture)
            videoSurface = surf

            val mp = MediaPlayer().apply {
                setDataSource(this@MainActivity, uri)
                setSurface(surf)
                isLooping = true
                setVolume(0f, 0f)
                setOnPreparedListener { prepared ->
                    isBannerVideoPrepared = true
                    val targetW = if (tvBannerLoop.width > 0) tvBannerLoop.width else viewW
                    val targetH = if (tvBannerLoop.height > 0) tvBannerLoop.height else viewH
                    if (prepared.videoWidth > 0 && prepared.videoHeight > 0 && targetW > 0 && targetH > 0) {
                        applyCenterCropTransform(targetW, targetH, prepared.videoWidth, prepared.videoHeight)
                    }
                    prepared.start()
                    tvBannerLoop.animate().alpha(1f).setDuration(220).start()
                    ivPosterBanner.animate().alpha(0f).setDuration(220).withEndAction {
                        ivPosterBanner.visibility = View.GONE
                    }.start()
                }
                setOnErrorListener { _, _, _ ->
                    showFallbackBanner()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            showFallbackBanner()
        }
    }

    private fun applyCenterCropTransform(viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
        if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return

        val viewRatio = viewW.toFloat() / viewH.toFloat()
        val videoRatio = videoW.toFloat() / videoH.toFloat()

        var scaleX = 1f
        var scaleY = 1f

        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
        } else {
            scaleY = viewRatio / videoRatio
        }

        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        }
        tvBannerLoop.setTransform(matrix)
    }

    private fun releaseMediaPlayer() {
        isBannerVideoPrepared = false
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        mediaPlayer?.release()
        mediaPlayer = null

        videoSurface?.release()
        videoSurface = null
    }

    private fun showFallbackBanner() {
        releaseMediaPlayer()
        tvBannerLoop.alpha = 0f
        tvBannerLoop.visibility = View.GONE
        ivPosterBanner.alpha = 1f
        ivPosterBanner.visibility = View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        updatePetButtonLabel()
        updateAccessibilityPrompt()
        renderAppList()
        if (isBannerVideoPrepared) {
            mediaPlayer?.let { mp ->
                if (!mp.isPlaying) {
                    runCatching { mp.start() }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
                runCatching { mp.pause() }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseMediaPlayer()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak bisa membuka tautan", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updatePetButtonLabel() {
        val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
        val enabled = Settings.canDrawOverlays(this) && prefs.getBoolean("pet_overlay_enabled", true)
        btnPetOverlay.text = if (enabled) "Pet: ON" else "Pet: OFF"
    }

    private fun showHistoryDialog() {
        val keys = trackedApps.map { it.prefsKey }
        val d1 = UsageHistoryHelper.formatDuration(UsageHistoryHelper.getTotalMs(this, 1, keys))
        val d3 = UsageHistoryHelper.formatDuration(UsageHistoryHelper.getTotalMs(this, 3, keys))
        val d7 = UsageHistoryHelper.formatDuration(UsageHistoryHelper.getTotalMs(this, 7, keys))
        val d30 = UsageHistoryHelper.formatDuration(UsageHistoryHelper.getTotalMs(this, 30, keys))

        val message = """
            1 Hari: $d1
            3 Hari: $d3
            1 Minggu: $d7
            1 Bulan: $d30
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Riwayat Penggunaan")
            .setMessage(message)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun getOrCreateDeviceUserId(): String {
        val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
        val existing = prefs.getString("user_uid", null)
        if (existing != null) return existing

        val generated = "USR-" + UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        prefs.edit().putString("user_uid", generated).apply()
        return generated
    }

    private fun createFreshRequestId(appKey: String): String {
        val uid = getOrCreateDeviceUserId()
        val nonce = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        return "$uid-${appKey.uppercase(Locale.US)}-${UnlockCodeGenerator.todayKey()}-$nonce"
    }

    private fun getOrCreatePendingRequestId(appKey: String): String {
        val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
        val key = "pending_req_$appKey"
        val existing = prefs.getString(key, null)
        if (!existing.isNullOrBlank()) return existing

        val fresh = createFreshRequestId(appKey)
        prefs.edit().putString(key, fresh).apply()
        return fresh
    }

    private fun clearPendingRequestId(appKey: String) {
        val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
        prefs.edit().remove("pending_req_$appKey").apply()
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "Request ID disalin", Toast.LENGTH_SHORT).show()
    }

    private fun updateAccessibilityPrompt() {
        val isEnabled = isAccessibilityServiceEnabled()
        panelAccessibilityPrompt.visibility = if (isEnabled) View.GONE else View.VISIBLE
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(this, BlockerService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledServices
            .split(':')
            .any { it.equals(expectedComponent, ignoreCase = true) }
    }

    private fun showUnlockDialog(app: AppLimitConfig, switchView: SwitchCompat) {
        clearPendingRequestId(app.prefsKey)
        val requestId = getOrCreatePendingRequestId(app.prefsKey)
        val expectedCode = UnlockCodeGenerator.generate(requestId)

        val dialog = Dialog(this)
        val dialogView = layoutInflater.inflate(R.layout.dialog_unlock_code, null)
        dialog.setContentView(dialogView)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(false)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val tvTitle = dialogView.findViewById<TextView>(R.id.tvUnlockTitle)
        val tvReq = dialogView.findViewById<TextView>(R.id.tvRequestId)
        val ibCopy = dialogView.findViewById<ImageButton>(R.id.ibCopyRequestId)
        val etCode = dialogView.findViewById<EditText>(R.id.etUnlockCode)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnUnlockCancel)
        val btnConfirm = dialogView.findViewById<Button>(R.id.btnUnlockConfirm)

        tvTitle.text = "Matikan ${app.label}"
        tvReq.text = "Request ID: $requestId"

        ibCopy.setOnClickListener {
            copyToClipboard("Request ID", requestId)
        }

        var isUnlocked = false

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnConfirm.setOnClickListener {
            val input = etCode.text.toString().trim()
            if (input == expectedCode) {
                isUnlocked = true
                val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
                prefs.edit()
                    .putBoolean("enabled_${app.prefsKey}", false)
                    .remove("pending_req_${app.prefsKey}")
                    .apply()

                dialog.setOnDismissListener(null)
                dialog.dismiss()

                Toast.makeText(this, "Pembatasan ${app.label} dimatikan", Toast.LENGTH_SHORT).show()
                renderAppList()
            } else {
                etCode.error = "Kode salah"
                Toast.makeText(this, "Kode salah", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.setOnDismissListener {
            if (!isUnlocked) {
                clearPendingRequestId(app.prefsKey)
                switchView.setOnCheckedChangeListener(null)
                switchView.isChecked = true
                renderAppList()
            }
        }

        dialog.show()
    }

    private fun showLimitDialog(app: AppLimitConfig, currentLimitMin: Int) {
        val dialog = Dialog(this)
        val dialogView = layoutInflater.inflate(R.layout.dialog_set_limit, null)
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val tvTitle = dialogView.findViewById<TextView>(R.id.tvDialogTitle)
        val tvSubtitle = dialogView.findViewById<TextView>(R.id.tvDialogSubtitle)
        val etLimit = dialogView.findViewById<EditText>(R.id.etDialogLimitMin)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnDialogCancel)
        val btnSave = dialogView.findViewById<Button>(R.id.btnDialogSave)

        tvTitle.text = "Atur batas waktu"
        tvSubtitle.text = "Batas harian untuk ${app.label} (menit)"
        etLimit.setText(currentLimitMin.toString())
        etLimit.setSelection(etLimit.text.length)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val input = etLimit.text.toString().toIntOrNull()
            if (input == null || input < 1) {
                Toast.makeText(this, "Masukkan minimal 1 menit", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
            prefs.edit().putInt("limit_${app.prefsKey}", input).apply()
            Toast.makeText(this, "Batas ${app.label} disimpan: $input menit", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            renderAppList()
        }

        dialog.show()
    }

    private fun renderAppList() {
        containerApps.removeAllViews()
        val prefs = getSharedPreferences("antiscroll_prefs", MODE_PRIVATE)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val savedDate = prefs.getString("date", today)

        val inflater = LayoutInflater.from(this)

        for (app in trackedApps) {
            val view = inflater.inflate(R.layout.item_app_limit, containerApps, false)

            val tvAppName = view.findViewById<TextView>(R.id.tvAppName)
            val cbEnabled = view.findViewById<SwitchCompat>(R.id.cbEnabled)
            val tvUsage = view.findViewById<TextView>(R.id.tvUsage)
            val progressBar = view.findViewById<StripedProgressBar>(R.id.progressBar)
            val btnSetLimit = view.findViewById<Button>(R.id.btnSetLimit)

            val isEnabled = prefs.getBoolean("enabled_${app.prefsKey}", true)
            val limitMin = prefs.getInt("limit_${app.prefsKey}", 30).coerceAtLeast(1)
            val usedMs = if (savedDate == today) prefs.getLong("used_${app.prefsKey}", 0L) else 0L

            val limitMs = limitMin * 60_000L
            val percent = ((usedMs.toDouble() / limitMs.toDouble()) * 100.0).toInt().coerceIn(0, 100)

            val totalSec = usedMs / 1000L
            val usedMin = totalSec / 60L
            val usedSec = totalSec % 60L

            tvAppName.text = app.label
            cbEnabled.setOnCheckedChangeListener(null)
            cbEnabled.isChecked = isEnabled
            tvUsage.text = "${usedMin}m ${usedSec}s / ${limitMin}m (${percent}%)"
            progressBar.setProgress(percent)

            cbEnabled.setOnCheckedChangeListener { _, checked ->
                if (!checked && isEnabled) {
                    cbEnabled.isChecked = true
                    showUnlockDialog(app, cbEnabled)
                } else {
                    prefs.edit().putBoolean("enabled_${app.prefsKey}", checked).apply()
                    renderAppList()
                }
            }

            btnSetLimit.setOnClickListener {
                showLimitDialog(app, limitMin)
            }

            containerApps.addView(view)
        }
    }
}
