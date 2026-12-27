package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BackOfficeDao {
    // Items
    @Query("SELECT * FROM items ORDER BY name ASC")
    fun observeItems(): Flow<List<MasterItemEntity>>

    @Query("SELECT COUNT(*) FROM items")
    suspend fun countItems(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: MasterItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<MasterItemEntity>)

    @Query("UPDATE items SET stock = :newStock WHERE id = :id")
    suspend fun updateItemStock(id: String, newStock: Int)

    @Query("UPDATE items SET cost = :newCost WHERE id = :id")
    suspend fun updateItemCost(id: String, newCost: Long)

    @Query("UPDATE items SET price = :newPrice WHERE id = :id")
    suspend fun updateItemPrice(id: String, newPrice: Long)

    @Query("DELETE FROM items WHERE id IN (:ids)")
    suspend fun deleteItemsByIds(ids: List<String>)

    @Query("DELETE FROM items")
    suspend fun clearItems()

    @Transaction
    suspend fun replaceAllItems(items: List<MasterItemEntity>) {
        clearItems()
        if (items.isNotEmpty()) upsertItems(items)
    }

    // Customers
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(customers: List<CustomerEntity>)

    @Query("UPDATE customers SET tier = :newTier")
    suspend fun updateAllCustomerTiers(newTier: String)

    @Query("DELETE FROM customers WHERE id IN (:ids)")
    suspend fun deleteCustomersByIds(ids: List<String>)

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Transaction
    suspend fun replaceAllCustomers(customers: List<CustomerEntity>) {
        clearCustomers()
        if (customers.isNotEmpty()) upsertCustomers(customers)
    }

    // Suppliers
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSuppliers(suppliers: List<SupplierEntity>)

    @Query("DELETE FROM suppliers WHERE id IN (:ids)")
    suspend fun deleteSuppliersByIds(ids: List<String>)

    @Query("DELETE FROM suppliers")
    suspend fun clearSuppliers()

    @Transaction
    suspend fun replaceAllSuppliers(suppliers: List<SupplierEntity>) {
        clearSuppliers()
        if (suppliers.isNotEmpty()) upsertSuppliers(suppliers)
    }

    // Employees
    @Query("SELECT * FROM employees ORDER BY name ASC")
    fun observeEmployees(): Flow<List<EmployeeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployee(employee: EmployeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployees(employees: List<EmployeeEntity>)

    @Query("DELETE FROM employees WHERE id IN (:ids)")
    suspend fun deleteEmployeesByIds(ids: List<String>)

    @Query("DELETE FROM employees")
    suspend fun clearEmployees()

    @Transaction
    suspend fun replaceAllEmployees(employees: List<EmployeeEntity>) {
        clearEmployees()
        if (employees.isNotEmpty()) upsertEmployees(employees)
    }

    // Sales
    @Query("SELECT * FROM sales ORDER BY dateIso DESC, id DESC")
    fun observeSales(): Flow<List<SaleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSales(sales: List<SaleEntity>)

    @Query("DELETE FROM sales")
    suspend fun clearSales()

    @Transaction
    suspend fun replaceAllSales(sales: List<SaleEntity>) {
        clearSales()
        if (sales.isNotEmpty()) upsertSales(sales)
    }

    // Purchase Orders
    @Query("SELECT * FROM purchase_orders ORDER BY dateIso DESC, poNumber DESC")
    fun observePurchaseOrders(): Flow<List<PurchaseOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchaseOrder(po: PurchaseOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchaseOrders(pos: List<PurchaseOrderEntity>)

    @Update
    suspend fun updatePurchaseOrder(po: PurchaseOrderEntity)

    @Query("UPDATE purchase_orders SET status = :status WHERE poNumber = :poNumber")
    suspend fun updatePoStatus(poNumber: String, status: String)

    @Query("DELETE FROM purchase_orders WHERE poNumber IN (:poNumbers)")
    suspend fun deletePurchaseOrdersByNumbers(poNumbers: List<String>)

    @Query("DELETE FROM purchase_orders")
    suspend fun clearPurchaseOrders()

    @Transaction
    suspend fun replaceAllPurchaseOrders(pos: List<PurchaseOrderEntity>) {
        clearPurchaseOrders()
        if (pos.isNotEmpty()) upsertPurchaseOrders(pos)
    }

    // Transaction Returns (Retur Jual & Retur Beli)
    @Query("SELECT * FROM transaction_returns ORDER BY dateIso DESC, id DESC")
    fun observeReturns(): Flow<List<TransactionReturnEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReturn(ret: TransactionReturnEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReturns(returns: List<TransactionReturnEntity>)

    @Query("DELETE FROM transaction_returns")
    suspend fun clearReturns()

    @Query("DELETE FROM transaction_returns WHERE returnType = :returnType")
    suspend fun clearReturnsByType(returnType: String)

    @Transaction
    suspend fun replaceAllReturns(returns: List<TransactionReturnEntity>) {
        clearReturns()
        if (returns.isNotEmpty()) upsertReturns(returns)
    }

    @Transaction
    suspend fun replaceReturnsByType(returnType: String, returns: List<TransactionReturnEntity>) {
        clearReturnsByType(returnType)
        if (returns.isNotEmpty()) upsertReturns(returns)
    }

    // Installment Payments (Cicilan Piutang & Hutang)
    @Query("SELECT * FROM installment_payments ORDER BY dateIso DESC, id DESC")
    fun observeInstallments(): Flow<List<InstallmentPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstallment(payment: InstallmentPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstallments(payments: List<InstallmentPaymentEntity>)

    @Query("DELETE FROM installment_payments WHERE txType = :txType AND refNumber = :refNumber")
    suspend fun clearInstallmentsByRef(txType: String, refNumber: String)

    @Transaction
    suspend fun replaceInstallmentsForRef(
        txType: String,
        refNumber: String,
        payments: List<InstallmentPaymentEntity>
    ) {
        clearInstallmentsByRef(txType, refNumber)
        if (payments.isNotEmpty()) {
            upsertInstallments(payments)
        }
    }

    @Query("DELETE FROM installment_payments")
    suspend fun clearInstallments()

    // Bilyet Giro
    @Query("SELECT * FROM bilyet_giros ORDER BY dueDateIso ASC, giroNumber DESC")
    fun observeBilyetGiros(): Flow<List<BilyetGiroEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBilyetGiro(giro: BilyetGiroEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBilyetGiros(giros: List<BilyetGiroEntity>)

    @Query("DELETE FROM bilyet_giros WHERE giroNumber = :giroNumber")
    suspend fun deleteBilyetGiro(giroNumber: String)

    @Query("DELETE FROM bilyet_giros")
    suspend fun clearBilyetGiros()

    @Transaction
    suspend fun replaceAllBilyetGiros(giros: List<BilyetGiroEntity>) {
        clearBilyetGiros()
        if (giros.isNotEmpty()) upsertBilyetGiros(giros)
    }

    // Purchase Price History & Atomic Staging Commit
    @Query("SELECT * FROM purchase_price_history ORDER BY updatedAtIso DESC")
    suspend fun getAllPurchasePriceHistory(): List<PurchasePriceHistoryEntity>

    @Query("SELECT * FROM purchase_price_history ORDER BY updatedAtIso DESC")
    fun observePurchasePriceHistory(): Flow<List<PurchasePriceHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchasePriceHistory(entries: List<PurchasePriceHistoryEntity>)

    @Query("DELETE FROM purchase_price_history")
    suspend fun clearPurchasePriceHistory()

    @Transaction
    suspend fun commitGoodsReceiptWithStagingMasters(
        newSupplier: SupplierEntity?,
        newItems: List<MasterItemEntity>,
        po: PurchaseOrderEntity,
        stockUpdates: Map<String, Int>,
        costUpdates: Map<String, Long>,
        priceHistory: List<PurchasePriceHistoryEntity>,
        priceUpdates: Map<String, Long> = emptyMap()
    ) {
        if (newSupplier != null) upsertSupplier(newSupplier)
        if (newItems.isNotEmpty()) upsertItems(newItems)
        upsertPurchaseOrder(po)
        stockUpdates.forEach { (id, newStock) -> updateItemStock(id, newStock) }
        costUpdates.forEach { (id, newCost) -> updateItemCost(id, newCost) }
        priceUpdates.forEach { (id, newPrice) -> updateItemPrice(id, newPrice) }
        if (priceHistory.isNotEmpty()) upsertPurchasePriceHistory(priceHistory)
    }

    // Warehouse Stock Cache (Stok Gudang full background sync)
    @Query("SELECT * FROM gudang_stock_cache")
    fun observeGudangStockCache(): Flow<List<GudangStockCacheEntity>>

    @Query("SELECT COUNT(*) FROM gudang_stock_cache")
    suspend fun countGudangStockCache(): Int

    @Query("SELECT MAX(updatedAtMillis) FROM gudang_stock_cache")
    suspend fun getGudangStockCacheLastUpdated(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGudangStockCache(rows: List<GudangStockCacheEntity>)

    @Query("DELETE FROM gudang_stock_cache WHERE updatedAtMillis < :cutoffMillis")
    suspend fun deleteStaleGudangStockCache(cutoffMillis: Long)

    @Query("DELETE FROM gudang_stock_cache")
    suspend fun clearGudangStockCache()
}
