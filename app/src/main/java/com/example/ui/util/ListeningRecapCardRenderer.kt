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
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.example.data.model.ListeningInsights
import java.io.File
import java.io.FileOutputStream

/**
 * Generates an offline, studio-styled PNG Listening Recap card (`1080×1350`) using
 * Android Canvas and shares it through [FileProvider] (`shared_recaps/`).
 */
object ListeningRecapCardRenderer {

    private const val DIR_NAME = "shared_recaps"
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350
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
        insights: ListeningInsights,
        breakdown: LibraryInsightsBreakdown
    ): Bitmap {
        val bitmap = createBitmap(CARD_WIDTH, CARD_HEIGHT)
        val canvas = Canvas(bitmap)

        // Deep obsidian studio gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(),
                intArrayOf(Color.rgb(12, 14, 19), Color.rgb(22, 24, 34), Color.rgb(14, 16, 22)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        // Subtle coral-accent glow top right
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 112, 82)
        }
        canvas.drawCircle(900f, 200f, 340f, glowPaint)

        // Outer hairline studio frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(65, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(48f, 48f, CARD_WIDTH - 48f, CARD_HEIGHT - 48f), 44f, 44f, framePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 220, 224, 232)
            textSize = 32f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 128, 96)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 200, 206, 218)
            textSize = 26f
        }
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 255, 255, 255)
        }

        canvas.drawText("SONICBLOOM", 96f, 148f, accentPaint)
        canvas.drawText("Listening Recap", 96f, 226f, titlePaint)
        canvas.drawText("Offline local studio summary", 96f, 276f, subtitlePaint)

        // Stat grid
        val stats = listOf(
            "TOTAL PLAYS" to insights.totalPlays.toString(),
            "LISTENING TIME" to formatDurationMs(insights.totalListeningMs),
            "STREAK" to "${insights.currentStreakDays} days",
            "LOSSLESS" to "${breakdown.losslessPercent}%"
        )
        stats.forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val left = 96f + col * 456f
            val top = 340f + row * 196f
            canvas.drawRoundRect(RectF(left, top, left + 432f, top + 168f), 28f, 28f, panelPaint)
            canvas.drawText(label, left + 32f, top + 58f, statLabelPaint)
            canvas.drawText(value, left + 32f, top + 126f, statValuePaint)
        }

        var y = 788f
        canvas.drawText("TOP ARTISTS", 96f, y, accentPaint)
        y += 54f
        val topArtists = insights.topArtists.take(4)
        if (topArtists.isEmpty()) {
            canvas.drawText("Keep listening to fill your artist rankings", 96f, y, subtitlePaint)
            y += 54f
        } else {
            topArtists.forEachIndexed { idx, artist ->
                canvas.drawText("#${idx + 1}  ${artist.artist.take(26)}", 96f, y, statValuePaint.apply { textSize = 36f })
                canvas.drawText("${artist.totalPlays} plays", 790f, y, subtitlePaint)
                y += 62f
            }
        }

        y += 32f
        if (breakdown.topMoods.isNotEmpty()) {
            canvas.drawText("TOP MOODS", 96f, y, accentPaint)
            y += 52f
            val moodSummary = breakdown.topMoods.take(4).joinToString("  •  ") { "${it.mood} (${it.count})" }
            canvas.drawText(moodSummary.take(46), 96f, y, subtitlePaint)
            y += 64f
        }

        canvas.drawText(
            "Dominant codec: ${insights.dominantFormat}  •  100% on-device",
            96f,
            CARD_HEIGHT - 104f,
            statLabelPaint
        )
        return bitmap
    }

    fun shareRecapCard(
        context: Context,
        insights: ListeningInsights,
        breakdown: LibraryInsightsBreakdown
    ): Result<Unit> = runCatching {
        purgeExpired(context)
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val file = File(dir, "sonicbloom_recap_${System.currentTimeMillis()}.png")
        val bmp = renderBitmap(insights, breakdown)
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
            putExtra(Intent.EXTRA_SUBJECT, "SonicBloom Listening Recap")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Listening Recap").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
