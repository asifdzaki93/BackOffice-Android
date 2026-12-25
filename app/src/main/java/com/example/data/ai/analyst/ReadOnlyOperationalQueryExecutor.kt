package com.example.data.ai.analyst

import com.example.data.BilyetGiroEntity
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.PurchasePriceHistoryEntity
import com.example.data.SaleEntity
import com.example.data.SupplierEntity
import com.example.data.TransactionReturnEntity
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomeRecentPurchaseItem
import com.example.data.api.HomeRecentSaleItem
import com.example.data.api.HomeReminderItem
import com.example.data.api.MasterLookupRegistry
import com.example.data.api.MasterLookupStore
import com.example.ui.FilterDateUtils
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong

data class OperationalDataSnapshot(
    val items: List<MasterItemEntity>,
    val suppliers: List<SupplierEntity>,
    val purchaseOrders: List<PurchaseOrderEntity>,
    val sales: List<SaleEntity>,
    val returns: List<TransactionReturnEntity> = emptyList(),
    val priceHistory: List<PurchasePriceHistoryEntity> = emptyList(),
    val opnameDraftJson: String = "",
    val unitConversions: List<UnitConversionEntry> = emptyList(),
    val lookups: MasterLookupRegistry = MasterLookupStore.current,
    val syncMeta: SyncFreshnessMeta,
    val customers: List<CustomerEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val bilyetGiros: List<BilyetGiroEntity> = emptyList(),
    val homeDashboard: HomeDashboardSnapshot? = null,
    val homeReminders: List<HomeReminderItem> = emptyList(),
    val recentSales: List<HomeRecentSaleItem> = emptyList(),
    val recentPurchases: List<HomeRecentPurchaseItem> = emptyList()
)

data class OpnameDraftParsed(
    val sessionId: String,
    val warehouse: String,
    val countsByItemId: Map<String, Int>,
    val updatedAtIso: String
)

/**
 * Eksekutor query READ-ONLY deterministik lintas data HP (lokal) & jembatan API server toko (live).
 * Tidak pernah menulis atau memutasi database; seluruh keluaran dipaginasi dan disanitasi (PII redacted).
 */
