package com.example.ui

import java.text.NumberFormat
import java.util.Locale

object FormatUtils {
    private val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun formatRupiah(amount: Long): String {
        val nf = NumberFormat.getCurrencyInstance(idLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return nf.format(amount)
    }

    fun formatRupiahCompact(amount: Long): String {
        val absAmount = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absAmount >= 1_000_000_000L -> {
                val m = absAmount / 1_000_000_000.0
                String.format(idLocale, "%sRp %.2f M", sign, m)
            }
            absAmount >= 1_000_000L -> {
                val jt = absAmount / 1_000_000.0
                String.format(idLocale, "%sRp %.1f Jt", sign, jt)
            }
            else -> formatRupiah(amount)
        }
    }

    fun formatNumber(value: Int): String {
        return NumberFormat.getIntegerInstance(idLocale).format(value)
    }
}
