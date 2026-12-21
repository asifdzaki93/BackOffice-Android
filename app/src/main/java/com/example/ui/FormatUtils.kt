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
        return if (amount >= 1_000_000L) {
            val jt = amount / 1_000_000.0
            String.format(idLocale, "Rp %.1f Jt", jt)
        } else {
            formatRupiah(amount)
        }
    }
}
