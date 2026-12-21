package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "items")
data class MasterItemEntity(
    @PrimaryKey val id: String,
    val sku: String,
    val name: String,
    val alias: String = "",
    val unit: String = "PCS",
    val itemType: String = "Barang", // Barang, BHP, Barang Gabungan, Jasa
    val category: String, // Divisi
    val groupName: String = "Umum", // Kelompok
    val rack: String = "R-A1",
    val supplier: String = "PT Sumber Pangan Jaya",
    val price: Long,
    val cost: Long,
    val stock: Int,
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
    val method: String,
    val status: String,
    val dateIso: String = "2026-12-20",
    val notes: String = "",
    val total: Long,
    val discount: Long,
    val tax: Long,
    val itemsSummary: String
) {
    val itemsList: List<String>
        get() = itemsSummary.split("||").filter { it.isNotBlank() }
}

@Entity(tableName = "purchase_orders")
data class PurchaseOrderEntity(
    @PrimaryKey val poNumber: String,
    val supplier: String,
    val eta: String,
    val dateIso: String = "2026-12-20",
    val paymentMethod: String = "Tempo 14 Hari",
    val notes: String = "",
    val total: Long,
    val status: String
)
