package com.example.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Helper perbandingan tanggal ISO (yyyy-MM-dd) yang aman untuk minSdk 24
 * tanpa ketergantungan java.time.
 */
object FilterDateUtils {
    const val REFERENCE_TODAY_ISO = "2026-12-20"

    private fun parseDayEpoch(iso: String): Long? {
        if (iso.isBlank()) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = sdf.parse(iso.take(10)) ?: return null
            val cal = Calendar.getInstance().apply {
                time = date
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis / 86_400_000L
        } catch (_: Exception) {
            null
        }
    }

    /** Selisih hari dari hari ini referensi (positif = masa depan, negatif = lewat). */
    fun daysFromToday(iso: String): Long? {
        val today = parseDayEpoch(REFERENCE_TODAY_ISO) ?: return null
        val target = parseDayEpoch(iso) ?: return null
        return target - today
    }

    /** Cek kecocokan periode transaksi: Semua, Hari Ini, 7 Hari, Bulan Ini. */
    fun matchesPeriod(dateIso: String, periodFilter: String): Boolean {
        if (periodFilter == "Semua") return true
        val diff = daysFromToday(dateIso) ?: return false
        return when (periodFilter) {
            "Hari Ini" -> diff == 0L
            "7 Hari" -> diff in -6L..0L
            "Bulan Ini" -> dateIso.startsWith(REFERENCE_TODAY_ISO.take(7))
            else -> true
        }
    }

    /** Cek apakah string tanggal valid berformat YYYY-MM-DD. */
    fun isValidIsoDate(iso: String): Boolean {
        val clean = iso.trim()
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return false
        return parseDayEpoch(clean) != null
    }

    /** Format ringkas yyyy-MM-dd menjadi dd/MM/yyyy atau kembalikan aslinya jika tidak valid. */
    fun formatShortDate(iso: String): String {
        val clean = iso.trim().take(10)
        val parts = clean.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
    }
}
