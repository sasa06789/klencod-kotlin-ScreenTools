<klencod_action>{"action":"write_file","path":"app/src/main/java/com/mostafa/screentools/MainActivity.kt","content":"package com.mostafa.screentools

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
import java.io.OutputStream
import java.io.FileOutputStream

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
        intArrayOf(Color.parseColor(\"#0F172A\"), Color.parseColor(\"#1E293B\")))
        
    private fun rounded(c: String, r: Float) = GradientDrawable().apply { 
        setColor(Color.parseColor(c))
        cornerRadius = r 
    }
    
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        
        when (val m = intent.getIntExtra(\"mode\", -1)) {
            0 -> { 
                stopService(Intent(this, FloatingService::class.java))
                finish()
                return 
            }
            2 -> {
                if (recording) { 
                    stopRecording()
                    finish()
                    return 
                } else { 
                    mode = 2
                    startCapture()
                    return 
                }
            }
            1, 3 -> { 
                mode = m
                startCapture()
                return 
            }
        }
        
        if (!Settings.canDrawOverlays(this)) {
            showPermissionDialog()
        } else {
            showSplash()
        }
    }

    private fun showPermissionDialog() {
        val l = LinearLayout(this).apply { 
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = bg()
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        
        l.addView(TextView(this).apply {
            text = \"⚠️ صلاحية الظهور فوق التطبيقات\"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
        })
        
        l.addView(TextView(this).apply {
            text = \"يحتاج التطبيق هذه الصلاحية لتفعيل الأداة العائمة السريعة الشبيهة بالتطبيقات الشهيرة.\"
            textSize = 15f
            setTextColor(Color.parseColor(\"#94A3B8\"))
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(24))
        })

        l.addView(Button(this).apply {
            text = \"منح الصلاحية\"
            setTextColor(Color.WHITE)
            background = rounded(\"#3B82F6\", dp(12).toFloat())
            setOnClickListener {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse(\"package:\$packageName\"))
                startActivity(intent)
            }
        })

        setContentView(l)
    }

    private fun showSplash() {
        val l = LinearLayout(this).apply { 
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = bg() 
        }
        
        l.addView(TextView(this).apply { 
            text = \"◉\"
            textSize = 80f
            setTextColor(Color.parseColor(\"#38BDF8\"))
            gravity = Gravity.CENTER 
        })
        
        l.addView(TextView(this).apply { 
            text = \"Screen Tools Pro\"
            textSize = 32f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD 
        })
        
        setContentView(l)
        Handler(Looper.getMainLooper()).postDelayed({ showHome() }, 1800)
    }

    private fun showHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg()
            setPadding(dp(24), dp(36), dp(24), dp(24))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        root.addView(TextView(this).apply {
            text = \"أدوات الشاشة الاحترافية\"
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        })

        root.addView(TextView(this).apply {
            text = \"التقاط، تسجيل، واستخراج النصوص بكل سهولة\"
            textSize = 14f
            setTextColor(Color.parseColor(\"#94A3B8\"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(32))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(\"#1E293B\", dp(16).toFloat())
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }

        fun createButton(icon: String, title: String, subtitle: String, color: String, onClick: () -> Unit): View {
            val btnLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(color, dp(12).toFloat())
                setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
                isClickable = true
                setOnClickListener { onClick() }
            }

            btnLayout.addView(TextView(this).apply {
                text = icon
                textSize = 24f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 0, dp(16), 0)
            })

            val textLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }

            textLayout.addView(TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
            })

            textLayout.addView(TextView(this).apply {
                text = subtitle
                textSize = 12f
                setTextColor(Color.parseColor(\"#CBD5E1\"))
            })

            btnLayout.addView(textLayout)
            return btnLayout
        }

        card.addView(createButton(\"▣\", \"لقطة الشاشة (Screenshot)\", \"التقاط صورة لشاشة الهاتف فوراً\", \"#2563EB\") {
            mode = 1
            startCapture()
        })

        card.addView(createButton(\"●\", if (recording) \"إيقاف التسجيل\" else \"تسجيل الشاشة (Screen Record)\", \"تسجيل فيديو عالي الدقة لشاشتك\", \"#DC2626\") {
            mode = 2
            if (recording) {
                stopRecording()
                Toast.makeText(this, \"تم حفظ الفيديو في الاستوديو\", Toast.LENGTH_SHORT).show()
                showHome()
            } else {
                startCapture()
            }
        })

        card.addView(createButton(\"T\", \"استخراج النصوص (OCR)\", \"نسخ النصوص من الصور والشاشة بسهولة\", \"#16A34A\") {
            mode = 3
            startCapture()
        })

        root.addView(card)

        val floatBtnLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(\"#334155\", dp(12).toFloat())
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) }
            isClickable = true
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    startService(Intent(this@MainActivity, FloatingService::class.java))
                    Toast.makeText(this@MainActivity, \"تم تفعيل الزر العائم\", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    showPermissionDialog()
                }
            }
        }

        floatBtnLayout.addView(TextView(this).apply {
            text = \"🔘 تفعيل الأداة العائمة على الشاشة\"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        })

        root.addView(floatBtnLayout)
        setContentView(root)
    }

    private fun startCapture() {
        val intent = manager.createScreenCaptureIntent()
        startActivityForResult(intent, 100)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            projection = manager.getMediaProjection(resultCode, data)
            startService(Intent(this, CaptureService::class.java))
            
            Handler(Looper.getMainLooper()).postDelayed({
                when (mode) {
                    1 -> takeScreenshot()
                    2 -> startRecording()
                    3 -> takeScreenshotForOCR()
                }
            }, 600)
        } else {
            Toast.makeText(this, \"تم إلغاء الإذن\", Toast.LENGTH_SHORT).show()
            showHome()
        }
    }

    private fun takeScreenshot() {
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        val dpi = resources.displayMetrics.densityDpi

        val imageReader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection?.createVirtualDisplay(\"ScreenShot\", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader.surface, null, null)

        Handler(Looper.getMainLooper()).postDelayed({
            val image = imageReader.acquireLatestImage()
            if (image != null) {
                val planes = image.planes
                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val rowPadding = rowStride - pixelStride * w

                val bitmap = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888)
                bitmap.copyPixelsFromBuffer(buffer)
                image.close()

                val cleanBitmap = Bitmap.createBitmap(bitmap, 0, 0, w, h)
                saveBitmapToGallery(cleanBitmap)
            }
            stopService(Intent(this, CaptureService::class.java))
            projection?.stop()
            finish()
        }, 300)
    }

    private fun takeScreenshotForOCR() {
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        val dpi = resources.displayMetrics.densityDpi

        val imageReader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection?.createVirtualDisplay(\"OCRShot\", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader.surface, null, null)

        Handler(Looper.getMainLooper()).postDelayed({
            val image = imageReader.acquireLatestImage()
            if (image != null) {
                val planes = image.planes
                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val rowPadding = rowStride - pixelStride * w

                val bitmap = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888)
                bitmap.copyPixelsFromBuffer(buffer)
                image.close()

                val cleanBitmap = Bitmap.createBitmap(bitmap, 0, 0, w, h)
                val file = File(cacheDir, \"ocr_temp.png\")
                val stream = FileOutputStream(file)
                cleanBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                stream.close()

                val i = Intent(this, TextSelectActivity::class.java)
                i.putExtra(\"path\", file.absolutePath)
                startActivity(i)
            }
            stopService(Intent(this, CaptureService::class.java))
            projection?.stop()
            finish()
        }, 300)
    }

    private fun saveBitmapToGallery(bitmap: Bitmap) {
        val fos: OutputStream?
        val filename = \"Screenshot_\${System.currentTimeMillis()}.png\"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, \"image/png\")
                put(MediaStore.MediaColumns.RELATIVE_PATH, \"Pictures/ScreenTools\")
            }
            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            fos = imageUri?.let { resolver.openOutputStream(it) }
        } else {
            val imagesDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), \"ScreenTools\")
            if (!imagesDir.exists()) imagesDir.mkdirs()
            val image = File(imagesDir, filename)
            fos = FileOutputStream(image)
        }
        fos?.use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            Toast.makeText(this, \"تم حفظ لقطة الشاشة بنجاح! 📸\", Toast.LENGTH_LONG).show()
        }
    }

    private fun startRecording() {
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        val dpi = resources.displayMetrics.densityDpi

        videoFile = File(getExternalFilesDir(null), \"Record_\${System.currentTimeMillis()}.mp4\")
        recorder = MediaRecorder().apply {
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setVideoEncodingBitRate(512 * 1000 * 4)
            setVideoFrameRate(30)
            setVideoSize(w, h)
            setOutputFile(videoFile!!.absolutePath)
            prepare()
        }

        virtualDisplay = projection?.createVirtualDisplay(\"ScreenRecord\", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder!!.surface, null, null)
        
        recorder?.start()
        recording = true
        Toast.makeText(this, \"بدأ تسجيل الشاشة 🔴\", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun stopRecording() {
        try {
            recorder?.stop()
            recorder?.reset()
            recorder?.release()
            recorder = null
        } catch (e: Exception) { e.printStackTrace() }
        
        virtualDisplay?.release()
        projection?.stop()
        stopService(Intent(this, CaptureService::class.java))
        recording = false

        videoFile?.let { file ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
    put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ScreenTools")
}
contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)?.let { uri ->
    contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().copyTo(out) }
}
        }
        Toast.makeText(this, "تم حفظ الفيديو", Toast.LENGTH_LONG).show()
    }
}