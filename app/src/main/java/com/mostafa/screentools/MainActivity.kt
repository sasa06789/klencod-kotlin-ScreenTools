package com.mostafa.screentools

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.*
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.Settings
import android.view.*
import android.widget.*
import java.io.File

class MainActivity : Activity() {
    companion object {
        var recording = false
        var recorder: MediaRecorder? = null
        var projection: MediaProjection? = null
        var virtualDisplay: VirtualDisplay? = null
        var videoFile: File? = null
    }
    private lateinit var manager: MediaProjectionManager
    private var mode = 0

    private fun bg() = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor("#101820"), Color.parseColor("#1B2A3A")))
    private fun rounded(c: String, r: Float) = GradientDrawable().apply { setColor(Color.parseColor(c)); cornerRadius = r }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        when (val m = intent.getIntExtra("mode", -1)) {
            0 -> { stopService(Intent(this, FloatingService::class.java)); finish(); return }
            2 -> if (recording) { stopRecording(); finish(); return } else { mode = 2; startCapture(); return }
            1, 3 -> { mode = m; startCapture(); return }
        }
        showSplash()
    }

    private fun showSplash() {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = bg() }
        l.addView(TextView(this).apply { text = "◉"; textSize = 80f; setTextColor(Color.parseColor("#4FC3F7")); gravity = Gravity.CENTER })
        l.addView(TextView(this).apply { text = "Screen Tools"; textSize = 34f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD })
        setContentView(l)
        Handler(Looper.getMainLooper()).postDelayed({ showHome() }, 1500)
   