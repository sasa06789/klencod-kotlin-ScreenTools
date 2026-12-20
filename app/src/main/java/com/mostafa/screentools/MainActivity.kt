package com.mostafa.screentools

import android.app.Activity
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
import android.view.Gravity
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

class MainActivity : Activity() {
    private lateinit var manager: MediaProjectionManager
    private var mode = 0
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var recording = false
    private var videoFile: File? = null

    private fun bg() = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor("#0F2027"), Color.parseColor("#203A43"), Color.parseColor("#2C5364"))
    )
    private fun rounded(color: String, radius: Float) = GradientDrawable().apply {
        setColor(Color.parseColor(color)); cornerRadius = radius
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val autoMode = intent.getIntExtra("mode", -1)
        if (autoMode == 0) { stopService(Intent(this, FloatingService::class.java)); finish(); return }
        if (autoMode in 1..3) {
            mode = autoMode
            if (mode == 2 && recording) stopRecording() else startCapture()
            return
        }
        showSplash()
    }

    private fun showSplash() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = bg()
        }
        layout.addView(TextView(this).apply { text = "📸"; textSize = 90f; gravity = Gravity.CENTER })
        layout.addView(TextView(this).apply {
            text = "Screen Tools"; textSize = 38f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        })
        layout.addView(TextView(this).apply {
            text = "لقطة • تسجيل • نسخ كلام"; textSize = 16f
            setTextColor(Color.parseColor("#B0BEC5")); gravity = Gravity.CENTER
        })
        setContentView(layout)
        Handler(Looper.getMainLooper()).postDelayed({ showHome() }, 1800)
    }

    override fun onResume() { super.onResume() }

    private fun showHome() {
        val canFloat = Settings.canDrawOverlays(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(70, 120, 70, 70); background = bg()
        }
        root.addView(TextView(this).apply {
            text = "أهلًا بيك 👋"; textSize = 32f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = if (canFloat) "كل الأذونات جاهزة، شغّل الأيقونة العائمة" else "محتاجين إذن واحد عشان الأيقونة تظهر فوق التطبيقات"
            textSize = 16f; setTextColor(Color.parseColor("#B0BEC5")); setPadding(0, 15, 0, 60)
        })

        fun card(icon: String, title: String, desc: String, color: String, click: () -> Unit) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(50, 45, 50, 45); background = rounded("#1EFFFFFF", 55f)
                isClickable = true; setOnClickListener { click() }
            }
            box.addView(TextView(this).apply {
                text = icon; textSize = 28f; gravity = Gravity.CENTER
                background = rounded(color, 40f); layoutParams = LinearLayout.LayoutParams(150, 150)
            })
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 0, 0, 0) }
            texts.addView(TextView(this).apply {
                text = title; textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            })
            texts.addView(TextView(this).apply {
                text = desc; textSize = 14f; setTextColor(Color.parseColor("#B0BEC5"))
            })
            box.addView(texts)
            root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 40 })
        }

        if (!canFloat) {
            card("🔐", "السماح بالظهور فوق التطبيقات", "دوس هنا وفعّل المفتاح وارجع", "#FF9800") {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                Toast.makeText(this, "فعّل المفتاح وارجع للتطبيق", Toast.LENGTH_LONG).show()
                Handler(Looper.getMainLooper()).postDelayed({ showHome() }, 3000)
            }
        }
        card("🫧", "تشغيل الأيقونة العائمة", "هتظهر فوق أي تطبيق، اسحبها وحركها", "#9C27B0") {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, FloatingService::class.java))
                Toast.makeText(this, "الأيقونة ظهرت، اخرج بره وجربها", Toast.LENGTH_LONG).show()
                moveTaskToBack(true)
            } else Toast.makeText(this, "فعّل الإذن اللي فوق الأول", Toast.LENGTH_LONG).show()
        }
        card("📸", "لقطة شاشة", "من غير أيقونة عائمة", "#2196F3") { mode = 1; startCapture() }
        card("🎥", "تسجيل شاشة", "دوس تاني للإيقاف", "#F44336") {
            if (recording) stopRecording() else { mode = 2; startCapture() }
        }
        card("📋", "نسخ الكلام", "انسخ أي نص ظاهر قدامك", "#4CAF50") { mode = 3; startCapture() }
        setContentView(root)
    }

    private fun startCapture() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9)
        startForegroundService(Intent(this, CaptureService::class.java))
        Handler(Looper.getMainLooper()).postDelayed({
            startActivityForResult(manager.createScreenCaptureIntent(), 100)
        }, 500)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != 100 || res != RESULT_OK || data == null) { showHome(); return }
        projection = manager.getMediaProjection(res, data)
        moveTaskToBack(true)
        if (mode == 2) startRecording() else Handler(Looper.getMainLooper()).postDelayed({ takeScreenshot() }, 600)
    }

    private fun screenSize(): Point { val p = Point(); windowManager.defaultDisplay.getRealSize(p); return p }

    private fun takeScreenshot() {
        val size = screenSize()
        val reader = ImageReader.newInstance(size.x, size.y, PixelFormat.RGBA_8888, 2)
        display = projection?.createVirtualDisplay("cap", size.x, size.y, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, null)
        Handler(Looper.getMainLooper()).postDelayed({
            val image = reader.acquireLatestImage() ?: return@postDelayed
            val plane = image.planes[0]
            val bitmap = Bitmap.createBitmap(size.x + plane.rowStride / plane.pixelStride - size.x, size.y, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(plane.buffer)
            val cropped = Bitmap.createBitmap(bitmap, 0, 0, size.x, size.y)
            image.close(); display?.release(); projection?.stop()
            stopService(Intent(this, CaptureService::class.java))
            if (mode == 1) saveImage(cropped) else copyText(cropped)
        }, 700)
    }

    private fun saveImage(bitmap: Bitmap) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "shot_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ScreenTools")
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        uri?.let { contentResolver.openOutputStream(it)?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } }
        Toast.makeText(this, "اتحفظت اللقطة في المعرض ✅", Toast.LENGTH_LONG).show()
    }

    private fun copyText(bitmap: Bitmap) {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener {
                val clip = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText("text", it.text))
                Toast.makeText(this, if (it.text.isEmpty()) "ملقيتش كلام" else "اتنسخ الكلام ✅", Toast.LENGTH_LONG).show()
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
        display = projection?.createVirtualDisplay("rec", size.x, size.y, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder!!.surface, null, null)
        recorder?.start(); recording = true
        Toast.makeText(this, "بيسجل دلوقتي 🔴", Toast.LENGTH_LONG).show()
    }

    private fun stopRecording() {
        try { recorder?.stop() } catch (e: Exception) {}
        recorder?.release(); display?.release(); projection?.stop()
        stopService(Intent(this, CaptureService::class.java)); recording = false
        Toast.makeText(this, "اتحفظ الفيديو: ${videoFile?.name}", Toast.LENGTH_LONG).show()
    }
}