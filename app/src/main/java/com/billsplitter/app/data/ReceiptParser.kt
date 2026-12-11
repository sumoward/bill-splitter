package com.billsplitter.app.data

import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.OcrLineBox
import com.billsplitter.app.model.ParsedReceipt
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure-Kotlin receipt parser designed to work with both ML Kit OCR bounding boxes
 * and plain text receipts. Pairs left-side item labels with right-side prices,
 * detects service charge / gratuity lines, and filters summary/footer lines.
 */
object ReceiptParser {

    // Matches trailing monetary values like $12.50, £12.50, €12,50, 12.50
    private val trailingPriceRegex = Regex(
        """(?:[$£€]\s*)?(-?\d{1,4}[.,]\d{2})\s*[A-Za-z*]?\s*$"""
    )

    // Matches leading quantities such as "2x ", "2 x ", "2 "
    private val leadingQtyRegex = Regex("""^(\d{1,2})\s*[xX×]?\s+(.+)$""")

    // Matches percentage hints like "(12.5%)" or "15%"
    private val percentRegex = Regex("""(\d{1,2}(?:\.\d{1,2})?)\s*%""")

    private val serviceChargeKeywords = listOf(
        "service charge",
        "service chg",
        "svc chg",
        "svc charge",
        "auto gratuity",
        "auto-gratuity",
        "gratuity",
        "optional service",
        "tip included",
        "service fee",
        "discretionary service"
    )

    private val taxKeywords = listOf(
        "sales tax",
        "tax",
        "vat",
        "gst",
        "hst"
    )

    private val subtotalKeywords = listOf(
        "subtotal",
        "sub-total",
        "sub total",
        "food total",
        "net total"
    )

    private val totalKeywords = listOf(
        "grand total",
        "total due",
        "balance due",
        "amount due",
        "total"
    )

    private val discountKeywords = listOf(
        "discount",
        "coupon",
        "promo",
        "happy hour",
        "voucher",
        "comped",
        "% off",
        " off"
    )

    private val ignoreLineKeywords = listOf(
        "visa",
        "mastercard",
        "amex",
        "card",
        "cash",
        "change",
        "tendered",
        "paid",
        "approved",
        "auth code",
        "receipt",
        "thank you",
        "table",
        "server",
        "guest",
        "check #",
        "order #",
        "invoice",
        "tip line",
        "suggested tip"
    )

    /**
     * Groups ML Kit OCR bounding boxes that sit on the same horizontal row of the receipt,
     * sorts them left-to-right, and parses the reconstructed rows.
     */
    fun parseOcrBoxes(boxes: List<OcrLineBox>, imageHeight: Float): ParsedReceipt {
        if (boxes.isEmpty()) return ParsedReceipt(items = emptyList())

        val sortedByY = boxes.sortedBy { (it.top + it.bottom) / 2f }
        val rows = mutableListOf<MutableList<OcrLineBox>>()

        for (box in sortedByY) {
            val boxCenterY = (box.top + box.bottom) / 2f
            val boxHeight = (box.bottom - box.top).coerceAtLeast(12f)
            val tolerance = maxOf(boxHeight * 0.6f, imageHeight * 0.012f)

            val matchingRow = rows.lastOrNull { row ->
                val rowCenterY = row.map { (it.top + it.bottom) / 2f }.average().toFloat()
                abs(boxCenterY - rowCenterY) <= tolerance
            }

            if (matchingRow != null) {
                matchingRow.add(box)
            } else {
                rows.add(mutableListOf(box))
            }
        }

        val reconstructedLines = mutableListOf<String>()
        val positions = mutableListOf<Pair<Float, Float>?>()

        for (row in rows) {
            val ordered = row.sortedBy { it.left }
            val joined = ordered.joinToString(" ") { it.text.trim() }.trim()
            if (joined.isNotEmpty()) {
                reconstructedLines.add(joined)
                if (imageHeight > 0f) {
                    val top = (ordered.minOf { it.top } / imageHeight).coerceIn(0f, 1f)
                    val bottom = (ordered.maxOf { it.bottom } / imageHeight).coerceIn(0f, 1f)
                    positions.add(top to bottom)
                } else {
                    positions.add(null)
                }
            }
        }

        return parseLines(reconstructedLines, positions)
    }

    fun parseRawText(rawText: String): ParsedReceipt {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return parseLines(lines)
    }

