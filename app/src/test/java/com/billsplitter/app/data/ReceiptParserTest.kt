package com.billsplitter.app.data

import com.billsplitter.app.model.OcrLineBox
import com.billsplitter.app.model.SampleReceipts
import com.billsplitter.app.ui.BillUiState
import com.billsplitter.app.ui.withParsedReceipt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    @Test
    fun `demo applies its group before calculating the new receipt while imports keep their group`() {
        val demo = SampleReceipts.all.first()
        val parsed = ReceiptParser.parseRawText(demo.rawText)
        val existing = BillUiState(isScanning = true, paidPersonIds = setOf("brian"))

        val loaded = existing.withParsedReceipt(parsed, null, demo.title, demo.suggestedGroupMode)
        assertEquals(demo.suggestedGroupMode, loaded.groupMode)
        assertEquals(4, loaded.summary.personBreakdowns.size)
        assertEquals(14245L, loaded.summary.grandTotalCents)
        assertEquals(emptySet<String>(), loaded.paidPersonIds)
        assertFalse(loaded.isScanning)

        val imported = existing.withParsedReceipt(parsed, null, "Imported Bill")
        assertEquals(existing.activePersonIds, imported.activePersonIds)
        assertEquals(2, imported.summary.personBreakdowns.size)
        assertEquals(loaded.summary.grandTotalCents, imported.summary.grandTotalCents)
    }

    @Test
    fun `parses casual dinner bill without service charge`() {
        val parsed = ReceiptParser.parseRawText(SampleReceipts.casualDinnerRaw)

        assertEquals(10, parsed.items.size)
        assertEquals("Margherita Flatbread", parsed.items.first().name)
        assertEquals(1450, parsed.items.first().priceCents)
        assertEquals("Tiramisu", parsed.items.last().name)
        assertEquals(850, parsed.items.last().priceCents)
        assertFalse(parsed.hasServiceCharge)
        assertNull(parsed.detectedServiceChargeCents)
        assertEquals(12950, parsed.detectedSubtotalCents)
        assertEquals(12950, parsed.detectedTotalCents)
    }

    @Test
    fun `detects service charge and excludes it from food items`() {
        val parsed = ReceiptParser.parseRawText(SampleReceipts.withServiceChargeRaw)

        assertEquals(6, parsed.items.size)
        assertTrue(parsed.hasServiceCharge)
        assertEquals(1375, parsed.detectedServiceChargeCents)
        assertEquals(12.5, parsed.detectedServiceChargePercent ?: 0.0, 0.01)

        val negroni = parsed.items.first { it.name == "Negroni" }
        assertEquals(2, negroni.quantity)
        assertEquals(2400, negroni.priceCents)
    }

    @Test
    fun `pairs left-aligned names with right-aligned prices from OCR boxes`() {
        val boxes = listOf(
            OcrLineBox(text = "Fish & Chips", left = 40f, top = 200f, right = 320f, bottom = 240f),
            OcrLineBox(text = "$18.50", left = 720f, top = 204f, right = 880f, bottom = 242f),
            OcrLineBox(text = "Sparkling Water", left = 42f, top = 270f, right = 350f, bottom = 310f),
            OcrLineBox(text = "$4.00", left = 740f, top = 268f, right = 880f, bottom = 308f),
            OcrLineBox(text = "Optional Service 12%", left = 40f, top = 360f, right = 420f, bottom = 400f),
            OcrLineBox(text = "$2.70", left = 740f, top = 362f, right = 880f, bottom = 400f)
        )

        val parsed = ReceiptParser.parseOcrBoxes(boxes, imageHeight = 1200f)

        assertEquals(2, parsed.items.size)
        assertEquals("Fish & Chips", parsed.items[0].name)
        assertEquals(1850, parsed.items[0].priceCents)
        assertEquals("Sparkling Water", parsed.items[1].name)
        assertEquals(400, parsed.items[1].priceCents)
        assertEquals(270, parsed.detectedServiceChargeCents)
    }

    @Test
    fun `parses all built-in demo bills accurately including tax and auto-gratuity`() {
        assertEquals(6, SampleReceipts.all.size)

        val brunch = ReceiptParser.parseRawText(SampleReceipts.brunchTwoRaw)
        assertEquals(5, brunch.items.size)
        assertEquals(424, brunch.detectedTaxCents)
        assertFalse(brunch.hasServiceCharge)

        val sushi = ReceiptParser.parseRawText(SampleReceipts.sushiNightRaw)
        assertEquals(8, sushi.items.size)
        assertEquals(969, sushi.detectedTaxCents)
        assertFalse(sushi.hasServiceCharge)

        val tapas = ReceiptParser.parseRawText(SampleReceipts.tapasGroupRaw)
        assertEquals(8, tapas.items.size)
        assertEquals(1096, tapas.detectedTaxCents)
        assertTrue(tapas.hasServiceCharge)
        assertEquals(2466, tapas.detectedServiceChargeCents)
        assertEquals(18.0, tapas.detectedServiceChargePercent ?: 0.0, 0.01)

        val pizza = ReceiptParser.parseRawText(SampleReceipts.pizzaPubRaw)
        assertEquals(7, pizza.items.size)
        assertFalse(pizza.hasServiceCharge)
        assertEquals(11500, pizza.detectedSubtotalCents)
    }

    @Test
    fun `detects currency symbol, merchant name, and discount without false positives on coffee`() {
        val raw = """
            SOHO BRASSERIE LONDON
            Flat White Coffee          £4.20
            2x Fish & Chips            £34.00
            Happy Hour Discount       -£6.00
            VAT                        £3.22
            Total                      £35.42
        """.trimIndent()

        val parsed = ReceiptParser.parseRawText(raw)

        assertEquals("SOHO BRASSERIE LONDON", parsed.detectedMerchantName)
        assertEquals("£", parsed.detectedCurrencySymbol)
        assertEquals(2, parsed.items.size)
        assertEquals("Flat White Coffee", parsed.items[0].name)
        assertEquals(420, parsed.items[0].priceCents)
        assertEquals(600, parsed.detectedDiscountCents)
        assertEquals(322, parsed.detectedTaxCents)
        assertEquals(3542, parsed.detectedTotalCents)
    }
}
