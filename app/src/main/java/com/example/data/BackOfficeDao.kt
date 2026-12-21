package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    @Query("DELETE FROM items")
    suspend fun clearItems()

    // Customers
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(customers: List<CustomerEntity>)

    @Query("UPDATE customers SET tier = :newTier")
    suspend fun updateAllCustomerTiers(newTier: String)

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    // Suppliers
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSuppliers(suppliers: List<SupplierEntity>)

    @Query("DELETE FROM suppliers")
    suspend fun clearSuppliers()

    // Employees
    @Query("SELECT * FROM employees ORDER BY name ASC")
    fun observeEmployees(): Flow<List<EmployeeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployee(employee: EmployeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployees(employees: List<EmployeeEntity>)

    @Query("DELETE FROM employees")
    suspend fun clearEmployees()

    // Sales
    @Query("SELECT * FROM sales ORDER BY id DESC")
    fun observeSales(): Flow<List<SaleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSales(sales: List<SaleEntity>)

    @Query("DELETE FROM sales")
    suspend fun clearSales()

    // Purchase Orders
    @Query("SELECT * FROM purchase_orders ORDER BY poNumber DESC")
    fun observePurchaseOrders(): Flow<List<PurchaseOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchaseOrder(po: PurchaseOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchaseOrders(pos: List<PurchaseOrderEntity>)

    @Update
    suspend fun updatePurchaseOrder(po: PurchaseOrderEntity)

    @Query("UPDATE purchase_orders SET status = :status WHERE poNumber = :poNumber")
    suspend fun updatePoStatus(poNumber: String, status: String)

    @Query("DELETE FROM purchase_orders")
    suspend fun clearPurchaseOrders()
}
