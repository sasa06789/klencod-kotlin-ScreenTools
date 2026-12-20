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
import android.os.*
import android.provider.MediaStore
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
    private lateinit var recordTitle: TextView
    private var videoFile: File? = null

    private fun rounded(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(70, 140, 70, 70)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0F2027"), Color.parseColor("#203A43"), Color.parseColor("#2C5364"))
            )
        }

        root.addView(TextView(this).apply {
            text = "📱"; textSize = 54f; gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Screen Tools"; textSize = 34f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "لقطة • تسجيل • نسخ كلام"; textSize = 16f
            setTextColor(Color.parseColor("#B0BEC5")); gravity = Gravity.CENTER
            setPadding(0, 10, 0, 70)
        })

        fun card(icon: String, title: String, desc: String, color: String, click: () -> Unit): TextView {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(50, 45, 50, 45)
                background = rounded(Color.parseColor("#1EFFFFFF"), 55f)
                isClickable = true; setOnClickListener { click() }
            }
            box.addView(TextView(this).apply {
                text = icon; textSize = 30f; gravity = Gravity.CENTER
                background = rounded(Color.parseColor(color), 40f)
                layoutParams = LinearLayout.LayoutParams(150, 150)
            })
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(40, 0, 0, 0)
            }
            val titleView = TextView(this).apply {
                text = title; textSize = 21f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            }
            texts.addView(titleView)
            texts.addView(TextView(this).apply {
                text = desc; textSize = 14f; setTextColor(Color.parseColor("#B0BEC5"))
            })
            box.addView(texts)
            root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 45 })
            return titleView
        }

        card("📸", "لقطة شاشة", "تتحفظ في المعرض على طول", "#2196F3") { mode = 1; startCapture() }
        recordTitle = card("🎥", "تسجيل شاشة", "فيديو بجودة عالية", "#F44336") {
            if (recording) stopRecording() else { mode = 2; startCapture() }
        }
        card("📋", "نسخ الكلام", "انسخ أي نص ظاهر قدامك", "#4CAF50") { mode = 3; startCapture() }

        root.addView(TextView(this).apply {
            text = "Made by Mostafa"; textSize = 13f
            setTextColor(Color.parseColor("#78909C")); gravity = Gravity.CENTER
            setPadding(0, 40, 0, 0)
        })
        setContentView(root)
    }

    private fun startCapture() {
        startForegroundService(Intent(this, CaptureService::class.java))
        Handler(Looper.getMainLooper()).postDelayed({
            startActivityForResult(manager.createScreenCaptureIntent(), 100)
        }, 500)
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != 100 || res != RESULT_OK || data == null) return
        projection = manager.getMediaProjection(res, data)
        if (mode == 2) startRecording() else takeScreenshot()
    }

    private fun screenSize(): Point {
        val p = Point(); windowManager.defaultDisplay.getRealSize(p); return p
    }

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
        recorder?.start(); recording = true; recordTitle.text = "⏹ إيقاف التسجيل"
        Toast.makeText(this, "بيسجل دلوقتي، اخرج بره التطبيق", Toast.LENGTH_LONG).show()
    }

    private fun stopRecording() {
        try { recorder?.stop() } catch (e: Exception) {}
        recorder?.release(); display?.release(); projection?.stop()
        stopService(Intent(this, CaptureService::class.java))
        recording = false; recordTitle.text = "تسجيل شاشة"
        Toast.makeText(this, "اتحفظ الفيديو: ${videoFile?.name}", Toast.LENGTH_LONG).show()
    }
}