package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MasterItemEntity::class,
        CustomerEntity::class,
        SupplierEntity::class,
        EmployeeEntity::class,
        SaleEntity::class,
        PurchaseOrderEntity::class,
        TransactionReturnEntity::class,
        InstallmentPaymentEntity::class,
        BilyetGiroEntity::class,
        PurchasePriceHistoryEntity::class,
        GudangStockCacheEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun backOfficeDao(): BackOfficeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_price_history` (
                        `itemId` TEXT NOT NULL,
                        `itemName` TEXT NOT NULL,
                        `lastUnitPrice` INTEGER NOT NULL,
                        `lastSupplier` TEXT NOT NULL,
                        `updatedAtIso` TEXT NOT NULL,
                        PRIMARY KEY(`itemId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `items` ADD COLUMN `createdAtIso` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gudang_stock_cache` (
                        `kodeBarang` TEXT NOT NULL,
                        `kodeGudang` TEXT NOT NULL,
                        `warehouseLabel` TEXT NOT NULL,
                        `namaBarang` TEXT NOT NULL,
                        `stokAkhir` REAL NOT NULL,
                        `satuan` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`kodeBarang`, `kodeGudang`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_gudang_stock_cache_kodeGudang` ON `gudang_stock_cache` (`kodeGudang`)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "backoffice_local.db"
                )
                    .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
