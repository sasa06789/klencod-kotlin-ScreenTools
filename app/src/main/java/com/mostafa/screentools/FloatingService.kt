package com.mostafa.screentools

import android.app.Service
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import kotlin.math.abs

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var bubble: FrameLayout
    private lateinit var menu: LinearLayout
    private lateinit var params: WindowManager.LayoutParams
    private var startX = 0; private var startY = 0; private var downX = 0f; private var downY = 0f
    private var expanded = false
    private val handler = Handler(Looper.getMainLooper())
    private val dockRunnable = Runnable { dock() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        params = WindowManager.LayoutParams(
            dp(56), dp(56),
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 300 }

        bubble = FrameLayout(this)
        val circle = TextView(this).apply {
            text = "◉"; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#7B1FA2"), Color.parseColor("#2196F3"))).apply {
                cornerRadius = dp(28).toFloat(); setStroke(3, Color.WHITE)
            }
            layoutParams = FrameLayout.LayoutParams(dp(56), dp(56))
        }
        bubble.addView(circle)

        menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply { setColor(Color.parseColor("#E6000000")); cornerRadius = dp(20).toFloat() }
        }
        fun item(txt: String, color: String, mode: Int) = TextView(this).apply {
            text = txt; textSize = 20f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = dp(20).toFloat() }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { bottomMargin = dp(8) }
            setOnClickListener {
                val i = Intent(this@FloatingService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); i.putExtra("mode", mode); startActivity(i); collapse()
            }
        }
        menu.addView(item("▣", "#1976D2", 1))
        menu.addView(item("●", "#D32F2F", 2))
        menu.addView(item("T", "#388E3C", 3))
        menu.addView(item("✕", "#616161", 0))

        val root = FrameLayout(this)
        root.addView(bubble); root.addView(menu)

        root.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y; downX = e.rawX; downY = e.rawY
                    handler.removeCallbacks(dockRunnable)
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - downX).toInt()
                    params.y = startY + (e.rawY - downY).toInt()
                    wm.updateViewLayout(root, params)
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawX - downX) < 15 && abs(e.rawY - downY) < 15) {
                        if (expanded) collapse() else expand()
                    } else scheduleDock()
                }
            }
            true
        }
        wm.addView(root, params)
        scheduleDock()
    }

    private fun expand() {
        expanded = true; menu.visibility = View.VISIBLE
        params.width = dp(64); params.height = dp(280); wm.updateViewLayout(bubble.parent as View, params)
    }
    private fun collapse() {
        expanded = false; menu.visibility = View.GONE
        params.width = dp(56); params.height = dp(56); wm.updateViewLayout(bubble.parent as View, params)
        scheduleDock()
    }
    private fun scheduleDock() { handler.removeCallbacks(dockRunnable); handler.postDelayed(dockRunnable, 2500) }
    private fun dock() {
        if (expanded) return
        val w = resources.displayMetrics.widthPixels
        params.x = if (params.x < w / 2) 0 else w - dp(56)
        wm.updateViewLayout(bubble.parent as View, params)
    }
    override fun onBind(i: Intent?) = null
}