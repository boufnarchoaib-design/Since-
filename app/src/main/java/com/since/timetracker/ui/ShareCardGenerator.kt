package com.since.timetracker.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.Moment
import java.io.File
import java.io.FileOutputStream

object ShareCardGenerator {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    fun createCardUri(context: Context, moment: Moment, darkTheme: Boolean): Uri? {
        return try {
            val bitmap = renderCard(moment, darkTheme)
            val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
            val outFile = File(shareDir, "since-card-${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun renderCard(moment: Moment, darkTheme: Boolean): Bitmap {
        val diff = DateMath.calc(moment.date)
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bg = if (darkTheme) Color.parseColor("#0A0A0C") else Color.parseColor("#F4F3F8")
        val cardFill = if (darkTheme) Color.argb(22, 255, 255, 255) else Color.argb(190, 255, 255, 255)
        val cardBorder = if (darkTheme) Color.argb(38, 255, 255, 255) else Color.argb(28, 0, 0, 0)
        val textColor = if (darkTheme) Color.parseColor("#F2F2F5") else Color.parseColor("#17171C")
        val mutedColor = if (darkTheme) Color.parseColor("#9A9AA8") else Color.parseColor("#6C6C78")
        val accent = if (darkTheme) Color.parseColor("#B9A7FF") else Color.parseColor("#6A4DF0")
        val accent2 = if (darkTheme) Color.parseColor("#7FD6FF") else Color.parseColor("#1389C4")

        // Base background
        canvas.drawColor(bg)

        // Glow 1 (top right)
        val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.85f,
                HEIGHT * 0.10f,
                760f,
                Color.argb(if (darkTheme) 80 else 50, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), glow1)

        // Glow 2 (bottom left)
        val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.12f,
                HEIGHT * 0.82f,
                680f,
                Color.argb(if (darkTheme) 62 else 40, Color.red(accent2), Color.green(accent2), Color.blue(accent2)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), glow2)

        // Glass inner card
        val cardRect = RectF(72f, 96f, WIDTH - 72f, HEIGHT - 96f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardFill }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardBorder
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 64f, 64f, fillPaint)
        canvas.drawRoundRect(cardRect, 64f, 64f, strokePaint)

        // Emoji badge
        val badgeSize = 180f
        val badgeRect = RectF(
            (WIDTH - badgeSize) / 2f,
            210f,
            (WIDTH + badgeSize) / 2f,
            210f + badgeSize
        )
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) Color.parseColor("#18181F") else Color.WHITE
        }
        canvas.drawRoundRect(badgeRect, 54f, 54f, badgeBg)
        canvas.drawRoundRect(badgeRect, 54f, 54f, strokePaint)

        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 92f
            textAlign = Paint.Align.CENTER
        }
        val emojiY = badgeRect.centerY() - (emojiPaint.descent() + emojiPaint.ascent()) / 2f
        canvas.drawText(moment.icon, WIDTH / 2f, emojiY, emojiPaint)

        // Title (multi-line safe)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 62f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val titleLayout = StaticLayout.Builder.obtain(
            moment.title,
            0,
            moment.title.length,
            titlePaint,
            WIDTH - 220
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(110f, 445f)
        titleLayout.draw(canvas)
        canvas.restore()

        val afterTitleY = 445f + titleLayout.height + 36f

        // Subtitle ("X years ago" / "Today")
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(DateMath.headText(diff), WIDTH / 2f, afterTitleY, subPaint)

        // Hero big days number with gradient
        val daysStr = DateMath.formatNumber(diff.totalDays)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = if (daysStr.length > 5) 168f else 210f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            shader = LinearGradient(
                WIDTH * 0.25f,
                0f,
                WIDTH * 0.75f,
                0f,
                accent,
                accent2,
                Shader.TileMode.CLAMP
            )
        }
        val heroY = afterTitleY + 215f
        canvas.drawText(daysStr, WIDTH / 2f, heroY, heroPaint)

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 28f
            letterSpacing = 0.22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (diff.future) "DAYS UNTIL" else "DAYS SINCE",
            WIDTH / 2f,
            heroY + 56f,
            unitPaint
        )

        // Breakdown row (Years / Months / Weeks / Days)
        val statTop = heroY + 115f
        val gap = 22f
        val totalRowW = WIDTH - 200f
        val pillW = (totalRowW - gap * 3) / 4f
        val stats = listOf(
            DateMath.formatNumber(diff.years) to "YEARS",
            DateMath.formatNumber(diff.months) to "MONTHS",
            DateMath.formatNumber(diff.weeks) to "WEEKS",
            DateMath.formatNumber(diff.days) to "DAYS"
        )
        val statNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 44f
            textAlign = Paint.Align.CENTER
        }
        val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 20f
            letterSpacing = 0.12f
            textAlign = Paint.Align.CENTER
        }
        stats.forEachIndexed { idx, (value, label) ->
            val left = 100f + idx * (pillW + gap)
            val rect = RectF(left, statTop, left + pillW, statTop + 128f)
            canvas.drawRoundRect(rect, 30f, 30f, fillPaint)
            canvas.drawRoundRect(rect, 30f, 30f, strokePaint)
            canvas.drawText(value, rect.centerX(), rect.top + 60f, statNumPaint)
            canvas.drawText(label, rect.centerX(), rect.top + 98f, statLabelPaint)
        }

        // Original date
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }
        val origLine = DateMath.formatDate(moment.date) +
            if (moment.category.isNotBlank()) "  ·  ${moment.category}" else ""
        canvas.drawText(origLine, WIDTH / 2f, HEIGHT - 230f, datePaint)

        // Subtle Since. brand mark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 44f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Since.", WIDTH / 2f, HEIGHT - 150f, brandPaint)

        return bitmap
    }
}