    fun parseLines(
        lines: List<String>,
        linePositions: List<Pair<Float, Float>?> = emptyList()
    ): ParsedReceipt {
        val items = mutableListOf<BillItem>()
        var serviceChargeCents: Int? = null
        var serviceChargePercent: Double? = null
        var taxCents: Int? = null
        var discountCents: Int? = null
        var subtotalCents: Int? = null
        var totalCents: Int? = null
        var detectedCurrency: String? = null
        var detectedMerchant: String? = null

        lines.forEachIndexed { index, rawLine ->
            val cleanedLine = rawLine.replace(Regex("""\s+"""), " ").trim()
            if (detectedCurrency == null) {
                detectedCurrency = when {
                    cleanedLine.contains("£") -> "£"
                    cleanedLine.contains("€") -> "€"
                    cleanedLine.contains("¥") -> "¥"
                    cleanedLine.contains("$") -> "$"
                    else -> null
                }
            }

            val priceMatch = trailingPriceRegex.find(cleanedLine)
            if (priceMatch == null) {
                if (detectedMerchant == null && index <= 2 && cleanedLine.length in 3..45 && cleanedLine.any { it.isLetter() }) {
                    val lower = cleanedLine.lowercase()
                    if (ignoreLineKeywords.none { lower.contains(it) }) {
                        detectedMerchant = cleanedLine
                    }
                }
                return@forEachIndexed
            }

            val priceString = priceMatch.groupValues[1].replace(',', '.')
            val rawPriceCents = ((priceString.toDoubleOrNull() ?: return@forEachIndexed) * 100.0).roundToInt()
            val priceCents = if (cleanedLine.substring(0, priceMatch.range.first).trimEnd().endsWith("-") && rawPriceCents > 0) {
                -rawPriceCents
            } else {
                rawPriceCents
            }

            val labelPart = cleanedLine
                .substring(0, priceMatch.range.first)
                .trim()
                .trimEnd('.', '-', ':', ' ')

            val lowerLabel = labelPart.lowercase()

            when {
                // 0. Detect Discount / Promo / Coupon lines (or negative price lines)
                priceCents < 0 || discountKeywords.any { lowerLabel.contains(it) } -> {
                    val absDiscount = abs(priceCents)
                    if (absDiscount > 0) {
                        discountCents = (discountCents ?: 0) + absDiscount
                    }
                }

                // 1. Detect Service Charge / Gratuity first
                serviceChargeKeywords.any { lowerLabel.contains(it) } ||
                    (lowerLabel.contains("service") && (lowerLabel.contains("%") || lowerLabel.contains("chg") || lowerLabel.contains("tip"))) -> {
                    if (priceCents > 0) {
                        serviceChargeCents = (serviceChargeCents ?: 0) + priceCents
                        percentRegex.find(cleanedLine)?.groupValues?.get(1)?.toDoubleOrNull()?.let {
                            serviceChargePercent = it
                        }
                    }
                }

                // 2. Detect explicit Tip already charged on the bill (not a blank tip line)
                (lowerLabel == "tip" || lowerLabel.startsWith("tip ") || lowerLabel.contains("added tip")) &&
                    !lowerLabel.contains("suggested") -> {
                    if (priceCents > 0) {
                        serviceChargeCents = (serviceChargeCents ?: 0) + priceCents
                    }
                }

                // 3. Subtotal
                subtotalKeywords.any { lowerLabel.contains(it) } -> {
                    if (priceCents > 0) subtotalCents = priceCents
                }

                // 4. Tax / VAT
                taxKeywords.any { word ->
                    lowerLabel == word || lowerLabel.startsWith("$word ") || lowerLabel.endsWith(" $word") || lowerLabel.contains("$word(")
                } -> {
                    if (priceCents > 0) taxCents = (taxCents ?: 0) + priceCents
                }

                // 5. Grand Total
                totalKeywords.any { lowerLabel == it || lowerLabel.startsWith("$it ") || lowerLabel.endsWith(" $it") } -> {
                    if (priceCents > 0) totalCents = priceCents
                }

                // 6. Payment/footer noise
                ignoreLineKeywords.any { lowerLabel.contains(it) } -> {
                    // Skip non-item metadata
                }

                // 7. Actual bill item
                priceCents > 0 && labelPart.length >= 2 && labelPart.any { it.isLetter() } -> {
                    val qtyMatch = leadingQtyRegex.find(labelPart)
                    val (qty, itemName) = if (qtyMatch != null) {
                        val parsedQty = qtyMatch.groupValues[1].toIntOrNull() ?: 1
                        val parsedName = qtyMatch.groupValues[2].trim()
                        if (parsedQty in 1..20 && parsedName.any { it.isLetter() }) {
                            parsedQty to parsedName
                        } else {
                            1 to labelPart
                        }
                    } else {
                        1 to labelPart
                    }

                    val pos = linePositions.getOrNull(index)
                    items.add(
                        BillItem(
                            name = itemName,
                            priceCents = priceCents,
                            quantity = qty,
                            rawLine = cleanedLine,
                            normalizedTop = pos?.first,
                            normalizedBottom = pos?.second
                        )
                    )
                }
            }
        }

        // If percentage wasn't printed on the service charge line, infer it from subtotal/items
        if (serviceChargeCents != null && serviceChargePercent == null) {
            val base = subtotalCents?.toLong() ?: items.sumOf { it.priceCents.toLong() }
            if (base > 0) {
                serviceChargePercent = ((serviceChargeCents!! * 1000.0) / base).roundToInt() / 10.0
            }
        }

        return ParsedReceipt(
            items = items,
            detectedServiceChargeCents = serviceChargeCents,
            detectedServiceChargePercent = serviceChargePercent,
            detectedTaxCents = taxCents,
            detectedDiscountCents = discountCents,
            detectedSubtotalCents = subtotalCents,
            detectedTotalCents = totalCents,
            detectedCurrencySymbol = detectedCurrency,
            detectedMerchantName = detectedMerchant,
            rawText = lines.joinToString("\n")
        )
    }
}
