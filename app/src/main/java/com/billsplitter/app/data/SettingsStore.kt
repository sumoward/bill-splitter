package com.billsplitter.app.data

import android.content.Context
import com.billsplitter.app.model.PaymentInfo
import com.billsplitter.app.model.ThemeMode

/**
 * Persists user preferences: selected currency symbol, dark/light/auto theme, and payment handles.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCurrencySymbol(): String = prefs.getString(KEY_CURRENCY, "$") ?: "$"

    fun saveCurrencySymbol(symbol: String) {
        prefs.edit().putString(KEY_CURRENCY, symbol).apply()
    }

    fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun loadPaymentInfo(): PaymentInfo = PaymentInfo(
        venmoHandle = prefs.getString(KEY_VENMO, "") ?: "",
        paypalHandle = prefs.getString(KEY_PAYPAL, "") ?: "",
        cashAppHandle = prefs.getString(KEY_CASHAPP, "") ?: "",
        bankNote = prefs.getString(KEY_BANK_NOTE, "") ?: ""
    )

    fun savePaymentInfo(info: PaymentInfo) {
        val normalized = normalizePaymentInfo(info)
        prefs.edit()
            .putString(KEY_VENMO, normalized.venmoHandle)
            .putString(KEY_PAYPAL, normalized.paypalHandle)
            .putString(KEY_CASHAPP, normalized.cashAppHandle)
            .putString(KEY_BANK_NOTE, normalized.bankNote)
            .apply()
    }

    fun normalizePaymentInfo(info: PaymentInfo): PaymentInfo = PaymentInfo(
        venmoHandle = info.venmoHandle.trim().removePrefix("@"),
        paypalHandle = info.paypalHandle.trim().removePrefix("@"),
        cashAppHandle = info.cashAppHandle.trim().removePrefix("$"),
        bankNote = info.bankNote.trim()
    )

    companion object {
        private const val PREFS_NAME = "billsplitter_settings_v1"
        private const val KEY_CURRENCY = "currency_symbol"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_VENMO = "pay_venmo"
        private const val KEY_PAYPAL = "pay_paypal"
        private const val KEY_CASHAPP = "pay_cashapp"
        private const val KEY_BANK_NOTE = "pay_bank_note"
    }
}
