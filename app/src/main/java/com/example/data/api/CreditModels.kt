package com.example.data.api

/**
 * Rincian kredit & pembayaran awal dari `GET /api/pos/sales/{notrans}`
 * (objek `creditSummary` dan alias camelCase di `header`, commit `7e46cea`).
 */
data class SaleCreditSummary(
    val piutangLalu: Long = 0L,
    val kreditPokok: Long = 0L,
    val jenisJatuhTempo: String = "",
    val tglJatuhTempo: String = "",
    val biayaAdminPersen: Double = 0.0,
    val biayaAdminNilai: Long = 0L,
    val totalKredit: Long = 0L,
    val jmlCicilan: Int = 0,
    val cicilanTerbayar: Int = 0,
    val sudahDibayar: Long = 0L,
    val sisaPiutang: Long = 0L,
    val nilaiTunai: Long = 0L,
    val nilaiKartu: Long = 0L,
    val jenisKartu: String = "",
    val adminKartuPersen: Double = 0.0,
    val adminKartuNilai: Long = 0L,
    val nilaiVoucher: Long = 0L,
    val kodeVoucher: String = "",
    val nilaiPoin: Long = 0L,
    val poinTukar: Int = 0
) {
    val hasCreditInfo: Boolean
        get() = piutangLalu > 0L || kreditPokok > 0L || biayaAdminNilai > 0L ||
            biayaAdminPersen > 0.0 || totalKredit > 0L || jenisJatuhTempo.isNotBlank() ||
            jmlCicilan > 0

    val hasInitialPaymentBreakdown: Boolean
        get() = nilaiTunai > 0L || nilaiKartu > 0L || nilaiVoucher > 0L || nilaiPoin > 0L
}

/**
 * Baris jadwal & riwayat cicilan per termin dari `GET /api/pos/sales/{notrans}` (`installments[]`).
 */
data class InstallmentScheduleRow(
    val id: String,
    val notrans: String,
    val setoranKe: Int,
    val tglJatuhTempo: String = "",
    val tglBayar: String = "",
    val jmlTagihan: Long = 0L,
    val jmlBayar: Long = 0L,
    val sisa: Long = 0L,
    val potongan: Long = 0L,
    val denda: Long = 0L,
    val caraBayar: String = "",
    val status: String = "Belum Bayar", // Lunas, Sebagian, Jatuh Tempo, Belum Bayar
    val isOverdue: Boolean = false,
    val keterangan: String = ""
) {
    val isPaid: Boolean
        get() = status.equals("Lunas", ignoreCase = true) || (jmlTagihan > 0L && sisa <= 0L)

    val isPartial: Boolean
        get() = status.equals("Sebagian", ignoreCase = true) || (!isPaid && (jmlBayar > 0L || potongan > 0L))

    val effectiveRemaining: Long
        get() = if (isPaid) 0L else sisa.takeIf { it > 0L } ?: (jmlTagihan - jmlBayar - potongan).coerceAtLeast(0L)
}

/**
 * Metadata progres termin pada daftar `GET /api/pos/receivables`.
 */
data class ReceivableCreditMeta(
    val notrans: String,
    val jmlCicilan: Int = 0,
    val cicilanTerbayar: Int = 0,
    val totalKredit: Long = 0L,
    val biayaAdminPersen: Double = 0.0,
    val biayaAdminNilai: Long = 0L,
    val jenisJatuhTempo: String = "",
    val nextDueDate: String = "",
    val nextInstallmentAmount: Long = 0L,
    val nextSetoranKe: Int = 0,
    val isOverdue: Boolean = false
)

/**
 * Respons `POST /api/pos/receivables/{notrans}/pay` (commit `7e46cea`).
 */
data class InstallmentPayResponse(
    val notrans: String = "",
    val setoranKe: Int = 1,
    val terminLunas: Boolean = false,
    val lunas: Boolean = false,
    val jmlTerbayar: Long = 0L,
    val sisaTermin: Long = 0L,
    val sisaPiutang: Long = 0L,
    val tglBayar: String = "",
    val caraBayar: String = ""
) {
    companion object {
        fun parse(rawJson: String?): InstallmentPayResponse? {
            if (rawJson.isNullOrBlank()) return null
            val node = FlexibleJson.extractObject(rawJson, "data") ?: return null
            if (!node.hasAny("terminLunas", "lunas", "sisaTermin", "sisaPiutang", "jmlTerbayar")) {
                return null
            }
            return InstallmentPayResponse(
                notrans = node.str("notrans", "noTrans", default = ""),
                setoranKe = node.int("setoranKe", default = 1).coerceAtLeast(1),
                terminLunas = node.bool("terminLunas", default = false),
                lunas = node.bool("lunas", default = false),
                jmlTerbayar = node.lng("jmlTerbayar", "jmlBayar", default = 0L).coerceAtLeast(0L),
                sisaTermin = node.lng("sisaTermin", "sisa", default = 0L).coerceAtLeast(0L),
                sisaPiutang = node.lng("sisaPiutang", "sisaKredit", default = 0L).coerceAtLeast(0L),
                tglBayar = node.isoDate("tglBayar", default = ""),
                caraBayar = node.str("caraBayar", default = "")
            )
        }
    }
}

