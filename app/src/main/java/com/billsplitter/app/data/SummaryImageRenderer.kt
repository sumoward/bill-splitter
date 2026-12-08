package com.billsplitter.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.SplitSummary
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders a crisp branded PNG receipt summary card for sharing into group chats (WhatsApp, Messages, etc.).
 */
object SummaryImageRenderer {

    fun renderAndSavePngUri(
        context: Context,
        title: String,
        summary: SplitSummary,
        currencySymbol: String,
        payerName: String?,
        paidPersonIds: Set<String>
    ): Uri {
        val width = 1080
        val pad = 56f
        val headerHeight = 220f
        val personRowHeight = 136f
        val totalsBlockHeight = 250f
        val footerHeight = 72f

        val peopleCount = summary.personBreakdowns.size
        val height = (headerHeight + (peopleCount * personRowHeight) + totalsBlockHeight + footerHeight + 60f)
            .toInt()
            .coerceAtLeast(640)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background
        canvas.drawColor(Color.parseColor("#F6F8FB"))

        // Header banner (Deep Teal)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
        }
        canvas.drawRect(0f, 0f, width.toFloat(), headerHeight, headerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#99F6E4")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("BILLSPLIT SUMMARY", pad, 76f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cleanTitle = title.ifBlank { "Group Bill Split" }.take(28)
        canvas.drawText(cleanTitle, pad, 144f, titlePaint)

        val dateStr = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date())
        val subtitle = if (!payerName.isNullOrBlank()) "$dateStr  ·  Paid by $payerName" else dateStr
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFBF1")
            textSize = 30f
        }
        canvas.drawText(subtitle, pad, 190f, subPaint)

        // Per-person cards
        var y = headerHeight + 36f
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#E2E8F0")
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 28f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val avatarTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        summary.personBreakdowns.forEach { breakdown ->
            val rect = RectF(pad, y, width - pad, y + personRowHeight - 18f)
            canvas.drawRoundRect(rect, 28f, 28f, cardBgPaint)
            canvas.drawRoundRect(rect, 28f, 28f, cardStrokePaint)

            val accentInt = breakdown.person.colorHex.toInt()
            val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
            val cx = pad + 56f
            val cy = rect.centerY()
            canvas.drawCircle(cx, cy, 34f, avatarPaint)
            val initial = breakdown.person.name.firstOrNull()?.uppercase() ?: "?"
            canvas.drawText(initial, cx, cy + 12f, avatarTextPaint)

            val isPaid = breakdown.person.id in paidPersonIds
            val displayName = if (isPaid) "${breakdown.person.name}  ✓ Paid" else breakdown.person.name
            canvas.drawText(displayName, pad + 114f, y + 52f, namePaint)

            val details = buildList {
                add("${breakdown.assignedItems.size} item${if (breakdown.assignedItems.size == 1) "" else "s"}")
                if (breakdown.discountShareCents > 0) add("-${CurrencyFormat.formatCents(breakdown.discountShareCents, currencySymbol)} disc")
                if (breakdown.taxShareCents > 0) add("Tax ${CurrencyFormat.formatCents(breakdown.taxShareCents, currencySymbol)}")
                if (breakdown.serviceChargeShareCents > 0) add("Svc ${CurrencyFormat.formatCents(breakdown.serviceChargeShareCents, currencySymbol)}")
                if (breakdown.tipShareCents > 0) add("Tip ${CurrencyFormat.formatCents(breakdown.tipShareCents, currencySymbol)}")
            }.joinToString(" · ")
            canvas.drawText(details.take(46), pad + 114f, y + 92f, detailPaint)

            amountPaint.color = accentInt
            canvas.drawText(
                CurrencyFormat.formatCents(breakdown.totalOwedCents, currencySymbol),
                width - pad - 28f,
                rect.centerY() + 14f,
                amountPaint
            )

            y += personRowHeight
        }

        // Totals box
        y += 14f
        val totalRect = RectF(pad, y, width - pad, y + totalsBlockHeight - 24f)
        val totalBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EEF2F6") }
        canvas.drawRoundRect(totalRect, 26f, 26f, totalBg)

        val rowLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 30f
        }
        val rowValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        var ty = y + 48f
        fun drawTotalLine(label: String, value: String, boldBig: Boolean = false) {
            if (boldBig) {
                rowLabelPaint.textSize = 38f
                rowLabelPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                rowLabelPaint.color = Color.parseColor("#0F766E")
                rowValPaint.textSize = 40f
                rowValPaint.color = Color.parseColor("#0F766E")
            }
            canvas.drawText(label, pad + 28f, ty, rowLabelPaint)
            canvas.drawText(value, width - pad - 28f, ty, rowValPaint)
            ty += if (boldBig) 44f else 38f
        }

        drawTotalLine("Items Subtotal", CurrencyFormat.formatCents(summary.billItemsSubtotalCents, currencySymbol))
        if (summary.discountCents > 0) {
            drawTotalLine("Discount", "-${CurrencyFormat.formatCents(summary.discountCents, currencySymbol)}")
        }
        if (summary.taxCents > 0) {
            drawTotalLine("Tax", CurrencyFormat.formatCents(summary.taxCents, currencySymbol))
        }
        if (summary.serviceChargeCents > 0) {
            drawTotalLine("Service Charge", CurrencyFormat.formatCents(summary.serviceChargeCents, currencySymbol))
        }
        if (summary.additionalTipCents > 0) {
            drawTotalLine("Tip (${summary.tipPercent.toInt()}%)", CurrencyFormat.formatCents(summary.additionalTipCents, currencySymbol))
        }
        ty += 8f
        drawTotalLine("Grand Total", CurrencyFormat.formatCents(summary.grandTotalCents, currencySymbol), boldBig = true)

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Created with BillSplit", width / 2f, height - 28f, footerPaint)

        val dir = File(context.cacheDir, "shared_splits").apply { mkdirs() }
        val file = File(dir, "billsplit_summary_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
