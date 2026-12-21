package com.mostafa.screentools

import android.app.Activity
import android.content.*
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.FileInputStream

class TextSelectActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val path = intent.getStringExtra("path") ?: return finish()
        val bitmap = BitmapFactory.decodeStream(FileInputStream(path))
        val root = FrameLayout(this)
        val img = ImageView(this).apply { setImageBitmap(bitmap); scaleType = ImageView.ScaleType.FIT_XY }
        root.addView(img, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val w = resources.displayMetrics.widthPixels; val h = resources.displayMetrics.heightPixels
                val sx = w.toFloat() / bitmap.width; val sy = h.toFloat() / bitmap.height
                result.textBlocks.flatMap { it.lines }.forEach { line ->
                    val r = line.boundingBox ?: return@forEach
                    val t = TextView(this).apply {
                        text = line.text; setTextColor(Color.TRANSPARENT)
                        setOnClickListener {
                            val clip = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            clip.setPrimaryClip(ClipData.newPlainText("text", line.text))
                            Toast.makeText(this@TextSelectActivity, "اتنسخ: ${line.text}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    t.layoutParams = FrameLayout.LayoutParams((r.width() * sx).toInt(), (r.height() * sy).toInt()).apply {
                        leftMargin = (r.left * sx).toInt(); topMargin = (r.top * sy).toInt()
                    }
                    root.addView(t)
                }
                Toast.makeText(this, "دوس على أي كلام عشان تنسخه", Toast.LENGTH_LONG).show()
            }
    }
}