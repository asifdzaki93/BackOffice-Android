package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "items")
data class MasterItemEntity(
    @PrimaryKey val id: String,
    val sku: String,
    val factoryBarcode: String = "",
    val name: String,
    val alias: String = "",
    val unit: String = "",
    val itemType: String = "Barang", // Barang, BHP, Barang Gabungan, Jasa
    val category: String, // Divisi
    val groupName: String = "", // Kelompok
    val rack: String = "",
    val supplier: String = "",
    val price: Long,
    val cost: Long,
    val stock: Int,
    val minStock: Int = 0,
    val maxStock: Int = 0,
    val stockOpname: Int = 0,
    val reorderQty: Int = 0,
    val margin1: Double = 0.0,
    val priceLevel1: Long = 0L,
    val margin2: Double = 0.0,
    val priceLevel2: Long = 0L,
    val margin3: Double = 0.0,
    val priceLevel3: Long = 0L,
    val tier1Min: Int = 0,
    val tier1Max: Int = 0,
    val tier1Price: Long = 0L,
    val tier2Min: Int = 0,
    val tier2Max: Int = 0,
    val tier2Price: Long = 0L,
    val tier3Min: Int = 0,
    val tier3Max: Int = 0,
    val tier3Price: Long = 0L,
    val isConsignment: Boolean = false,
    val isActive: Boolean = true,
    val promoQtyNote: String = ""
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String,
    val cardBarcode: String = "",
    val name: String,
    val address: String = "",
    val city: String = "",
    val email: String = "",
    val phone: String,
    val whatsapp: String = "",
    val tier: String, // Level 1 .. Level 5
    val points: Int = 0,
    val creditLimit: Long = 0L,
    val balance: Long = 0L, // Piutang
    val joinDate: String = "",
    val expiryDate: String = "",
    val birthDate: String = "",
    val isActive: Boolean = true,
    val discountEnabled: Boolean = true,
    val pointsEnabled: Boolean = false
)

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val id: String,
    val name: String,
    val address: String = "",
    val city: String = "",
    val contact: String, // No. Telepon
    val whatsapp: String = "",
    val email: String = "",
    val terms: String,
    val establishedDate: String = "",
    val creditLimit: Long = 0L,
    val debt: Long = 0L, // Sisa hutang
    val isActive: Boolean = true
)

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String, // Jabatan
    val shift: String,
    val address: String = "",
    val city: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val birthDate: String = "",
    val isActive: Boolean = true,
    val commissionEnabled: Boolean = false,
    val commissionBasis: String = "Per Faktur Jual", // Per Faktur Jual / Per Item Barang
    val commissionPct: Double = 0.0
)

data class TransactionLineItem(
    val qty: Int,
    val name: String,
    val unitPrice: Long? = null,
    val lineTotal: Long? = null
) {
    val displayText: String
        get() = "${qty}x $name"

    val resolvedUnitPrice: Long?
        get() = when {
            unitPrice != null && unitPrice > 0L -> unitPrice
            lineTotal != null && lineTotal > 0L && qty > 0 -> lineTotal / qty
            else -> null
        }

    val resolvedLineTotal: Long?
        get() = when {
            lineTotal != null && lineTotal > 0L -> lineTotal
            unitPrice != null && unitPrice > 0L && qty > 0 -> unitPrice * qty
            else -> null
        }

    companion object {
        const val PRICE_SEP = "@@"

        fun encode(
            qty: Int,
            name: String,
            unitPrice: Long? = null,
            lineTotal: Long? = null
        ): String {
            val cleanName = name.replace("||", " ").replace(PRICE_SEP, " ").trim()
            val safeQty = qty.coerceAtLeast(1)
            val resolvedUnit = when {
                unitPrice != null && unitPrice > 0L -> unitPrice
                lineTotal != null && lineTotal > 0L -> lineTotal / safeQty
                else -> 0L
            }
            val resolvedTotal = when {
                lineTotal != null && lineTotal > 0L -> lineTotal
                resolvedUnit > 0L -> resolvedUnit * safeQty
                else -> 0L
            }
            return if (resolvedUnit > 0L || resolvedTotal > 0L) {
                "${safeQty}x ${cleanName}${PRICE_SEP}${resolvedUnit}${PRICE_SEP}${resolvedTotal}"
            } else {
                "${safeQty}x $cleanName"
            }
        }

        fun parse(rawEntry: String): TransactionLineItem? {
            val trimmed = rawEntry.trim()
            if (trimmed.isBlank()) return null
            val parts = trimmed.split(PRICE_SEP)
            val head = parts[0].trim()
            val unitPrice = parts.getOrNull(1)?.trim()?.toLongOrNull()?.takeIf { it > 0L }
            val lineTotal = parts.getOrNull(2)?.trim()?.toLongOrNull()?.takeIf { it > 0L }
            val match = Regex("^(\\d+)x\\s+(.+)$", RegexOption.IGNORE_CASE).find(head)
            return if (match != null) {
                val qty = (match.groupValues[1].toIntOrNull() ?: 1).coerceAtLeast(1)
                val name = match.groupValues[2].trim()
                if (name.isBlank()) null
                else TransactionLineItem(qty = qty, name = name, unitPrice = unitPrice, lineTotal = lineTotal)
            } else {
                TransactionLineItem(qty = 1, name = head, unitPrice = unitPrice, lineTotal = lineTotal)
            }
        }

        fun parseAll(summary: String): List<TransactionLineItem> =
            summary.split("||").mapNotNull { parse(it) }

        fun stripPriceDisplay(summary: String): List<String> =
            summary.split("||").mapNotNull { raw ->
                raw.substringBefore(PRICE_SEP).trim().takeIf { it.isNotBlank() }
            }
    }
}

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey val id: String,
    val customer: String,
    val cashier: String = "",
    val method: String,
    val status: String, // Lunas, Belum Lunas, Pending, Batal
    val dateIso: String = "",
    val dueDateIso: String = "",
    val notes: String = "",
    val total: Long,
    val paidAmount: Long = total,
    val discount: Long,
    val tax: Long,
    val itemsSummary: String
) {
    val itemsList: List<String>
        get() = TransactionLineItem.stripPriceDisplay(itemsSummary)

    val lineItems: List<TransactionLineItem>
        get() = TransactionLineItem.parseAll(itemsSummary)

    val remainingBalance: Long
        get() = if (status == "Batal") 0L else (total - paidAmount).coerceAtLeast(0L)

    val isReceivable: Boolean
        get() = status != "Batal" && (remainingBalance > 0L || method.contains("Kredit", true) || method.contains("Tempo", true))
}

