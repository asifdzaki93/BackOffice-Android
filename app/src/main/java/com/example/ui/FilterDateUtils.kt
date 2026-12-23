package com.example.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Helper perbandingan tanggal ISO (yyyy-MM-dd) yang aman untuk minSdk 24
 * tanpa ketergantungan java.time.
 */
object FilterDateUtils {
    val REFERENCE_TODAY_ISO: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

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

    /**
     * Menghasilkan rentang tanggal inklusif (fromIso, toIso) untuk endpoint server
     * seperti GET /api/purchasing/receipts?status=all&from=...&to=...
     * Untuk "Semua", memakai from=2020-01-01 agar seluruh PO pending historis ikut terhitung.
     */
    fun dateRangeForPeriod(periodFilter: String): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()
        val todayIso = isoFmt.format(today.time)
        return when (periodFilter) {
            "Hari Ini" -> todayIso to todayIso
            "7 Hari" -> {
                val start = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
                isoFmt.format(start.time) to todayIso
            }
            "Bulan Ini" -> {
                val start = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val end = (today.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                isoFmt.format(start.time) to isoFmt.format(end.time)
            }
            else -> {
                val yearEnd = (today.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                }
                "2020-01-01" to isoFmt.format(yearEnd.time)
            }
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
