package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToLong

data class BulkPricingPreviewRow(
    val id: String,
    val code: String,
    val name: String,
    val cost: Long,
    val oldPrice: Long,
    val newPrice: Long
) {
    val delta: Long get() = newPrice - oldPrice
    val marginPct: Double get() = if (cost > 0) ((newPrice - cost).toDouble() / cost) * 100.0 else 0.0
    val isBelowCost: Boolean get() = cost > 0 && newPrice < cost
}

data class BulkAttributePatch(
    val category: String? = null,
    val groupName: String? = null,
    val rack: String? = null,
    val supplier: String? = null,
    val isActive: Boolean? = null
)

data class CustomerBulkPatch(
    val tier: String? = null,
    val pointsEnabled: Boolean? = null,
    val discountEnabled: Boolean? = null
)

class BackOfficeRepository(private val dao: BackOfficeDao) {
    val items: Flow<List<MasterItemEntity>> = dao.observeItems()
    val customers: Flow<List<CustomerEntity>> = dao.observeCustomers()
    val suppliers: Flow<List<SupplierEntity>> = dao.observeSuppliers()
    val employees: Flow<List<EmployeeEntity>> = dao.observeEmployees()
    val sales: Flow<List<SaleEntity>> = dao.observeSales()
    val purchaseOrders: Flow<List<PurchaseOrderEntity>> = dao.observePurchaseOrders()

    suspend fun ensureSeeded() {
        if (dao.countItems() == 0) {
            seedAll()
        }
    }

    suspend fun resetToSeed() {
        dao.clearItems()
        dao.clearCustomers()
        dao.clearSuppliers()
        dao.clearEmployees()
        dao.clearSales()
        dao.clearPurchaseOrders()
        seedAll()
    }

    private suspend fun seedAll() {
        dao.upsertItems(SeedData.items)
        dao.upsertCustomers(SeedData.customers)
        dao.upsertSuppliers(SeedData.suppliers)
        dao.upsertEmployees(SeedData.employees)
        dao.upsertSales(SeedData.sales)
        dao.upsertPurchaseOrders(SeedData.purchaseOrders)
    }

    suspend fun saveItem(item: MasterItemEntity) = dao.upsertItem(item)

    suspend fun saveCustomer(customer: CustomerEntity) = dao.upsertCustomer(customer)

    suspend fun applyCustomerBulkPatch(
        currentCustomers: List<CustomerEntity>,
        patch: CustomerBulkPatch
    ) {
        val updated = currentCustomers.map { c ->
            c.copy(
                tier = patch.tier ?: c.tier,
                pointsEnabled = patch.pointsEnabled ?: c.pointsEnabled,
                discountEnabled = patch.discountEnabled ?: c.discountEnabled
            )
        }
        dao.upsertCustomers(updated)
    }

    suspend fun saveSupplier(supplier: SupplierEntity) = dao.upsertSupplier(supplier)

    suspend fun saveEmployee(employee: EmployeeEntity) = dao.upsertEmployee(employee)

    suspend fun savePurchaseOrder(po: PurchaseOrderEntity) = dao.upsertPurchaseOrder(po)

    suspend fun receivePurchaseOrder(poNumber: String) = dao.updatePoStatus(poNumber, "Diterima")

    suspend fun applyStockOpname(updates: Map<String, Int>) {
        updates.forEach { (id, qty) ->
            dao.updateItemStock(id, qty.coerceAtLeast(0))
        }
    }

    suspend fun applyBulkPriceUpdates(
        currentItems: List<MasterItemEntity>,
        newPricesById: Map<String, Long>
    ) {
        val updated = currentItems
            .filter { it.id in newPricesById }
            .map { item -> item.copy(price = (newPricesById[item.id] ?: item.price).coerceAtLeast(0L)) }
        if (updated.isNotEmpty()) {
            dao.upsertItems(updated)
        }
    }

    suspend fun applyBulkAttributes(
        currentItems: List<MasterItemEntity>,
        ids: Set<String>,
        patch: BulkAttributePatch
    ) {
        val updated = currentItems.filter { it.id in ids }.map { item ->
            item.copy(
                category = patch.category ?: item.category,
                groupName = patch.groupName ?: item.groupName,
                rack = patch.rack ?: item.rack,
                supplier = patch.supplier ?: item.supplier,
                isActive = patch.isActive ?: item.isActive
            )
        }
        if (updated.isNotEmpty()) {
            dao.upsertItems(updated)
        }
    }

    companion object {
        fun computeNewPrice(
            cost: Long,
            oldPrice: Long,
            modeTag: String,
            value: Double,
            roundingStep: Long
        ): Long {
            val raw = when (modeTag) {
                "pct_jual" -> oldPrice * (1.0 + value / 100.0)
                "rp_jual" -> oldPrice + value
                "pct_beli" -> cost * (1.0 + value / 100.0)
                "set_margin" -> if (value < 100.0 && cost > 0) cost / (1.0 - value / 100.0) else cost * (1.0 + value / 100.0)
                else -> oldPrice.toDouble()
            }
            val rounded = if (roundingStep > 0L) {
                (raw / roundingStep).roundToLong() * roundingStep
            } else {
                raw.roundToLong()
            }
            return rounded.coerceAtLeast(0L)
        }
    }
}
