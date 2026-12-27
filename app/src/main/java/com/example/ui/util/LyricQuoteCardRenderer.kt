package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import java.io.File
import java.io.FileOutputStream

/**
 * Offline Canvas renderer generating a square (`1080×1080`) studio-styled lyric quote card PNG
 * and sharing it via [FileProvider] (`shared_quotes/`).
 */
object LyricQuoteCardRenderer {

    private const val DIR_NAME = "shared_quotes"
    private const val CARD_SIZE = 1080
    private const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun purgeExpired(context: Context) {
        val dir = File(context.cacheDir, DIR_NAME)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
    }

    fun renderBitmap(
        quoteText: String,
        trackTitle: String,
        artistName: String,
        accentColorInt: Int = Color.rgb(255, 128, 96)
    ): Bitmap {
        val bitmap = createBitmap(CARD_SIZE, CARD_SIZE)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_SIZE.toFloat(), CARD_SIZE.toFloat(),
                intArrayOf(Color.rgb(12, 14, 19), Color.rgb(24, 27, 38), Color.rgb(13, 15, 22)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_SIZE.toFloat(), CARD_SIZE.toFloat(), bgPaint)

        // Subtle accent orb glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, Color.red(accentColorInt), Color.green(accentColorInt), Color.blue(accentColorInt))
        }
        canvas.drawCircle(860f, 220f, 280f, glowPaint)

        // Hairline card border
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(65, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(52f, 52f, CARD_SIZE - 52f, CARD_SIZE - 52f), 48f, 48f, framePaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColorInt
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val quoteMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, Color.red(accentColorInt), Color.green(accentColorInt), Color.blue(accentColorInt))
            textSize = 140f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("SONICBLOOM", 104f, 154f, accentPaint)
        canvas.drawText("\u201C", 96f, 320f, quoteMarkPaint)

        val cleanQuote = quoteText.trim().take(280).ifBlank { trackTitle }
        val quoteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = when {
                cleanQuote.length > 140 -> 44f
                cleanQuote.length > 80 -> 52f
                else -> 62f
            }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val layoutWidth = CARD_SIZE - 208
        val staticLayout = StaticLayout.Builder.obtain(cleanQuote, 0, cleanQuote.length, quoteTextPaint, layoutWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(10f, 1.15f)
            .build()
        canvas.withTranslation(104f, 340f) {
            staticLayout.draw(this)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 215, 220, 232)
            textSize = 30f
        }
        canvas.drawText(trackTitle.take(36), 104f, CARD_SIZE - 164f, titlePaint)
        canvas.drawText(artistName.take(42), 104f, CARD_SIZE - 116f, artistPaint)
        return bitmap
    }

    fun shareQuoteCard(
        context: Context,
        quoteText: String,
        trackTitle: String,
        artistName: String,
        accentColorInt: Int = Color.rgb(255, 128, 96)
    ): Result<Unit> = runCatching {
        purgeExpired(context)
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val file = File(dir, "sonicbloom_lyric_${System.currentTimeMillis()}.png")
        val bmp = renderBitmap(quoteText, trackTitle, artistName, accentColorInt)
        try {
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        } finally {
            bmp.recycle()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Lyrics • $trackTitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Lyric Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
