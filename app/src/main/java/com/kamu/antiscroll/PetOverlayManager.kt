package com.kamu.antiscroll

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide

class PetOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null
    private var params: WindowManager.LayoutParams? = null

    fun showOrUpdate(appLabel: String, remainingMin: Int, percent: Int) {
        if (!Settings.canDrawOverlays(context)) return

        if (overlayView == null) {
            val inflater = LayoutInflater.from(context)
            val view = inflater.inflate(R.layout.overlay_pet_mini, null)

            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = 24
                y = 220
            }

            var initialX = 0
            var initialY = 0
            var touchX = 0f
            var touchY = 0f

            view.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = lp.x
                        initialY = lp.y
                        touchX = event.rawX
                        touchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = initialX - (event.rawX - touchX).toInt()
                        lp.y = initialY + (event.rawY - touchY).toInt()
                        windowManager.updateViewLayout(view, lp)
                        true
                    }
                    else -> false
                }
            }

            windowManager.addView(view, lp)
            overlayView = view
            params = lp
        }

        overlayView?.let { view ->
            val ivPet = view.findViewById<ImageView>(R.id.ivMiniPet)
            val tvBubble = view.findViewById<TextView>(R.id.tvPetBubble)
            val bar = view.findViewById<StripedProgressBar>(R.id.miniProgressBar)

            val petGifResId = context.resources.getIdentifier("pet_loop", "drawable", context.packageName)
            if (petGifResId != 0) {
                Glide.with(context).asGif().load(petGifResId).into(ivPet)
            } else {
                ivPet.setImageResource(android.R.drawable.sym_def_app_icon)
            }

            tvBubble.text = if (remainingMin > 0) {
                "$appLabel: sisa ${remainingMin}m"
            } else {
                "$appLabel: waktu habis"
            }
            bar.setProgress(percent)
        }
    }

    fun hide() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        params = null
    }
}
