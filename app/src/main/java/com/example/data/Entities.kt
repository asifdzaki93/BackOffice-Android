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
    val city: String = "Semarang",
    val email: String = "",
    val phone: String,
    val whatsapp: String = "",
    val tier: String, // Level 1 .. Level 5
    val points: Int = 0,
    val creditLimit: Long = 0L,
    val balance: Long = 0L, // Piutang
    val joinDate: String = "2026-01-10",
    val expiryDate: String = "2027-01-10",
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
    val city: String = "Semarang",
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
    val city: String = "Semarang",
    val phone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val birthDate: String = "",
    val isActive: Boolean = true,
    val commissionEnabled: Boolean = false,
    val commissionBasis: String = "Per Faktur Jual", // Per Faktur Jual / Per Item Barang
    val commissionPct: Double = 0.0
)

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey val id: String,
    val customer: String,
    val cashier: String = "Rina Marlina",
    val method: String,
    val status: String, // Lunas, Belum Lunas, Pending, Batal
    val dateIso: String = "2026-12-20",
    val dueDateIso: String = "",
    val notes: String = "",
    val total: Long,
    val paidAmount: Long = total,
    val discount: Long,
    val tax: Long,
    val itemsSummary: String
) {
    val itemsList: List<String>
        get() = itemsSummary.split("||").filter { it.isNotBlank() }

    val remainingBalance: Long
        get() = if (status == "Batal") 0L else (total - paidAmount).coerceAtLeast(0L)

    val isReceivable: Boolean
        get() = status != "Batal" && (remainingBalance > 0L || method.contains("Kredit", true) || method.contains("Tempo", true))
}

@Entity(tableName = "purchase_orders")
data class PurchaseOrderEntity(
    @PrimaryKey val poNumber: String,
    val supplier: String,
    val warehouse: String = "Gudang Utama",
    val eta: String,
    val dateIso: String = "2026-12-20",
    val dueDateIso: String = "",
    val paymentMethod: String = "Tempo 14 Hari",
    val notes: String = "",
    val total: Long,
    val paidAmount: Long = 0L,
    val status: String, // Menunggu, Dikirim, Diterima
    val itemsSummary: String = ""
) {
    val itemsList: List<String>
        get() = itemsSummary.split("||").filter { it.isNotBlank() }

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
        get() = itemsSummary.split("||").filter { it.isNotBlank() }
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
