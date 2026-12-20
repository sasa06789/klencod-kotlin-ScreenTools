package com.mostafa.screentools

import android.app.Service
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var bubble: TextView
    private var menu: LinearLayout? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        bubble = TextView(this).apply {
            text = "📸"; textSize = 26f; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.parseColor("#2196F3"), Color.parseColor("#9C27B0"))
                gradientType = GradientDrawable.LINEAR_GRADIENT
            }
        }
        params = WindowManager.LayoutParams(
            170, 170,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = 400 }

        var downX = 0; var downY = 0; var startX = 0; var startY = 0; var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = params.x; downY = params.y
                    startX = e.rawX.toInt(); startY = e.rawY.toInt(); moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = downX + e.rawX.toInt() - startX
                    params.y = downY + e.rawY.toInt() - startY
                    if (kotlin.math.abs(params.x - downX) > 15) moved = true
                    wm.updateViewLayout(bubble, params); true
                }
                MotionEvent.ACTION_UP -> { if (!moved) toggleMenu(); true }
                else -> false
            }
        }
        wm.addView(bubble, params)
    }

    private fun toggleMenu() {
        if (menu != null) { wm.removeView(menu); menu = null; return }
        menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 30, 30, 30)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE1A1A2E")); cornerRadius = 50f
            }
        }
        fun item(icon: String, label: String, mode: Int) {
            menu!!.addView(TextView(this).apply {
                text = "$icon  $label"; textSize = 19f; setTextColor(Color.WHITE)
                setPadding(40, 35, 40, 35)
                setOnClickListener {
                    toggleMenu()
                    startActivity(Intent(this@FloatingService, MainActivity::class.java).apply {
                        putExtra("mode", mode)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            })
        }
        item("📸", "لقطة شاشة", 1)
        item("🎥", "تسجيل / إيقاف", 2)
        item("📋", "نسخ الكلام", 3)
        item("✖", "إغلاق الأيقونة", 0)

        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = params.x + 180; y = params.y }
        wm.addView(menu, menuParams)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { wm.removeView(bubble) } catch (e: Exception) {}
        menu?.let { try { wm.removeView(it) } catch (e: Exception) {} }
    }
}