@Entity(tableName = "purchase_orders")
data class PurchaseOrderEntity(
    @PrimaryKey val poNumber: String,
    val supplier: String,
    val warehouse: String = "",
    val eta: String,
    val dateIso: String = "",
    val dueDateIso: String = "",
    val paymentMethod: String = "Tempo 14 Hari",
    val notes: String = "",
    val total: Long,
    val paidAmount: Long = 0L,
    val status: String, // Menunggu, Dikirim, Diterima
    val itemsSummary: String = ""
) {
    val itemsList: List<String>
        get() = TransactionLineItem.stripPriceDisplay(itemsSummary)

    val lineItems: List<TransactionLineItem>
        get() = TransactionLineItem.parseAll(itemsSummary)

    val remainingDebt: Long
        get() = if (status == "Diterima") (total - paidAmount).coerceAtLeast(0L) else 0L

    val paymentStatus: String
        get() = when {
            status != "Diterima" -> "Belum GRN"
            remainingDebt <= 0L -> "Lunas"
            paidAmount > 0L -> "Sebagian"
            else -> "Belum Lunas"
        }
}

@Entity(tableName = "transaction_returns")
data class TransactionReturnEntity(
    @PrimaryKey val id: String,
    val returnType: String, // "SALE" | "PURCHASE"
    val refNumber: String,
    val partyName: String, // Pelanggan atau Pemasok
    val dateIso: String,
    val reason: String,
    val itemsSummary: String,
    val total: Long,
    val status: String = "Selesai"
) {
    val itemsList: List<String>
        get() = TransactionLineItem.stripPriceDisplay(itemsSummary)

    val lineItems: List<TransactionLineItem>
        get() = TransactionLineItem.parseAll(itemsSummary)
}

@Entity(tableName = "installment_payments")
data class InstallmentPaymentEntity(
    @PrimaryKey val id: String,
    val txType: String, // "RECEIVABLE" | "PAYABLE"
    val refNumber: String,
    val partyName: String,
    val dateIso: String,
    val amount: Long,
    val method: String,
    val notes: String = ""
)

@Entity(tableName = "bilyet_giros")
data class BilyetGiroEntity(
    @PrimaryKey val giroNumber: String,
    val bankName: String,
    val supplier: String,
    val refPoNumber: String,
    val issueDateIso: String,
    val dueDateIso: String,
    val amount: Long,
    val status: String = "Menunggu Cair", // Menunggu Cair, Cair, Tolak
    val notes: String = ""
)

@Entity(tableName = "purchase_price_history")
data class PurchasePriceHistoryEntity(
    @PrimaryKey val itemId: String,
    val itemName: String,
    val lastUnitPrice: Long,
    val lastSupplier: String = "",
    val updatedAtIso: String = ""
)
