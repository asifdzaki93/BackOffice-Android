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

    /** Rentang awal-akhir bulan berjalan (yyyy-MM-dd). */
    fun currentMonthRange(): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()
        val start = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val end = (today.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return isoFmt.format(start.time) to isoFmt.format(end.time)
    }

    /** Rentang bulan lalu penuh (yyyy-MM-dd). */
    fun lastMonthRange(): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val prev = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
        val start = (prev.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val end = (prev.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return isoFmt.format(start.time) to isoFmt.format(end.time)
    }

    /** Rentang N hari terakhir sampai hari ini (yyyy-MM-dd). */
    fun lastDaysRange(days: Int): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()
        val start = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -(days - 1).coerceAtLeast(0)) }
        return isoFmt.format(start.time) to isoFmt.format(today.time)
    }

    /** Rentang awal tahun berjalan sampai hari ini (yyyy-MM-dd). */
    fun currentYearRange(): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()
        val start = (today.clone() as Calendar).apply {
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return isoFmt.format(start.time) to isoFmt.format(today.time)
    }

    /** Menambah/mengurangi sejumlah hari dari tanggal ISO (default: hari ini perangkat). */
    fun plusDaysIso(baseIso: String = REFERENCE_TODAY_ISO, days: Int): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val cal = Calendar.getInstance()
        val parsed = runCatching { isoFmt.parse(baseIso.trim().take(10)) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.add(Calendar.DAY_OF_YEAR, days)
        return isoFmt.format(cal.time)
    }

    /** Menambah/mengurangi sejumlah bulan dari tanggal ISO (default: hari ini perangkat). */
    fun plusMonthsIso(baseIso: String = REFERENCE_TODAY_ISO, months: Int): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val cal = Calendar.getInstance()
        val parsed = runCatching { isoFmt.parse(baseIso.trim().take(10)) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.add(Calendar.MONTH, months)
        return isoFmt.format(cal.time)
    }

    /** Menormalkan rentang tanggal kustom agar valid dan fromIso <= toIso. */
    fun normalizeCustomRange(fromIso: String, toIso: String): Pair<String, String> {
        val (defaultFrom, defaultTo) = currentMonthRange()
        val cleanFrom = fromIso.trim().take(10).takeIf { isValidIsoDate(it) } ?: defaultFrom
        val cleanTo = toIso.trim().take(10).takeIf { isValidIsoDate(it) } ?: defaultTo
        return if (cleanFrom <= cleanTo) cleanFrom to cleanTo else cleanTo to cleanFrom
    }

    /** Cek kecocokan periode transaksi: Semua, Hari Ini, 7 Hari, Bulan Ini, Kustom. */
    fun matchesPeriod(
        dateIso: String,
        periodFilter: String,
        customFromIso: String = "",
        customToIso: String = ""
    ): Boolean {
        if (periodFilter == "Semua") return true
        if (periodFilter == "Kustom") {
            val (from, to) = normalizeCustomRange(customFromIso, customToIso)
            val clean = dateIso.trim().take(10)
            return isValidIsoDate(clean) && clean >= from && clean <= to
        }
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
    fun dateRangeForPeriod(
        periodFilter: String,
        customFromIso: String = "",
        customToIso: String = ""
    ): Pair<String, String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()
        val todayIso = isoFmt.format(today.time)
        return when (periodFilter) {
            "Hari Ini" -> todayIso to todayIso
            "7 Hari" -> lastDaysRange(7)
            "Bulan Ini" -> currentMonthRange()
            "Kustom" -> normalizeCustomRange(customFromIso, customToIso)
            else -> {
                val yearEnd = (today.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                }
                "2020-01-01" to isoFmt.format(yearEnd.time)
            }
        }
    }

    /** Label ringkas periode aktif untuk KPI/header/drawer. */
    fun periodDisplayLabel(
        periodFilter: String,
        customFromIso: String = "",
        customToIso: String = ""
    ): String {
        if (periodFilter != "Kustom") return periodFilter
        val (from, to) = normalizeCustomRange(customFromIso, customToIso)
        return "${formatShortDate(from)}–${formatShortDate(to)}"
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
