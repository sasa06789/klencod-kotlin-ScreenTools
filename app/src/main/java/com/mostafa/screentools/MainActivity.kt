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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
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
    }

    private fun showHome() {
        val scroll = ScrollView(this).apply { background = bg(); layoutDirection = View.LAYOUT_DIRECTION_LTR }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(dp(22), dp(36), dp(22), dp(30))
        }
        root.addView(TextView(this).apply { text = "Screen Tools"; textSize = 28f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        root.addView(TextView(this).apply {
            text = if (Settings.canDrawOverlays(this@MainActivity)) "جاهز للاستخدام" else "فعّل إذن الظهور فوق التطبيقات الأول"
            textSize = 15f; setTextColor(Color.parseColor("#90A4AE")); setPadding(0, dp(6), 0, dp(24))
            gravity = Gravity.END
        })

        fun card(icon: String, title: String, desc: String, color: String, click: () -> Unit) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                setPadding(dp(16), dp(16), dp(16), dp(16)); background = rounded("#1C2B3A", dp(20).toFloat())
                isClickable = true; setOnClickListener { click() }
            }
            box.addView(TextView(this).apply {
                text = icon; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = rounded(color, dp(16).toFloat()); layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            })
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0) }
            texts.addView(TextView(this).apply { text = title; textSize = 18f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.END })
            texts.addView(TextView(this).apply { text = desc; textSize = 13f; setTextColor(Color.parseColor("#90A4AE")); gravity = Gravity.END })
            box.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        }

        if (!Settings.canDrawOverlays(this)) card("!", "إذن الظهور فوق التطبيقات", "دوس وفعّل المفتاح وارجع", "#FF9800") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Handler(Looper.getMainLooper()).postDelayed({ showHome() }, 4000)
        }
        card("◎", "الأيقونة العائمة", "تظهر فوق كل التطبيقات", "#7B1FA2") {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, FloatingService::class.java)); moveTaskToBack(true)
            } else Toast.makeText(this, "فعّل الإذن الأول", Toast.LENGTH_LONG).show()
        }
        card("▣", "لقطة شاشة", "تتحفظ في المعرض", "#1976D2") { mode = 1; startCapture() }
        card("●", if (recording) "إيقاف التسجيل" else "تسجيل شاشة", "الفيديو يتحفظ في المعرض", "#D32F2F") {
            if (recording) { stopRecording(); showHome() } else { mode = 2; startCapture() }
        }
        card("T", "نسخ الكلام", "اختار النص اللي عايزه بعد التصوير", "#388E3C") { mode = 3; startCapture() }
        scroll.addView(root); setContentView(scroll)
    }

    private fun startCapture() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9)
        startForegroundService(Intent(this, CaptureService::class.java))
        Handler(Looper.getMainLooper()).postDelayed({ startActivityForResult(manager.createScreenCaptureIntent(), 100) }, 500)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != 100 || res != RESULT_OK || data == null) { showHome(); return }
        projection = manager.getMediaProjection(res, data)
        moveTaskToBack(true)
        if (mode == 2) startRecording() else Handler(Looper.getMainLooper()).postDelayed({ takeScreenshot() }, 700)
    }

    private fun screenSize(): Point { val p = Point(); windowManager.defaultDisplay.getRealSize(p); return p }

    private fun takeScreenshot() {
        val size = screenSize()
        val reader = ImageReader.newInstance(size.x, size.y, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection?.createVirtualDisplay("cap", size.x, size.y, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, null)
        Handler(Looper.getMainLooper()).postDelayed({
            val image = reader.acquireLatestImage() ?: return@postDelayed
            val plane = image.planes[0]
            val bmp = Bitmap.createBitmap(size.x + plane.rowStride / plane.pixelStride - size.x, size.y, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(plane.buffer)
            val cropped = Bitmap.createBitmap(bmp, 0, 0, size.x, size.y)
            image.close(); virtualDisplay?.release(); projection?.stop()
            stopService(Intent(this, CaptureService::class.java))
            if (mode == 1) saveImage(cropped) else private fun copyText(bitmap: Bitmap) {
    val file = File(cacheDir, "copy.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    startActivity(Intent(this, TextSelectActivity::class.java).putExtra("path", file.absolutePath))
}
        }, 700)
    }

    private fun saveImage(bitmap: Bitmap) {
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "shot_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ScreenTools")
        }
        contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)?.let {
            contentResolver.openOutputStream(it)?.use { o -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, o) }
        }
        Toast.makeText(this, "اتحفظت في المعرض", Toast.LENGTH_LONG).show()
    }

    private fun copyText(bitmap: Bitmap) {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                if (result.text.isEmpty()) { Toast.makeText(this, "ملقيتش كلام، ملحوظة: النسخ شغال للإنجليزي والأرقام", Toast.LENGTH_LONG).show(); return@addOnSuccessListener }
                val lines = result.textBlocks.flatMap { it.lines }.map { it.text }.toTypedArray()
                AlertDialog.Builder(this).setTitle("اختار الكلام اللي عايز تنسخه")
                    .setItems(lines) { _, which ->
                        val clip = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clip.setPrimaryClip(ClipData.newPlainText("text", lines[which]))
                        Toast.makeText(this, "اتنسخ: ${lines[which]}", Toast.LENGTH_LONG).show()
                    }
                    .setPositiveButton("نسخ الكل") { _, _ ->
                        val clip = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clip.setPrimaryClip(ClipData.newPlainText("text", result.text))
                    }.show()
            }
    }

    private fun startRecording() {
        val size = screenSize()
        videoFile = File(getExternalFilesDir(null), "video_${System.currentTimeMillis()}.mp4")
        recorder = MediaRecorder().apply {
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setVideoSize(size.x, size.y); setVideoFrameRate(30); setVideoEncodingBitRate(8_000_000)
            setOutputFile(videoFile!!.absolutePath); prepare()
        }
        virtualDisplay = projection?.createVirtualDisplay("rec", size.x, size.y, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder!!.surface, null, null)
        recorder?.start(); recording = true
        Toast.makeText(this, "بيسجل، دوس على الأيقونة واختار تسجيل للإيقاف", Toast.LENGTH_LONG).show()
    }

    private fun stopRecording() {
        try { recorder?.stop() } catch (e: Exception) {}
        recorder?.release(); virtualDisplay?.release(); projection?.stop()
        stopService(Intent(this, CaptureService::class.java)); recording = false
        videoFile?.let { file ->
            val v = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ScreenTools")
            }
            contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v)?.let { uri ->
                contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().copyTo(out) }
            }
        }
        Toast.makeText(this, "اتحفظ الفيديو في المعرض", Toast.LENGTH_LONG).show()
    }
}