enum class ReceivablePaymentMode {
    TERMIN,
    PARTIAL,
    ALL_TERMINS
}

object ReceivablePaymentRules {
    /**
     * Memvalidasi pembayaran satu termin (atau nota tanpa jadwal cicilan).
     * Mengembalikan pesan error Bahasa Indonesia jika tidak valid, atau `null` jika valid.
     */
    fun validateSingleTermin(
        amount: Long,
        potongan: Long,
        maxAllowed: Long,
        label: String,
        requirePartialOnly: Boolean = false
    ): String? {
        val principal = amount + potongan
        if (maxAllowed <= 0L) {
            return "Tagihan $label sudah lunas (sisa Rp0)."
        }
        if (principal <= 0L) {
            return "Nominal bayar atau potongan harus lebih dari Rp0."
        }
        if (principal > maxAllowed) {
            return "Total bayar + potongan melebihi sisa $label (maks. Rp${formatIdNumber(maxAllowed)})."
        }
        if (requirePartialOnly && principal == maxAllowed) {
            return "Nominal sama dengan penuh $label. Pilih mode 'Bayar Penuh' agar sesuai."
        }
        return null
    }

    /**
     * Memvalidasi pelunasan seluruh termin tersisa via `batch-pay`.
     */
    fun validateAllTermins(
        unpaidRows: List<InstallmentScheduleRow>,
        potongan: Long
    ): String? {
        if (unpaidRows.isEmpty()) {
            return "Tidak ada termin tersisa yang perlu dilunasi."
        }
        val totalRemaining = unpaidRows.sumOf { it.effectiveRemaining }
        if (totalRemaining <= 0L) {
            return "Semua termin sudah lunas."
        }
        if (potongan < 0L) {
            return "Potongan tidak boleh bernilai negatif."
        }
        if (potongan > totalRemaining) {
            return "Potongan tidak boleh melebihi total sisa termin (maks. Rp${formatIdNumber(totalRemaining)})."
        }
        return null
    }

    /**
     * Menyusun item `BatchPayItem` per termin secara presisi agar setiap termin
     * hanya dibayar sebesar sisa tagihannya sendiri (anti kelebihan bayar).
     */
    fun buildBatchPayItems(
        notrans: String,
        unpaidRows: List<InstallmentScheduleRow>,
        method: String,
        dateIso: String,
        kodeBank: String?,
        noRef: String?,
        notes: String,
        potongan: Long = 0L,
        denda: Long = 0L
    ): List<BatchPayItem> {
        val ordered = unpaidRows
            .filter { !it.isPaid && it.effectiveRemaining > 0L }
            .sortedWith(compareBy<InstallmentScheduleRow> { it.setoranKe }.thenBy { it.tglJatuhTempo })
        if (ordered.isEmpty()) return emptyList()

        var remainingDiscount = potongan.coerceAtLeast(0L)
        val discountBySetoran = mutableMapOf<Int, Long>()
        // Alokasikan potongan dari termin paling akhir agar termin awal tertutup bersih terlebih dahulu.
        for (row in ordered.asReversed()) {
            if (remainingDiscount <= 0L) break
            val applied = remainingDiscount.coerceAtMost(row.effectiveRemaining)
            discountBySetoran[row.setoranKe] = applied
            remainingDiscount -= applied
        }

        val lastIndex = ordered.lastIndex
        val cleanBank = kodeBank?.trim()?.takeIf { it.isNotEmpty() }
        val cleanRef = noRef?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNotes = notes.trim()
        val isoPayDate = FlexibleJson.normalizeIsoDate(dateIso).ifBlank { dateIso.trim() }

        return ordered.mapIndexed { idx, row ->
            val rowPotongan = discountBySetoran[row.setoranKe] ?: 0L
            val rowPay = (row.effectiveRemaining - rowPotongan).coerceAtLeast(0L)
            val rowDenda = if (idx == lastIndex) denda.coerceAtLeast(0L) else 0L
            BatchPayItem(
                notrans = notrans,
                setoranKe = row.setoranKe.coerceAtLeast(1),
                jmlBayar = rowPay.toDouble(),
                potongan = rowPotongan.toDouble(),
                denda = rowDenda.toDouble(),
                caraBayar = method.trim().takeIf { it.isNotEmpty() },
                tglBayar = isoPayDate.takeIf { it.isNotEmpty() },
                kodeBank = cleanBank,
                noRef = cleanRef,
                keterangan = cleanNotes
            )
        }
    }

    /**
     * Menghapus tag `[Transfer]` / `[Tunai]` yang sudah tampil di kolom `caraBayar`
     * agar tampilan keterangan pada kartu termin tidak ganda.
     */
    fun cleanRedundantMethodNote(rawNotes: String, caraBayar: String): String {
        val trimmed = rawNotes.trim()
        if (trimmed.isEmpty()) return ""
        val method = caraBayar.trim()
        if (method.isEmpty()) return trimmed
        return trimmed
            .replace(Regex("""\[${Regex.escape(method)}\]\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimStart('•', '-', ' ')
            .trim()
    }

    private fun formatIdNumber(value: Long): String {
        val s = value.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append('.')
            sb.append(s[i])
            count++
        }
        return sb.reverse().toString()
    }
}