class ReadOnlyOperationalQueryExecutor(
    private val snapshot: OperationalDataSnapshot,
    private val liveBridge: LiveStoreToolBridge? = null,
    private val webSearchProvider: WebSearchToolProvider? = null
) {
    private val conversionsByItemId: Map<String, List<UnitConversionEntry>> =
        snapshot.unitConversions.groupBy { it.itemId }

    fun executeTool(toolName: String, argumentsJson: String): JSONObject {
        val args = parseArgs(argumentsJson)
        return executeSyncTool(toolName.trim(), args) ?: JSONObject().apply {
            put("error", "Alat '$toolName' membutuhkan eksekusi asinkron atau tidak dikenali.")
            put("allowed_tools", JSONArray(ALLOWED_TOOLS))
        }
    }

    suspend fun executeToolAsync(toolName: String, argumentsJson: String): JSONObject {
        val cleanName = toolName.trim()
        val args = parseArgs(argumentsJson)
        executeSyncTool(cleanName, args)?.let { return it }

        return when (cleanName) {
            "fetch_live_store_summary" -> fetchLiveStoreSummary(args)
            "fetch_live_store_reminders" -> fetchLiveStoreReminders()
            "fetch_live_warehouse_stock_and_card" -> fetchLiveWarehouseStockAndCard(args)
            "fetch_live_finance_and_promo" -> fetchLiveFinanceAndPromo(args)
            "web_search" -> executeWebSearch(args)
            else -> JSONObject().apply {
                put("error", "Tool read-only '$cleanName' tidak dikenali.")
                put("allowed_tools", JSONArray(ALLOWED_TOOLS))
            }
        }
    }

    private fun parseArgs(argumentsJson: String): JSONObject = runCatching {
        if (argumentsJson.isBlank()) JSONObject() else JSONObject(argumentsJson)
    }.getOrElse { JSONObject() }

    private fun executeSyncTool(cleanName: String, args: JSONObject): JSONObject? {
        return when (cleanName) {
            "get_current_datetime" -> getCurrentDateTime()
            "search_store_data" -> searchStoreData(args)
            "query_receivables_payables_and_giro" -> queryReceivablesPayablesAndGiro(args)
            "query_expiring_items" -> queryExpiringItems(args)
            "get_sync_and_data_health" -> getSyncAndDataHealth(args)
            "query_inventory_and_units" -> queryInventoryAndUnits(args)
            "query_stock_opname_progress" -> queryStockOpnameProgress(args)
            "query_sales_and_margin" -> querySalesAndMargin(args)
            "query_purchasing_and_suppliers" -> queryPurchasingAndSuppliers(args)
            "compute_abc_turnover_and_rop" -> computeAbcTurnoverAndRop(args)
            else -> null
        }
    }

    fun getCurrentDateTime(nowMillis: Long = System.currentTimeMillis()): JSONObject {
        val tz = TimeZone.getDefault()
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val idLocale = Locale("id", "ID")
        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(cal.time)
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }.format(cal.time)
        val fullIndonesian = SimpleDateFormat("EEEE, d MMMM yyyy", idLocale).apply { timeZone = tz }.format(cal.time)
        val dayName = SimpleDateFormat("EEEE", idLocale).apply { timeZone = tz }.format(cal.time)
        val monthYear = SimpleDateFormat("MMMM yyyy", idLocale).apply { timeZone = tz }.format(cal.time)
        val yesterdayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
        val yesterdayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(yesterdayCal.time)

        return JSONObject().apply {
            put("iso_date", isoDate)
            put("yesterday_iso", yesterdayIso)
            put("time_hhmm", timeStr)
            put("indonesian_date", fullIndonesian)
            put("day_name", dayName)
            put("month_year", monthYear)
            put("year", cal.get(Calendar.YEAR))
            put("timezone", tz.id)
        }
    }

    fun searchStoreData(args: JSONObject = JSONObject()): JSONObject {
        val query = args.optString("query", "").trim().lowercase()
        val scope = args.optString("scope", "all").trim().lowercase()
        val limit = args.optInt("limit", 12).coerceIn(1, 30)

        val itemMatches = if (scope in setOf("all", "items", "barang", "produk")) {
            snapshot.items.filter { item ->
                query.isBlank() ||
                    item.name.lowercase().contains(query) ||
                    item.sku.lowercase().contains(query) ||
                    item.id.lowercase().contains(query) ||
                    item.factoryBarcode.lowercase().contains(query) ||
                    item.category.lowercase().contains(query) ||
                    item.supplier.lowercase().contains(query)
            }.take(limit)
        } else emptyList()

        val customerMatches = if (scope in setOf("all", "customers", "pelanggan", "member")) {
            snapshot.customers.filter { c ->
                query.isBlank() ||
                    c.name.lowercase().contains(query) ||
                    c.id.lowercase().contains(query) ||
                    c.city.lowercase().contains(query)
            }.take(limit)
        } else emptyList()

        val supplierMatches = if (scope in setOf("all", "suppliers", "pemasok")) {
            snapshot.suppliers.filter { s ->
                query.isBlank() ||
                    s.name.lowercase().contains(query) ||
                    s.id.lowercase().contains(query) ||
                    s.city.lowercase().contains(query)
            }.take(limit)
        } else emptyList()

        val employeeMatches = if (scope in setOf("all", "employees", "karyawan", "staf")) {
            snapshot.employees.filter { e ->
                query.isBlank() ||
                    e.name.lowercase().contains(query) ||
                    e.role.lowercase().contains(query) ||
                    e.shift.lowercase().contains(query)
            }.take(limit)
        } else emptyList()

        return JSONObject().apply {
            put("query", query)
            put("items_found", itemMatches.size)
            put("customers_found", customerMatches.size)
            put("suppliers_found", supplierMatches.size)
            put("employees_found", employeeMatches.size)
            put("items", JSONArray().apply {
                itemMatches.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("sku", item.sku.ifBlank { item.id })
                        put("name", item.name)
                        put("unit", item.unit.ifBlank { "PCS" })
                        put("category", snapshot.lookups.resolveDivisionName(item.category, item.category))
                        put("rack", item.rack.ifBlank { "-" })
                        put("supplier", item.supplier.ifBlank { "-" })
                        put("stock", item.stock)
                        put("min_stock", item.minStock)
                        put("cost_rp", item.cost)
                        put("price_rp", item.price)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customerMatches.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("tier", c.tier)
                        put("city", c.city.ifBlank { "-" })
                        put("points", c.points)
                        put("balance_rp", c.balance)
                        put("exp_date_iso", c.expiryDate.ifBlank { "-" })
                        put("contact_redacted", redactPhone(c.phone))
                    })
                }
            })
            put("suppliers", JSONArray().apply {
                supplierMatches.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("city", s.city.ifBlank { "-" })
                        put("terms", s.terms)
                        put("debt_rp", s.debt)
                        put("contact_redacted", redactPhone(s.contact))
                    })
                }
            })
            put("employees", JSONArray().apply {
                employeeMatches.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("name", e.name)
                        put("role", e.role)
                        put("shift", e.shift)
                        put("is_active", e.isActive)
                    })
                }
            })
        }
    }

    fun queryReceivablesPayablesAndGiro(args: JSONObject = JSONObject()): JSONObject {
        val kind = args.optString("kind", "all").trim().lowercase()
        val limit = args.optInt("limit", 15).coerceIn(1, 40)
        val todayIso = FilterDateUtils.REFERENCE_TODAY_ISO

        val openReceivables = if (kind in setOf("all", "receivables", "piutang")) {
            snapshot.sales.filter { !it.status.equals("Batal", true) && it.remainingBalance > 0L }
                .sortedBy { it.dueDateIso.ifBlank { "9999-12-31" } }
        } else emptyList()

        val openPayables = if (kind in setOf("all", "payables", "hutang")) {
            snapshot.purchaseOrders.filter { it.remainingDebt > 0L }
                .sortedBy { it.dueDateIso.ifBlank { "9999-12-31" } }
        } else emptyList()

        val openGiros = if (kind in setOf("all", "giro", "payables", "receivables")) {
            snapshot.bilyetGiros.filter { !it.status.equals("Cair", true) && !it.status.equals("Batal", true) }
                .sortedBy { it.dueDateIso.ifBlank { "9999-12-31" } }
        } else emptyList()

        val overdueReceivablesCount = openReceivables.count { it.dueDateIso.isNotBlank() && it.dueDateIso < todayIso }
        val overduePayablesCount = openPayables.count { it.dueDateIso.isNotBlank() && it.dueDateIso < todayIso }

        return JSONObject().apply {
            put("today_iso", todayIso)
            put("summary", JSONObject().apply {
                put("receivables_count", openReceivables.size)
                put("receivables_overdue_count", overdueReceivablesCount)
                put("total_receivables_rp", openReceivables.sumOf { it.remainingBalance })
                put("payables_count", openPayables.size)
                put("payables_overdue_count", overduePayablesCount)
                put("total_payables_rp", openPayables.sumOf { it.remainingDebt })
                put("open_giro_count", openGiros.size)
                put("total_open_giro_rp", openGiros.sumOf { it.amount })
            })
            put("receivables", JSONArray().apply {
                openReceivables.take(limit).forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("customer", s.customer)
                        put("date_iso", s.dateIso)
                        put("due_date_iso", s.dueDateIso.ifBlank { "-" })
                        put("is_overdue", s.dueDateIso.isNotBlank() && s.dueDateIso < todayIso)
                        put("total_rp", s.total)
                        put("remaining_rp", s.remainingBalance)
                    })
                }
            })
            put("payables", JSONArray().apply {
                openPayables.take(limit).forEach { po ->
                    put(JSONObject().apply {
                        put("po_number", po.poNumber)
                        put("supplier", po.supplier)
                        put("date_iso", po.dateIso)
                        put("due_date_iso", po.dueDateIso.ifBlank { "-" })
                        put("is_overdue", po.dueDateIso.isNotBlank() && po.dueDateIso < todayIso)
                        put("total_rp", po.total)
                        put("remaining_debt_rp", po.remainingDebt)
                    })
                }
            })
            put("giros", JSONArray().apply {
                openGiros.take(limit).forEach { g ->
                    put(JSONObject().apply {
                        put("giro_number", g.giroNumber)
                        put("party", g.supplier.ifBlank { g.refPoNumber.ifBlank { "-" } })
                        put("ref_po", g.refPoNumber.ifBlank { "-" })
                        put("bank", g.bankName)
                        put("due_date_iso", g.dueDateIso)
                        put("amount_rp", g.amount)
                        put("status", g.status)
                    })
                }
            })
        }
    }

    fun queryExpiringItems(args: JSONObject = JSONObject()): JSONObject {
        val withinDays = args.optInt("within_days", 30).coerceIn(1, 365)
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val todayIso = FilterDateUtils.REFERENCE_TODAY_ISO

        val serverExpiredReminders = snapshot.homeReminders
            .filter { it.category.equals("EXPIRING", ignoreCase = true) }
            .take(limit)

        val expiringMembers = snapshot.customers.mapNotNull { c ->
            val exp = c.expiryDate.trim()
            if (exp.isBlank()) return@mapNotNull null
            val days = FilterDateUtils.daysFromToday(exp) ?: return@mapNotNull null
            if (days <= withinDays) Triple(c, exp, days) else null
        }.sortedBy { it.third }.take(limit)

        return JSONObject().apply {
            put("today_iso", todayIso)
            put("within_days", withinDays)
            put("server_reminder_count", serverExpiredReminders.size)
            put("expiring_members_count", expiringMembers.size)
            put("reminders", JSONArray().apply {
                serverExpiredReminders.forEach { r ->
                    put(JSONObject().apply {
                        put("title", r.title)
                        put("subtitle", r.subtitle)
                        put("badge", r.badgeText)
                        put("target_code", r.targetCode)
                    })
                }
            })
            put("members_expiring", JSONArray().apply {
                expiringMembers.forEach { (c, exp, days) ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("tier", c.tier)
                        put("expire_date_iso", exp)
                        put("days_remaining", days)
                    })
                }
            })
        }
    }

    private suspend fun fetchLiveStoreSummary(args: JSONObject): JSONObject {
        val periodKey = args.optString("period", "TODAY").trim().uppercase().ifBlank { "TODAY" }
        val customFrom = args.optString("from_iso", "").trim().ifBlank { null }
        val customTo = args.optString("to_iso", "").trim().ifBlank { null }
        val bridge = liveBridge
        if (bridge != null && snapshot.syncMeta.isOnline) {
            runCatching { bridge.fetchLiveStoreSummary(periodKey, customFrom, customTo) }
                .getOrNull()
                ?.let { if (it.length() > 0) return it }
        }
        val dash = snapshot.homeDashboard
        return JSONObject().apply {
            put("source", "snapshot_fallback")
            put("period", periodKey)
            if (dash != null) {
                put("sales_revenue_rp", dash.revenue)
                put("sales_delta_pct", dash.revenueDeltaPct ?: 0.0)
                put("gross_profit_rp", dash.profit)
                put("margin_pct", dash.trendMarginPct)
                put("transactions_count", dash.txCount)
                put("low_stock_count", dash.lowStockCount ?: 0)
                put("open_po_count", dash.activePoCount ?: 0)
                put("open_po_value_rp", dash.activePoValue ?: 0L)
                put("stock_value_rp", dash.stockValue ?: 0L)
            }
            put("recent_sales_count", snapshot.recentSales.size)
            put("recent_purchases_count", snapshot.recentPurchases.size)
        }
    }

    private suspend fun fetchLiveStoreReminders(): JSONObject {
        val bridge = liveBridge
        if (bridge != null && snapshot.syncMeta.isOnline) {
            runCatching { bridge.fetchLiveStoreReminders() }
                .getOrNull()
                ?.let { if (it.length() > 0) return it }
        }
        return JSONObject().apply {
            put("source", "snapshot_fallback")
            put("reminders_count", snapshot.homeReminders.size)
            put("reminders", JSONArray().apply {
                snapshot.homeReminders.take(20).forEach { r ->
                    put(JSONObject().apply {
                        put("category", r.category)
                        put("title", r.title)
                        put("subtitle", r.subtitle)
                        put("badge", r.badgeText)
                        put("target_code", r.targetCode)
                        put("is_receivable", r.isReceivable)
                        put("is_giro", r.isGiro)
                    })
                }
            })
        }
    }

    private suspend fun fetchLiveWarehouseStockAndCard(args: JSONObject): JSONObject {
        val warehouse = args.optString("warehouse", "").trim().ifBlank { null }
        val query = args.optString("query", "").trim().ifBlank { null }
        val itemCode = args.optString("item_code", "").trim().ifBlank { null }
        val bridge = liveBridge
        if (bridge != null && snapshot.syncMeta.isOnline) {
            runCatching { bridge.fetchLiveWarehouseStockAndCard(warehouse, query, itemCode) }
                .getOrNull()
                ?.let { if (it.length() > 0) return it }
        }
        return queryInventoryAndUnits(JSONObject().apply {
            put("query", query ?: itemCode ?: "")
            put("limit", 15)
        })
    }

    private suspend fun fetchLiveFinanceAndPromo(args: JSONObject): JSONObject {
        val supplierQuery = args.optString("supplier_query", "").trim().ifBlank { null }
        val bridge = liveBridge
        if (bridge != null && snapshot.syncMeta.isOnline) {
            runCatching { bridge.fetchLiveFinanceAndPromos(supplierQuery) }
                .getOrNull()
                ?.let { if (it.length() > 0) return it }
        }
        return queryPurchasingAndSuppliers(JSONObject().apply {
            put("supplier_query", supplierQuery ?: "")
        })
    }

    private suspend fun executeWebSearch(args: JSONObject): JSONObject {
        val provider = webSearchProvider
        if (provider == null || !provider.isConfigured) {
            return JSONObject().put("error", "Pencarian web belum diaktifkan di Pengaturan AI.")
        }
        val query = args.optString("query", "").trim()
        val maxResults = args.optInt("max_results", 4).coerceIn(1, 5)
        return runCatching {
            JSONObject(provider.searchJson(query = query, maxResults = maxResults))
        }.getOrElse { err ->
            JSONObject().put("error", "Pencarian web gagal: ${err.message ?: "kesalahan jaringan"}")
        }
    }

    fun getSyncAndDataHealth(args: JSONObject = JSONObject()): JSONObject {
        val includeAnomalies = args.optBoolean("include_anomalies", true)
        val limit = args.optInt("limit", 15).coerceIn(1, 50)

        val items = snapshot.items
        val negativeStock = items.filter { it.stock < 0 }
        val zeroCost = items.filter { it.isActive && it.cost <= 0L }
        val sellBelowCost = items.filter { it.isActive && it.cost > 0L && it.price < it.cost }
        val missingUnit = items.filter { it.isActive && it.unit.isBlank() }
        val missingConversions = items.filter { item ->
            val explicitMissing = conversionsByItemId[item.id]?.any { it.isMissing } == true
            val bulkUnitWithoutFactor = isBulkPackagingUnit(item.unit) &&
                conversionsByItemId[item.id].isNullOrEmpty()
            explicitMissing || bulkUnitWithoutFactor
        }
        val dupNames = items.groupBy { it.name.trim().lowercase() }
            .filter { it.key.isNotBlank() && it.value.size > 1 }
        val dupBarcodes = items.filter { it.factoryBarcode.isNotBlank() }
            .groupBy { it.factoryBarcode.trim() }
            .filter { it.value.size > 1 }
        val opname = parseOpnameDraft(snapshot.opnameDraftJson)

        val anomalies = JSONArray()
        if (includeAnomalies) {
            if (snapshot.syncMeta.isStale || !snapshot.syncMeta.isOnline) {
                anomalies.put(JSONObject().apply {
                    put("type", "stale_or_offline_sync")
                    put("severity", "warning")
                    put("message", "Data lokal ${if (!snapshot.syncMeta.isOnline) "offline" else "belum sinkron terbaru"} (${snapshot.syncMeta.lastSyncLabel}).")
                })
            }
            negativeStock.take(limit).forEach {
                anomalies.put(JSONObject().apply {
                    put("type", "negative_stock")
                    put("severity", "danger")
                    put("item_id", it.id)
                    put("item_name", it.name)
                    put("detail", "Stok negatif: ${it.stock} ${it.unit.ifBlank { "pcs" }}")
                })
            }
            sellBelowCost.take(limit).forEach {
                anomalies.put(JSONObject().apply {
                    put("type", "sell_below_cost")
                    put("severity", "danger")
                    put("item_id", it.id)
                    put("item_name", it.name)
                    put("detail", "Harga jual Rp ${it.price} < HPP Rp ${it.cost}")
                })
            }
            zeroCost.take(limit).forEach {
                anomalies.put(JSONObject().apply {
                    put("type", "zero_cost")
                    put("severity", "warning")
                    put("item_id", it.id)
                    put("item_name", it.name)
                    put("detail", "HPP/Harga beli masih Rp 0")
                })
            }
            missingConversions.take(limit).forEach {
                anomalies.put(JSONObject().apply {
                    put("type", "missing_unit_conversion")
                    put("severity", "warning")
                    put("item_id", it.id)
                    put("item_name", it.name)
                    put("detail", "Satuan '${it.unit}' belum memiliki faktor konversi ke satuan dasar")
                })
            }
            dupNames.entries.take(5).forEach { (norm, list) ->
                anomalies.put(JSONObject().apply {
                    put("type", "duplicate_name")
                    put("severity", "warning")
                    put("detail", "Duplikat nama produk '$norm' sebanyak ${list.size} SKU")
                })
            }
            dupBarcodes.entries.take(5).forEach { (bc, list) ->
                anomalies.put(JSONObject().apply {
                    put("type", "duplicate_barcode")
                    put("severity", "warning")
                    put("detail", "Duplikat barcode '$bc' pada ${list.size} SKU")
                })
            }
        }

        return JSONObject().apply {
            put("sync_metadata", JSONObject().apply {
                put("is_online", snapshot.syncMeta.isOnline)
                put("last_sync_label", snapshot.syncMeta.lastSyncLabel)
                put("generated_at_iso", snapshot.syncMeta.generatedAtIso)
                put("is_stale", snapshot.syncMeta.isStale)
                put("active_opname_session", opname?.sessionId ?: "")
            })
            put("entity_counts", JSONObject().apply {
                put("products", items.size)
                put("suppliers", snapshot.suppliers.size)
                put("purchase_orders", snapshot.purchaseOrders.size)
                put("sales_orders", snapshot.sales.size)
                put("returns", snapshot.returns.size)
                put("warehouses", snapshot.lookups.warehouses.codeToName.size)
                put("racks", snapshot.lookups.racks.codeToName.size)
                put("unit_conversions", snapshot.unitConversions.size)
                put("opname_counted_skus", opname?.countsByItemId?.size ?: 0)
            })
            put("quality_summary", JSONObject().apply {
                put("negative_stock_count", negativeStock.size)
                put("zero_cost_count", zeroCost.size)
                put("sell_below_cost_count", sellBelowCost.size)
                put("missing_unit_count", missingUnit.size)
                put("missing_conversion_count", missingConversions.size)
                put("duplicate_name_groups", dupNames.size)
                put("duplicate_barcode_groups", dupBarcodes.size)
            })
            put("anomalies", anomalies)
            put("sample_size_n", items.size)
        }
    }

    fun queryInventoryAndUnits(args: JSONObject = JSONObject()): JSONObject {
        val query = args.optString("query", "").trim().lowercase()
        val category = args.optString("category", "").trim()
        val lowStockOnly = args.optBoolean("low_stock_only", false)
        val negativeOnly = args.optBoolean("negative_only", false)
        val onlyMissingConversion = args.optBoolean("only_missing_conversion", false)
        val includeUnits = args.optBoolean("include_unit_conversions", true)
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val offset = args.optInt("offset", 0).coerceAtLeast(0)

        val filtered = snapshot.items.filter { item ->
            val matchQ = query.isBlank() ||
                item.name.lowercase().contains(query) ||
                item.sku.lowercase().contains(query) ||
                item.id.lowercase().contains(query) ||
                item.factoryBarcode.lowercase().contains(query)
            val matchCat = category.isBlank() ||
                item.category.equals(category, ignoreCase = true) ||
                snapshot.lookups.resolveDivisionName(item.category, item.category).equals(category, ignoreCase = true)
            val threshold = item.minStock.coerceAtLeast(5)
            val matchLow = !lowStockOnly || item.stock <= threshold
            val matchNeg = !negativeOnly || item.stock < 0
            val unitLabel = item.unit.ifBlank { "PCS" }
            val convs = conversionsByItemId[item.id].orEmpty()
            val primaryConv = convs.firstOrNull()
            val convMissing = (primaryConv != null && primaryConv.isMissing) ||
                (primaryConv == null && isBulkPackagingUnit(unitLabel))
            val matchMissingConv = !onlyMissingConversion || convMissing
            matchQ && matchCat && matchLow && matchNeg && matchMissingConv
        }.sortedWith(compareBy<MasterItemEntity> { it.stock }.thenBy { it.name })

        val paged = filtered.drop(offset).take(limit)
        var missingConvCount = 0
        val itemsArr = JSONArray()
        paged.forEach { item ->
            val unitLabel = item.unit.ifBlank { "PCS" }
            val convs = conversionsByItemId[item.id].orEmpty()
            val primaryConv = convs.firstOrNull()
            val convMissing = (primaryConv != null && primaryConv.isMissing) ||
                (primaryConv == null && isBulkPackagingUnit(unitLabel))
            if (convMissing) missingConvCount++

            val factor = primaryConv?.conversionFactor?.takeIf { it > 0.0 }
            val baseUnit = primaryConv?.baseUnit?.ifBlank { "PCS" } ?: if (isBulkPackagingUnit(unitLabel)) "PCS" else unitLabel
            val baseEquivalent = if (factor != null) (item.stock * factor) else if (!convMissing) item.stock.toDouble() else null

            itemsArr.put(JSONObject().apply {
                put("item_id", item.id)
                put("sku", item.sku.ifBlank { item.id })
                put("name", item.name)
                put("division", snapshot.lookups.resolveDivisionName(item.category, item.category.ifBlank { "-" }))
                put("rack", item.rack.ifBlank { "-" })
                put("supplier", item.supplier.ifBlank { "-" })
                put("native_qty", item.stock)
                put("native_unit", unitLabel)
                if (includeUnits) {
                    put("base_unit", baseUnit)
                    if (factor != null) put("conversion_factor", factor) else put("conversion_factor", JSONObject.NULL)
                    if (baseEquivalent != null) put("base_equivalent_qty", baseEquivalent) else put("base_equivalent_qty", JSONObject.NULL)
                    put("conversion_missing", convMissing)
                    put(
                        "conversion_label",
                        when {
                            convMissing -> "Konversi belum diatur"
                            factor != null -> "1 ${primaryConv?.nativeUnit ?: unitLabel} = ${formatFactor(factor)} $baseUnit"
                            else -> "Single ($unitLabel)"
                        }
                    )
                }
                put("min_stock", item.minStock)
                put("cost", item.cost)
                put("price", item.price)
                put("stock_value_rp", item.stock.coerceAtLeast(0).toLong() * item.cost.coerceAtLeast(0L))
            })
        }

        return JSONObject().apply {
            put("total_matched", filtered.size)
            put("returned_count", paged.size)
            put("offset", offset)
            put("limit", limit)
            put("conversion_missing_count", missingConvCount)
            put("sample_size_n", filtered.size)
            put("items", itemsArr)
        }
    }

    fun queryStockOpnameProgress(args: JSONObject = JSONObject()): JSONObject {
        val minAbsVar = args.optInt("min_abs_variance", 1).coerceAtLeast(0)
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val offset = args.optInt("offset", 0).coerceAtLeast(0)
        val requestedWarehouse = args.optString("warehouse", "").trim()

        val draft = parseOpnameDraft(snapshot.opnameDraftJson)
        val itemById = snapshot.items.associateBy { it.id }

        data class OpnameRow(
            val item: MasterItemEntity,
            val physical: Int,
            val variance: Int,
            val varianceValueRp: Long,
            val isExtreme: Boolean
        )

        val rows = if (draft != null && draft.countsByItemId.isNotEmpty()) {
            draft.countsByItemId.mapNotNull { (id, physical) ->
                val item = itemById[id] ?: return@mapNotNull null
                val diff = physical - item.stock
                val valRp = diff.toLong() * item.cost.coerceAtLeast(0L)
                val extreme = abs(diff) >= 20 || (item.stock > 0 && abs(diff).toDouble() / item.stock >= 0.5) || abs(valRp) >= 1_000_000L
                OpnameRow(item, physical, diff, valRp, extreme)
            }
        } else {
            snapshot.items.filter { it.stockOpname != 0 && it.stockOpname != it.stock }.map { item ->
                val diff = item.stockOpname - item.stock
                val valRp = diff.toLong() * item.cost.coerceAtLeast(0L)
                val extreme = abs(diff) >= 20 || (item.stock > 0 && abs(diff).toDouble() / item.stock >= 0.5) || abs(valRp) >= 1_000_000L
                OpnameRow(item, item.stockOpname, diff, valRp, extreme)
            }
        }

        val withVariance = rows.filter { abs(it.variance) >= minAbsVar }
            .sortedByDescending { abs(it.variance) }
        val paged = withVariance.drop(offset).take(limit)
        val netUnits = rows.sumOf { it.variance }
        val netValueRp = rows.sumOf { it.varianceValueRp }
        val extremeCount = rows.count { it.isExtreme }

        val arr = JSONArray()
        paged.forEach { row ->
            val conv = conversionsByItemId[row.item.id]?.firstOrNull()
            val unitLabel = row.item.unit.ifBlank { "PCS" }
            val convMissing = (conv != null && conv.isMissing) || (conv == null && isBulkPackagingUnit(unitLabel))
            arr.put(JSONObject().apply {
                put("item_id", row.item.id)
                put("name", row.item.name)
                put("unit", unitLabel)
                put("system_stock", row.item.stock)
                put("physical_stock", row.physical)
                put("variance_qty", row.variance)
                put("variance_value_rp", row.varianceValueRp)
                put("is_extreme_variance", row.isExtreme)
                put(
                    "unit_mode",
                    when {
                        convMissing -> "Konversi belum diatur"
                        conv?.conversionFactor != null -> "1 ${conv.nativeUnit} = ${formatFactor(conv.conversionFactor)} ${conv.baseUnit}"
                        else -> "Single ($unitLabel)"
                    }
                )
            })
        }

        return JSONObject().apply {
            put("session", JSONObject().apply {
                put("session_id", draft?.sessionId ?: "SO-AKTIF")
                put("warehouse", requestedWarehouse.ifBlank { draft?.warehouse ?: snapshot.lookups.defaultWarehouseName().ifBlank { "Semua Gudang" } })
                put("has_active_draft", draft != null && draft.countsByItemId.isNotEmpty())
                put("updated_at_iso", draft?.updatedAtIso ?: snapshot.syncMeta.generatedAtIso)
            })
            put("summary", JSONObject().apply {
                put("total_catalog_skus", snapshot.items.size)
                put("counted_skus", rows.size)
                put("uncounted_skus", (snapshot.items.size - rows.size).coerceAtLeast(0))
                put("variance_sku_count", withVariance.size)
                put("net_variance_units", netUnits)
                put("net_variance_value_rp", netValueRp)
            })
            put("extreme_variance_count", extremeCount)
            put("sample_size_n", rows.size)
            put("variance_items", arr)
        }
    }

    fun querySalesAndMargin(args: JSONObject = JSONObject()): JSONObject {
        val singleDate = args.optString("date_iso", "").trim()
        val resolvedSingleDate = when (singleDate.lowercase()) {
            "today", "hari ini" -> FilterDateUtils.REFERENCE_TODAY_ISO
            "yesterday", "kemarin" -> FilterDateUtils.plusDaysIso(days = -1)
            else -> singleDate
        }
        val dateFrom = args.optString("date_from", "").trim().ifBlank { resolvedSingleDate }
        val dateTo = args.optString("date_to", "").trim().ifBlank { resolvedSingleDate }
        val sortBy = args.optString("sort_by", "revenue_desc").trim()
        val limit = args.optInt("limit", 15).coerceIn(1, 50)

        val activeSales = snapshot.sales.filter { sale ->
            !sale.status.equals("Batal", ignoreCase = true) &&
                (dateFrom.isBlank() || sale.dateIso.isBlank() || sale.dateIso.take(10) >= dateFrom.take(10)) &&
                (dateTo.isBlank() || sale.dateIso.isBlank() || sale.dateIso.take(10) <= dateTo.take(10))
        }
        val itemByNormName = snapshot.items.associateBy { it.name.trim().lowercase() }

        val totalRevenue = activeSales.sumOf { it.total.coerceAtLeast(0L) }
        val totalDiscount = activeSales.sumOf { it.discount.coerceAtLeast(0L) }
        val totalReceivable = activeSales.sumOf { it.remainingBalance }
        val saleReturnsTotal = snapshot.returns
            .filter { it.returnType.equals("SALE", ignoreCase = true) }
            .sumOf { it.total.coerceAtLeast(0L) }

        data class ItemAgg(
            val name: String,
            var qty: Int = 0,
            var revenue: Long = 0L,
            var estCogs: Long = 0L,
            var hasZeroCost: Boolean = false
        )

        val aggMap = linkedMapOf<String, ItemAgg>()
        var totalEstCogs = 0L
        activeSales.forEach { sale ->
            sale.lineItems.forEach { line ->
                val key = line.name.trim().lowercase()
                val master = itemByNormName[key]
                val lineRev = line.resolvedLineTotal ?: ((master?.price ?: 0L) * line.qty)
                val unitCost = master?.cost ?: 0L
                val lineCogs = unitCost * line.qty
                totalEstCogs += lineCogs
                val acc = aggMap.getOrPut(key) { ItemAgg(name = master?.name ?: line.name) }
                acc.qty += line.qty
                acc.revenue += lineRev
                acc.estCogs += lineCogs
                if (unitCost <= 0L) acc.hasZeroCost = true
            }
        }

        val grossProfit = totalRevenue - totalEstCogs
        val marginPct = if (totalRevenue > 0L) (grossProfit.toDouble() / totalRevenue.toDouble()) * 100.0 else 0.0

        val sortedAggs = when (sortBy) {
            "margin_asc" -> aggMap.values.sortedBy { if (it.revenue > 0L) (it.revenue - it.estCogs).toDouble() / it.revenue else 0.0 }
            "margin_desc" -> aggMap.values.sortedByDescending { if (it.revenue > 0L) (it.revenue - it.estCogs).toDouble() / it.revenue else 0.0 }
            "qty_desc" -> aggMap.values.sortedByDescending { it.qty }
            else -> aggMap.values.sortedByDescending { it.revenue }
        }.take(limit)

        val rowsArr = JSONArray()
        sortedAggs.forEach { acc ->
            val profit = acc.revenue - acc.estCogs
            val pct = if (acc.revenue > 0L) (profit.toDouble() / acc.revenue.toDouble()) * 100.0 else 0.0
            rowsArr.put(JSONObject().apply {
                put("name", acc.name)
                put("qty_sold", acc.qty)
                put("revenue_rp", acc.revenue)
                put("est_cogs_rp", acc.estCogs)
                put("est_profit_rp", profit)
                put("margin_pct", String.format(Locale.US, "%.1f", pct).toDouble())
                put("cost_missing_warning", acc.hasZeroCost)
            })
        }

        return JSONObject().apply {
            put("period", if (dateFrom.isNotBlank() || dateTo.isNotBlank()) "${dateFrom.ifBlank { "awal" }} s/d ${dateTo.ifBlank { "hari ini" }}" else "Semua periode tercatat")
            put("summary", JSONObject().apply {
                put("transaction_count", activeSales.size)
                put("total_revenue_rp", totalRevenue)
                put("total_discount_rp", totalDiscount)
                put("total_est_cogs_rp", totalEstCogs)
                put("est_gross_profit_rp", grossProfit)
                put("est_margin_pct", String.format(Locale.US, "%.1f", marginPct).toDouble())
                put("open_receivable_rp", totalReceivable)
                put("sale_returns_rp", saleReturnsTotal)
            })
            put("sample_size_n", activeSales.size)
            put("rows", rowsArr)
        }
    }

    fun queryPurchasingAndSuppliers(args: JSONObject = JSONObject()): JSONObject {
        val status = args.optString("status", "").trim()
        val supQuery = args.optString("supplier_query", "").trim().lowercase()
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val offset = args.optInt("offset", 0).coerceAtLeast(0)

        val filteredPos = snapshot.purchaseOrders.filter { po ->
            val matchStatus = status.isBlank() || po.status.equals(status, ignoreCase = true)
            val matchSup = supQuery.isBlank() || po.supplier.lowercase().contains(supQuery)
            matchStatus && matchSup
        }
        val pagedPos = filteredPos.drop(offset).take(limit)

        val totalSpend = filteredPos.sumOf { it.total.coerceAtLeast(0L) }
        val totalDebt = filteredPos.sumOf { it.remainingDebt }
        val openCount = filteredPos.count { !it.status.equals("Diterima", ignoreCase = true) }

        val ordersArr = JSONArray()
        pagedPos.forEach { po ->
            ordersArr.put(JSONObject().apply {
                put("po_number", po.poNumber)
                put("supplier", po.supplier)
                put("warehouse", po.warehouse.ifBlank { "-" })
                put("date_iso", po.dateIso)
                put("status", po.status)
                put("payment_method", po.paymentMethod)
                put("total_rp", po.total)
                put("remaining_debt_rp", po.remainingDebt)
                put("line_count", po.lineItems.size)
            })
        }

        // Deteksi lonjakan harga beli dibanding HPP master saat ini (>= 15% naik)
        val itemById = snapshot.items.associateBy { it.id }
        val priceAnomalies = JSONArray()
        snapshot.priceHistory.forEach { ph ->
            val master = itemById[ph.itemId] ?: return@forEach
            if (master.cost > 0L && ph.lastUnitPrice > 0L) {
                val deltaPct = ((ph.lastUnitPrice - master.cost).toDouble() / master.cost.toDouble()) * 100.0
                if (abs(deltaPct) >= 15.0) {
                    priceAnomalies.put(JSONObject().apply {
                        put("item_id", ph.itemId)
                        put("item_name", ph.itemName.ifBlank { master.name })
                        put("master_cost_rp", master.cost)
                        put("last_purchase_rp", ph.lastUnitPrice)
                        put("change_pct", String.format(Locale.US, "%+.1f", deltaPct))
                        put("supplier", ph.lastSupplier)
                    })
                }
            }
        }

        // Daftar pemasok tersanitasi (PII disamarkan)
        val suppliersArr = JSONArray()
        snapshot.suppliers.filter { supQuery.isBlank() || it.name.lowercase().contains(supQuery) }
            .take(15)
            .forEach { sup ->
                suppliersArr.put(JSONObject().apply {
                    put("id", sup.id)
                    put("name", sup.name)
                    put("city", sup.city)
                    put("terms", sup.terms)
                    put("debt_rp", sup.debt)
                    put("contact_redacted", redactPhone(sup.contact))
                    put("email_redacted", redactEmail(sup.email))
                })
            }

        return JSONObject().apply {
            put("summary", JSONObject().apply {
                put("total_po_count", filteredPos.size)
                put("open_po_count", openCount)
                put("total_purchase_value_rp", totalSpend)
                put("total_remaining_debt_rp", totalDebt)
                put("supplier_count", snapshot.suppliers.size)
            })
            put("sample_size_n", filteredPos.size)
            put("orders", ordersArr)
            put("suppliers", suppliersArr)
            put("price_anomalies", priceAnomalies)
        }
    }

    fun computeAbcTurnoverAndRop(args: JSONObject = JSONObject()): JSONObject {
        val periodDays = args.optInt("period_days", 30).coerceIn(7, 365)
        val leadTimeDays = args.optInt("lead_time_days", 5).coerceIn(1, 90)
        val safetyFactor = args.optDouble("safety_stock_factor", 0.5).coerceIn(0.1, 2.0)
        val category = args.optString("category", "").trim()
        val limit = args.optInt("limit", 15).coerceIn(1, 50)

        val cutoffIso = FilterDateUtils.plusDaysIso(days = -periodDays)
        val recentSales = snapshot.sales.filter { sale ->
            !sale.status.equals("Batal", ignoreCase = true) &&
                (cutoffIso.isBlank() || sale.dateIso.isBlank() || sale.dateIso >= cutoffIso)
        }

        val qtySoldByNormName = mutableMapOf<String, Int>()
        val revByNormName = mutableMapOf<String, Long>()
        recentSales.forEach { sale ->
            sale.lineItems.forEach { line ->
                val k = line.name.trim().lowercase()
                qtySoldByNormName[k] = (qtySoldByNormName[k] ?: 0) + line.qty
                revByNormName[k] = (revByNormName[k] ?: 0L) + (line.resolvedLineTotal ?: 0L)
            }
        }

        val scopedItems = snapshot.items.filter { item ->
            item.isActive && (category.isBlank() || item.category.equals(category, ignoreCase = true))
        }

        data class AbcRow(
            val item: MasterItemEntity,
            val soldQty: Int,
            val revenue: Long,
            val abcClass: String,
            val turnoverRatio: Double,
            val dailyVelocity: Double,
            val ropQty: Int,
            val suggestedOrderQty: Int
        )

        val scored = scopedItems.map { item ->
            val k = item.name.trim().lowercase()
            val soldQty = qtySoldByNormName[k] ?: 0
            val rev = (revByNormName[k] ?: 0L).takeIf { it > 0L } ?: (soldQty.toLong() * item.price.coerceAtLeast(0L))
            Triple(item, soldQty, rev)
        }.sortedByDescending { it.third }

        val grandRev = scored.sumOf { it.third }.coerceAtLeast(1L)
        var cumulativeRev = 0L
        val computedRows = scored.map { (item, soldQty, rev) ->
            cumulativeRev += rev
            val cumPct = (cumulativeRev.toDouble() / grandRev.toDouble()) * 100.0
            val abcClass = when {
                rev <= 0L -> "C"
                cumPct <= 80.0 -> "A"
                cumPct <= 95.0 -> "B"
                else -> "C"
            }
            val dailyVel = soldQty.toDouble() / periodDays.toDouble()
            val safetyStock = ceil(dailyVel * leadTimeDays * safetyFactor).toInt().coerceAtLeast(item.minStock.coerceAtMost(5))
            val rop = ceil(dailyVel * leadTimeDays).toInt() + safetyStock
            val effectiveThreshold = maxOf(rop, item.minStock)
            val suggestedOrder = if (item.stock <= effectiveThreshold) {
                val targetStock = maxOf(item.maxStock, effectiveThreshold + ceil(dailyVel * leadTimeDays * 2).toInt(), item.reorderQty)
                (targetStock - item.stock.coerceAtLeast(0)).coerceAtLeast(1)
            } else {
                0
            }
            val avgInv = maxOf(1.0, (item.stock.coerceAtLeast(0) + (soldQty / 2.0)))
            val turnover = soldQty.toDouble() / avgInv
            AbcRow(item, soldQty, rev, abcClass, turnover, dailyVel, effectiveThreshold, suggestedOrder)
        }

        val classACount = computedRows.count { it.abcClass == "A" }
        val classBCount = computedRows.count { it.abcClass == "B" }
        val classCCount = computedRows.count { it.abcClass == "C" }
        val needReorder = computedRows.filter { it.suggestedOrderQty > 0 }
            .sortedWith(compareBy<AbcRow> { it.abcClass }.thenByDescending { it.suggestedOrderQty * it.item.cost.coerceAtLeast(1L) })

        val itemsArr = JSONArray()
        computedRows.take(limit).forEach { r ->
            itemsArr.put(JSONObject().apply {
                put("item_id", r.item.id)
                put("name", r.item.name)
                put("unit", r.item.unit.ifBlank { "PCS" })
                put("abc_class", r.abcClass)
                put("stock", r.item.stock)
                put("sold_qty", r.soldQty)
                put("revenue_rp", r.revenue)
                put("turnover_ratio", String.format(Locale.US, "%.2f", r.turnoverRatio).toDouble())
                put("daily_velocity", String.format(Locale.US, "%.2f", r.dailyVelocity).toDouble())
                put("rop_qty", r.ropQty)
                put("suggested_order_qty", r.suggestedOrderQty)
                put("est_order_cost_rp", r.suggestedOrderQty.toLong() * r.item.cost.coerceAtLeast(0L))
            })
        }

        val poLinesArr = JSONArray()
        needReorder.take(10).forEach { r ->
            poLinesArr.put(JSONObject().apply {
                put("item_id", r.item.id)
                put("item_name", r.item.name)
                put("qty", r.suggestedOrderQty)
                put("unit", r.item.unit.ifBlank { "PCS" })
                put("estimated_unit_cost", r.item.cost.coerceAtLeast(0L))
                put("supplier", r.item.supplier)
            })
        }

        return JSONObject().apply {
            put("period_days", periodDays)
            put("lead_time_days", leadTimeDays)
            put("safety_stock_factor", safetyFactor)
            put("abc_summary", JSONObject().apply {
                put("class_a_count", classACount)
                put("class_b_count", classBCount)
                put("class_c_count", classCCount)
                put("skus_below_rop", needReorder.size)
                put("est_total_po_rp", needReorder.sumOf { it.suggestedOrderQty.toLong() * it.item.cost.coerceAtLeast(0L) })
            })
            put("sample_size_n", computedRows.size)
            put("items", itemsArr)
            put("suggested_po_lines", poLinesArr)
        }
    }

    companion object {
        val ALLOWED_TOOLS = listOf(
            "get_current_datetime",
            "search_store_data",
            "query_receivables_payables_and_giro",
            "query_expiring_items",
            "get_sync_and_data_health",
            "query_inventory_and_units",
            "query_stock_opname_progress",
            "query_sales_and_margin",
            "query_purchasing_and_suppliers",
            "compute_abc_turnover_and_rop",
            "fetch_live_store_summary",
            "fetch_live_store_reminders",
            "fetch_live_warehouse_stock_and_card",
            "fetch_live_finance_and_promo",
            "web_search"
        )

        private val BULK_UNITS = setOf("DUS", "BOX", "KARTON", "CTN", "PACK", "PAK", "LUSIN", "LSN", "BAL", "SAK", "SLOP")

        fun isBulkPackagingUnit(unit: String): Boolean = unit.trim().uppercase() in BULK_UNITS

        fun formatFactor(factor: Double): String {
            return if (factor == factor.roundToLong().toDouble()) {
                factor.roundToLong().toString()
            } else {
                String.format(Locale.US, "%.2f", factor)
            }
        }

        fun redactPhone(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            if (digits.length < 6) return if (raw.isBlank()) "-" else "[REDACTED]"
            return "${digits.take(4)}****${digits.takeLast(2)}"
        }

        fun redactEmail(raw: String): String {
            val clean = raw.trim()
            if (clean.isBlank() || !clean.contains("@")) return "-"
            val parts = clean.split("@", limit = 2)
            val prefix = parts[0].take(2)
            return "$prefix***@${parts[1]}"
        }

        fun parseOpnameDraft(rawJson: String): OpnameDraftParsed? {
            if (rawJson.isBlank()) return null
            return runCatching {
                val obj = JSONObject(rawJson)
                val countsObj = obj.optJSONObject("counts") ?: return null
                val counts = linkedMapOf<String, Int>()
                val keys = countsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    counts[k] = countsObj.optInt(k, 0)
                }
                val wh = obj.optString("warehouse", "").ifBlank { "Gudang Aktif" }
                val updated = obj.optString("updatedAtIso", FilterDateUtils.REFERENCE_TODAY_ISO)
                val sid = obj.optString("sessionId", "SO-${FilterDateUtils.REFERENCE_TODAY_ISO}-01")
                OpnameDraftParsed(
                    sessionId = sid,
                    warehouse = wh,
                    countsByItemId = counts,
                    updatedAtIso = updated
                )
            }.getOrNull()
        }
    }
}
