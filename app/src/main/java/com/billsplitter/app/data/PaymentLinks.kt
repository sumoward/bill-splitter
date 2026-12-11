package com.billsplitter.app.data

import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.PaymentInfo
import java.net.URLEncoder

object PaymentLinks {
    private val safeHandle = Regex("[A-Za-z0-9][A-Za-z0-9_-]*")

    fun acceptsHandle(handle: String): Boolean = safeHandle.matches(handle)

    fun build(provider: String, info: PaymentInfo, amountCents: Long, title: String): String? {
        val handle = when (provider) {
            "venmo" -> info.venmoHandle
            "paypal" -> info.paypalHandle
            "cashapp" -> info.cashAppHandle
            else -> return null
        }
        if (!acceptsHandle(handle)) return null

        val amount = CurrencyFormat.decimalCents(amountCents)
        return when (provider) {
            "venmo" -> "https://venmo.com/$handle?txn=pay&amount=$amount&note=${URLEncoder.encode(title, "UTF-8")}"
            "paypal" -> "https://paypal.me/$handle/$amount"
            "cashapp" -> "https://cash.app/\$$handle/$amount"
            else -> null
        }
    }
}
