package com.billsplitter.app.data

import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.PaymentInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyAndPaymentTest {
    @Test
    fun `parses decimal money without binary rounding or saturation`() {
        assertEquals(101, CurrencyFormat.parseCents("1.005"))
        assertEquals(5, CurrencyFormat.parseCents(",05"))
        assertEquals(Int.MAX_VALUE, CurrencyFormat.parseCents("21474836.47"))
        listOf("21474836.48", "NaN", "Infinity", "1e4", "-2", "1,234.50").forEach {
            assertNull(it, CurrencyFormat.parseCents(it))
        }
    }

    @Test
    fun `builds payment links with a fixed decimal format and encoded notes`() {
        val info = PaymentInfo(venmoHandle = "bill-split", paypalHandle = "billsplit", cashAppHandle = "Split")
        assertEquals(
            "https://venmo.com/bill-split?txn=pay&amount=10.01&note=Lunch+%26+drinks",
            PaymentLinks.build("venmo", info, 1001, "Lunch & drinks")
        )
        assertEquals("https://paypal.me/billsplit/0.05", PaymentLinks.build("paypal", info, 5, "Lunch"))
        assertEquals("https://cash.app/\$Split/2.00", PaymentLinks.build("cashapp", info, 200, "Lunch"))
    }

    @Test
    fun `rejects handles that could alter the payment URL structure`() {
        listOf("../someone", "alice?amount=1", "alice#fragment", "alice%2Fbob", "alice/bob", "").forEach {
            assertNull(it, PaymentLinks.build("venmo", PaymentInfo(venmoHandle = it), 100, "Lunch"))
        }
    }
}
