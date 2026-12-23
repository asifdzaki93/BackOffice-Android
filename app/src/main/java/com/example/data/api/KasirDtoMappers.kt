package com.example.data.api

import com.example.data.BilyetGiroEntity
import com.example.data.BulkAttributePatch
import com.example.data.CustomerBulkPatch
import com.example.data.CustomerEntity
import com.example.data.EmployeeBulkPatch
import com.example.data.EmployeeEntity
import com.example.data.LoyaltySettings
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.SupplierEntity
import com.example.data.TransactionReturnEntity
import com.example.ui.FilterDateUtils

/**
 * Pemetaan dua arah antara respons JSON dinamis Kasir API Service (SIMPOS Bridge / Firebird 2.5)
 * dan entitas lokal Room serta Request DTO Swagger v1.
 */
object KasirDtoMappers {

    // ─── Auth & Loyalty Settings ─────────────────────────────────────────────
    fun parseAuthSession(rawJson: String, fallbackUsrId: String): AuthSession? {
        val root = FlexibleJson.extractObject(rawJson) ?: return null
        val userNode = root.obj("user", "profile", "account") ?: root
        val token = root.str("token", "accessToken", "access_token", "jwt", "jwtToken", default = "")
            .ifBlank { userNode.str("token", "accessToken", "jwt", default = "") }
        if (token.isBlank()) return null

        val usrId = userNode.str("usrId", "userId", "username", "kodeKaryawan", default = fallbackUsrId)
            .ifBlank { fallbackUsrId }
        val displayName = userNode.str("namaKaryawan", "nama", "name", "displayName", "fullName", default = usrId)
            .ifBlank { usrId }
        val role = userNode.str("usrLevel", "level", "role", "jabatan", default = "Admin")
            .ifBlank { "Admin" }
        return AuthSession(
            token = token,
            usrId = usrId,
            displayName = displayName,
            role = role
        )
    }

    fun parseLoyaltySettings(rawJson: String): LoyaltySettings? {
        val node = FlexibleJson.extractObject(rawJson, "loyalty", "settings") ?: return null
        if (!node.hasAny("nilaiPoin", "nominalPoin", "aktifLevel", "aktifPromo", "promoVcrAktif")) return null
        return LoyaltySettings(
            poinDariTotalJual = node.bool("poinDariTotalJual", "poin_dari_total_jual", default = true),
            operatorPoin = node.str("operatorPoin", "operator_poin", default = ">=").ifBlank { ">=" },
            nominalPoin = node.lng("nominalPoin", "nominal_poin", default = 10_000L).coerceAtLeast(0L),
            poinBonus = node.int("poinBonus", "poin_bonus", default = 1).coerceAtLeast(0),
            nilaiPoin = node.lng("nilaiPoin", "nilai_poin", default = 100L).coerceAtLeast(0L),
            minBeliVoucher = node.lng("minBeliVoucher", "min_beli_voucher", default = 50_000L).coerceAtLeast(0L),
            promoVcrAktif = node.bool("promoVcrAktif", "promo_vcr_aktif", default = false),
            promoVcrMinTrans = node.lng("promoVcrMinTrans", "promo_vcr_min_trans", default = 100_000L).coerceAtLeast(0L),
            promoVcrNominal = node.lng("promoVcrNominal", "promo_vcr_nominal", default = 10_000L).coerceAtLeast(0L),
            promoVcrMasa = node.int("promoVcrMasa", "promo_vcr_masa", default = 30).coerceAtLeast(1),
            hadiahMember = node.bool("hadiahMember", "hadiah_member", default = false),
            aktifLevel = node.bool("aktifLevel", "aktif_level", default = true),
            hrgLevelDgnPersen = node.bool("hrgLevelDgnPersen", "hrg_level_dgn_persen", default = false),
            aktifPromo = node.bool("aktifPromo", "aktif_promo", default = true),
            ijinUserUpdateDiskon = node.bool("ijinUserUpdateDiskon", "ijin_user_update_diskon", default = false)
        )
    }

    fun toLoyaltySettingsDto(s: LoyaltySettings): LoyaltySettingsDto = LoyaltySettingsDto(
        nilaiPoin = s.nilaiPoin.toDouble(),
        minBeliVoucher = s.minBeliVoucher.toDouble(),
        hadiahMember = if (s.hadiahMember) 1 else 0,
        poinDariTotalJual = if (s.poinDariTotalJual) 1 else 0,
        operatorPoin = s.operatorPoin,
        nominalPoin = s.nominalPoin.toDouble(),
        poinBonus = s.poinBonus,
        aktifLevel = if (s.aktifLevel) 1 else 0,
        hrgLevelDgnPersen = if (s.hrgLevelDgnPersen) 1 else 0,
        ijinUserUpdateDiskon = if (s.ijinUserUpdateDiskon) 1 else 0,
        aktifPromo = if (s.aktifPromo) 1 else 0,
        promoVcrAktif = if (s.promoVcrAktif) 1 else 0,
        promoVcrMinTrans = s.promoVcrMinTrans.toDouble(),
        promoVcrNominal = s.promoVcrNominal.toDouble(),
        promoVcrMasa = s.promoVcrMasa
    )

    // ─── Master Items (Barang) ───────────────────────────────────────────────
    fun parseItems(
        rawJson: String,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): List<MasterItemEntity> {
        return FlexibleJson.extractArray(rawJson, "items", "barang", "products").mapNotNull { n ->
            val id = n.str("kodeBarang", "kode", "plu", "id", default = "")
            val name = n.str("namaBarang", "nama", "name", default = "")
            if (id.isBlank() && name.isBlank()) return@mapNotNull null

            val sku = n.str("barcode", "barcode1", "sku", "kodeCari", "kodeBarang", default = id).ifBlank { id }

            val explicitDivisi = n.str("namaDivisi", "divisiNama", "categoryName", default = "")
            val rawDivisi = n.str("divisi", "kodeDivisi", "kategori", "category", default = "")
            val divisi = when {
                explicitDivisi.isNotBlank() -> lookups.resolveDivisionName(explicitDivisi, fallback = explicitDivisi)
                rawDivisi.isNotBlank() -> lookups.resolveDivisionName(rawDivisi, fallback = rawDivisi)
                else -> "Umum"
            }

            val explicitKelompok = n.str("namaKelompok", "kelompokNama", "groupLabel", default = "")
            val rawKelompok = n.str("kelompok", "kodeKelompok", "groupName", "subKategori", default = "")
            val kelompok = when {
                explicitKelompok.isNotBlank() -> lookups.resolveGroupName(explicitKelompok, fallback = explicitKelompok)
                rawKelompok.isNotBlank() -> lookups.resolveGroupName(rawKelompok, fallback = rawKelompok)
                else -> "Umum"
            }

            val explicitSatuan = n.str("namaSatuan", "satuanNama", default = "")
            val rawSatuan = n.str("satuan", "kodeSatuan", "unit", default = "")
            val satuan = when {
                explicitSatuan.isNotBlank() -> lookups.resolveUnitName(explicitSatuan, fallback = explicitSatuan)
                rawSatuan.isNotBlank() -> lookups.resolveUnitName(rawSatuan, fallback = rawSatuan)
                else -> "PCS"
            }

            val explicitRak = n.str("namaRak", "rakNama", "lokasiNama", default = "")
            val rawRak = n.str("rak", "kodeRak", "rack", "lokasi", default = "")
            val rak = when {
                explicitRak.isNotBlank() -> lookups.resolveRackName(explicitRak, fallback = explicitRak)
                rawRak.isNotBlank() -> lookups.resolveRackName(rawRak, fallback = rawRak)
                else -> "-"
            }

            val explicitPemasok = n.str("namaPemasok", "pemasokNama", "supplierName", default = "")
            val rawPemasok = n.str("pemasok", "kodePemasok", "supplier", default = "")
            val pemasok = when {
                explicitPemasok.isNotBlank() -> lookups.resolveSupplierName(explicitPemasok, fallback = explicitPemasok)
                rawPemasok.isNotBlank() -> lookups.resolveSupplierName(rawPemasok, fallback = rawPemasok)
                else -> "-"
            }

            val rawJenis = n.str("namaJenis", "jenis", "jenisBarang", "itemType", default = "")
            val jenis = lookups.resolveItemTypeName(rawJenis, fallback = "Barang")

            val pricingNode = n.obj("pricing", "harga") ?: n
            MasterItemEntity(
                id = id.ifBlank { sku },
                sku = sku,
                factoryBarcode = n.str("barcode2", "barcodePabrik", "BARCODE2", "BARCODE_PABRIK", "ean", default = ""),
                name = name.ifBlank { id },
                alias = n.str("alias", "namaPendek", default = ""),
                unit = satuan,
                itemType = jenis,
                category = divisi,
                groupName = kelompok,
                rack = rak,
                supplier = pemasok,
                price = n.lng("hrgJual", "hargaJual", "hrgJual1", "levelHrg1", "price", default = 0L).coerceAtLeast(0L),
                cost = n.lng("hrgBeli", "hargaBeli", "hpp", "cost", default = 0L).coerceAtLeast(0L),
                stock = n.int("stok", "stokAkhir", "jmlStok", "qty", "stock", default = 0),
                minStock = n.int("stokMin", "STOK_MIN", "minStok", "minStock", default = 0).coerceAtLeast(0),
                maxStock = n.int("stokMaks", "STOK_MAKS", "stokMax", "maxStok", "maxStock", default = 0).coerceAtLeast(0),
                stockOpname = n.int("stokOpname", "STOK_OPNAME", "opname", default = 0),
                reorderQty = n.int("jmlReorder", "JML_REORDER", "reorderQty", "reorder", default = 0).coerceAtLeast(0),
                margin1 = pricingNode.dbl("margin1", "MARGIN1", default = n.dbl("margin1", "MARGIN1", default = 0.0)),
                priceLevel1 = pricingNode.lng("levelHrg1", "hrgLevel1", "HRGLEVEL1", "LEVEL_HRG1", default = n.lng("levelHrg1", "hrgLevel1", "HRGLEVEL1", default = 0L)),
                margin2 = pricingNode.dbl("margin2", "MARGIN2", default = n.dbl("margin2", "MARGIN2", default = 0.0)),
                priceLevel2 = pricingNode.lng("levelHrg2", "hrgLevel2", "HRGLEVEL2", "LEVEL_HRG2", default = n.lng("levelHrg2", "hrgLevel2", "HRGLEVEL2", default = 0L)),
                margin3 = pricingNode.dbl("margin3", "MARGIN3", default = n.dbl("margin3", "MARGIN3", default = 0.0)),
                priceLevel3 = pricingNode.lng("levelHrg3", "hrgLevel3", "HRGLEVEL3", "LEVEL_HRG3", default = n.lng("levelHrg3", "hrgLevel3", "HRGLEVEL3", default = 0L)),
                tier1Min = pricingNode.int("hrgTingkat1Min", "htingkat1Min", "HTINGKAT1MIN", default = n.int("hrgTingkat1Min", "htingkat1Min", default = 0)),
                tier1Max = pricingNode.int("hrgTingkat1Max", "htingkat1Max", "HTINGKAT1MAX", default = n.int("hrgTingkat1Max", "htingkat1Max", default = 0)),
                tier1Price = pricingNode.lng("hrgTingkat1", "HRGTINGKAT1", default = n.lng("hrgTingkat1", "HRGTINGKAT1", default = 0L)),
                tier2Min = pricingNode.int("hrgTingkat2Min", "htingkat2Min", "HTINGKAT2MIN", default = n.int("hrgTingkat2Min", "htingkat2Min", default = 0)),
                tier2Max = pricingNode.int("hrgTingkat2Max", "htingkat2Max", "HTINGKAT2MAX", default = n.int("hrgTingkat2Max", "htingkat2Max", default = 0)),
                tier2Price = pricingNode.lng("hrgTingkat2", "HRGTINGKAT2", default = n.lng("hrgTingkat2", "HRGTINGKAT2", default = 0L)),
                tier3Min = pricingNode.int("hrgTingkat3Min", "htingkat3Min", "HTINGKAT3MIN", default = n.int("hrgTingkat3Min", "htingkat3Min", default = 0)),
                tier3Max = pricingNode.int("hrgTingkat3Max", "htingkat3Max", "HTINGKAT3MAX", default = n.int("hrgTingkat3Max", "htingkat3Max", default = 0)),
                tier3Price = pricingNode.lng("hrgTingkat3", "HRGTINGKAT3", default = n.lng("hrgTingkat3", "HRGTINGKAT3", default = 0L)),
                isConsignment = n.bool("konsinyasi", "isConsignment", default = false),
                isActive = n.bool("aktif", "isActive", "status", default = true),
                promoQtyNote = n.str("promoNote", "promoQtyNote", "keterangan", default = "")
            )
        }
    }

    fun toUpsertItemRequest(
        e: MasterItemEntity,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): UpsertItemRequest = UpsertItemRequest(
        kodeBarang = e.id.trim(),
        kodeCari = e.sku.trim().ifBlank { e.id.trim() },
        namaBarang = e.name.trim(),
        alias = e.alias.trim().ifBlank { null },
        barcode = e.sku.trim().ifBlank { null },
        barcode2 = e.factoryBarcode.trim().ifBlank { null },
        satuan = lookups.resolveUnitCode(e.unit).ifBlank { e.unit.trim().ifBlank { "PCS" } },
        divisi = e.category.trim().takeIf { it.isNotBlank() }?.let { lookups.resolveDivisionCode(it) },
        kelompok = e.groupName.trim().takeIf { it.isNotBlank() }?.let { lookups.resolveGroupCode(it) },
        pemasok = e.supplier.trim().takeIf { it.isNotBlank() && it != "-" }?.let { lookups.resolveSupplierCode(it) },
        kodeRak = e.rack.trim().takeIf { it.isNotBlank() && it != "-" }?.let { lookups.resolveRackCode(it) },
        jenis = lookups.resolveItemTypeCode(e.itemType).ifBlank { "Barang" },
        jmlReorder = e.reorderQty.coerceAtLeast(0).toDouble(),
        hrgBeli = e.cost.toDouble(),
        margin = if (e.cost > 0L) ((e.price - e.cost).toDouble() / e.cost.toDouble()) * 100.0 else null,
        hrgJual = e.price.toDouble(),
        hpp = e.cost.toDouble(),
        stokMin = e.minStock.coerceAtLeast(0).toDouble(),
        stokMaks = e.maxStock.coerceAtLeast(0).toDouble(),
        keterangan = e.promoQtyNote.trim().ifBlank { null },
        konsinyasi = if (e.isConsignment) 1 else 0,
        aktif = if (e.isActive) 1 else 0
    )

    fun toBulkItemAttributesRequest(
        codes: Set<String>,
        patch: BulkAttributePatch,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): BulkItemAttributesRequest =
        BulkItemAttributesRequest(
            codes = codes.toList(),
            divisi = patch.category?.let { lookups.resolveDivisionCode(it) },
            kelompok = patch.groupName?.let { lookups.resolveGroupCode(it) },
            kodeRak = patch.rack?.let { lookups.resolveRackCode(it) },
            pemasok = patch.supplier?.let { lookups.resolveSupplierCode(it) },
            satuan = patch.unit?.let { lookups.resolveUnitCode(it) },
            jenis = patch.itemType?.let { lookups.resolveItemTypeCode(it) },
            konsinyasi = patch.isConsignment?.let { if (it) 1 else 0 },
            cekFisik = patch.cekFisik?.let { if (it) 1 else 0 },
            stPoin = patch.stPoin?.let { if (it) 1 else 0 },
            dptVoucher = patch.dptVoucher?.let { if (it) 1 else 0 }
        )

    // ─── Master Customers (Pelanggan) ────────────────────────────────────────
    fun parseCustomers(rawJson: String): List<CustomerEntity> {
        return FlexibleJson.extractArray(rawJson, "customers", "pelanggan", "items").mapNotNull { n ->
            val id = n.str("kodePelanggan", "kode", "id", default = "")
            val name = n.str("namaPelanggan", "nama", "name", default = "")
            if (id.isBlank() && name.isBlank()) return@mapNotNull null

            val rawTier = n.str("plevel", "level", "tier", "jenisPelanggan", default = "Level 1").ifBlank { "Level 1" }
            val normalizedTier = if (rawTier.all { it.isDigit() }) "Level $rawTier" else rawTier

            CustomerEntity(
                id = id.ifBlank { name },
                cardBarcode = n.str("kodePelanggan2", "barcode", "noKartu", "cardBarcode", default = ""),
                name = name.ifBlank { id },
                address = n.str("alamat", "address", default = ""),
                city = n.str("kota", "city", default = "-").ifBlank { "-" },
                email = n.str("email", default = ""),
                phone = n.str("noTlp", "telepon", "telp", "phone", "noHp", default = "-").ifBlank { "-" },
                whatsapp = n.str("noHp", "whatsapp", "wa", "noTlp", default = ""),
                tier = normalizedTier,
                points = n.int("poin", "points", "saldoPoin", default = 0),
                creditLimit = n.lng("batasKredit", "limitKredit", "creditLimit", default = 0L).coerceAtLeast(0L),
                balance = n.lng("piutang", "saldoPiutang", "totalPiutang", "sisaPiutang", "balance", default = 0L).coerceAtLeast(0L),
                joinDate = n.isoDate("tglDaftar", "joinDate", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                expiryDate = n.isoDate("expired", "tglExpired", "expiryDate", default = ""),
                birthDate = n.isoDate("tglLahir", "birthDate", default = ""),
                isActive = n.bool("aktif", "isActive", default = true),
                discountEnabled = n.bool("stDiskon", "discountEnabled", default = true),
                pointsEnabled = n.bool("stPoin", "pointsEnabled", default = false)
            )
        }
    }

    fun toUpsertCustomerRequest(e: CustomerEntity): UpsertCustomerRequest = UpsertCustomerRequest(
        kodePelanggan = e.id.trim(),
        namaPelanggan = e.name.trim(),
        kodePelanggan2 = e.cardBarcode.trim().ifBlank { null },
        alamat = e.address.trim().ifBlank { null },
        kota = e.city.trim().takeIf { it.isNotBlank() && it != "-" },
        noTlp = e.phone.trim().takeIf { it.isNotBlank() && it != "-" },
        noHp = e.whatsapp.trim().ifBlank { null },
        email = e.email.trim().ifBlank { null },
        tglLahir = e.birthDate.trim().ifBlank { null },
        batasKredit = e.creditLimit.toDouble(),
        plevel = e.tier.filter { it.isDigit() }.ifBlank { e.tier },
        poin = e.points,
        tglDaftar = e.joinDate.trim().ifBlank { null },
        expired = e.expiryDate.trim().ifBlank { null },
        stPoin = if (e.pointsEnabled) 1 else 0,
        stDiskon = if (e.discountEnabled) 1 else 0,
        aktif = if (e.isActive) 1 else 0
    )

    fun toCustomerBulkOptionsRequest(codes: List<String>, patch: CustomerBulkPatch): CustomerBulkOptionsRequest =
        CustomerBulkOptionsRequest(
            codes = codes,
            plevel = patch.tier?.let { t -> t.filter { it.isDigit() }.ifBlank { t } },
            stPoin = patch.pointsEnabled?.let { if (it) 1 else 0 },
            stDiskon = patch.discountEnabled?.let { if (it) 1 else 0 }
        )

    // ─── Master Suppliers (Pemasok) ──────────────────────────────────────────
    fun parseSuppliers(rawJson: String): List<SupplierEntity> {
        return FlexibleJson.extractArray(rawJson, "suppliers", "pemasok", "items").mapNotNull { n ->
            val id = n.str("kodePemasok", "kode", "id", default = "")
            val name = n.str("namaPemasok", "nama", "name", default = "")
            if (id.isBlank() && name.isBlank()) return@mapNotNull null

            SupplierEntity(
                id = id.ifBlank { name },
                name = name.ifBlank { id },
                address = n.str("alamat", "address", default = ""),
                city = n.str("kota", "city", default = "-").ifBlank { "-" },
                contact = n.str("noTlp", "telepon", "telp", "contact", "noHp", default = "-").ifBlank { "-" },
                whatsapp = n.str("noHp", "whatsapp", "wa", default = ""),
                email = n.str("email", default = ""),
                terms = n.str("termin", "tempo", "terms", default = "Tempo 14 Hari").ifBlank { "Tempo 14 Hari" },
                establishedDate = n.isoDate("tglLahir", "establishedDate", default = ""),
                creditLimit = n.lng("batasKredit", "limitKredit", "creditLimit", default = 0L).coerceAtLeast(0L),
                debt = n.lng("hutang", "saldoHutang", "totalHutang", "sisaHutang", "debt", default = 0L).coerceAtLeast(0L),
                isActive = n.bool("aktif", "isActive", default = true)
            )
        }
    }

    fun toUpsertSupplierRequest(e: SupplierEntity): UpsertSupplierRequest = UpsertSupplierRequest(
        kodePemasok = e.id.trim(),
        namaPemasok = e.name.trim(),
        alamat = e.address.trim().ifBlank { null },
        kota = e.city.trim().takeIf { it.isNotBlank() && it != "-" },
        noTlp = e.contact.trim().takeIf { it.isNotBlank() && it != "-" },
        noHp = e.whatsapp.trim().ifBlank { null },
        email = e.email.trim().ifBlank { null },
        tglLahir = e.establishedDate.trim().ifBlank { null },
        batasKredit = e.creditLimit.toDouble(),
        aktif = if (e.isActive) 1 else 0
    )

    // ─── Master Employees (Karyawan) ─────────────────────────────────────────
    fun parseEmployees(rawJson: String): List<EmployeeEntity> {
        return FlexibleJson.extractArray(rawJson, "employees", "karyawan", "items").mapNotNull { n ->
            val id = n.str("kodeKaryawan", "kode", "id", default = "")
            val name = n.str("namaKaryawan", "nama", "name", default = "")
            if (id.isBlank() && name.isBlank()) return@mapNotNull null

            val komisiVal = n.dbl("komisi", "commissionPct", default = 0.0).coerceAtLeast(0.0)
            val jnsKomisi = n.str("jnsKomisi", "jenisKomisi", "commissionBasis", default = "Per Faktur Jual")
                .ifBlank { "Per Faktur Jual" }

            EmployeeEntity(
                id = id.ifBlank { name },
                name = name.ifBlank { id },
                role = n.str("jabatan", "role", "usrLevel", default = "Kasir").ifBlank { "Kasir" },
                shift = n.str("shift", default = "Pagi").ifBlank { "Pagi" },
                address = n.str("alamat", "address", default = ""),
                city = n.str("kota", "city", default = "-").ifBlank { "-" },
                phone = n.str("noTlp", "telepon", "phone", "noHp", default = ""),
                whatsapp = n.str("noHp", "whatsapp", "wa", default = ""),
                email = n.str("email", default = ""),
                birthDate = n.isoDate("tglLahir", "birthDate", default = ""),
                isActive = n.bool("aktif", "isActive", default = true),
                commissionEnabled = komisiVal > 0.0 || n.bool("stKomisi", "commissionEnabled", default = false),
                commissionBasis = jnsKomisi,
                commissionPct = komisiVal
            )
        }
    }

    fun toUpsertEmployeeRequest(e: EmployeeEntity): UpsertEmployeeRequest = UpsertEmployeeRequest(
        kodeKaryawan = e.id.trim(),
        namaKaryawan = e.name.trim(),
        alamat = e.address.trim().ifBlank { null },
        kota = e.city.trim().takeIf { it.isNotBlank() && it != "-" },
        jabatan = e.role.trim().ifBlank { null },
        noTlp = e.phone.trim().ifBlank { null },
        noHp = e.whatsapp.trim().ifBlank { null },
        email = e.email.trim().ifBlank { null },
        tglLahir = e.birthDate.trim().ifBlank { null },
        jnsKomisi = if (e.commissionEnabled) e.commissionBasis else null,
        komisi = if (e.commissionEnabled) e.commissionPct else 0.0,
        aktif = if (e.isActive) 1 else 0
    )

    fun toEmployeeBulkCommissionRequest(codes: Set<String>, patch: EmployeeBulkPatch): EmployeeBulkCommissionRequest =
        EmployeeBulkCommissionRequest(
            codes = codes.toList(),
            jnsKomisi = if (patch.commissionEnabled == false) "" else patch.commissionBasis,
            komisi = if (patch.commissionEnabled == false) 0.0 else (patch.commissionPct ?: 0.0)
        )

    // ─── Sales & Receivables ─────────────────────────────────────────────────
    data class SalesPaginationMeta(
        val page: Int = 1,
        val total: Int = 0,
        val totalPages: Int = 0,
        val hasMore: Boolean = false
    )

    fun parseSalesPagination(
        salesRawJson: String,
        returnedRows: Int,
        page: Int,
        limit: Int
    ): SalesPaginationMeta {
        val rootObj = FlexibleJson.parseRoot(salesRawJson) as? org.json.JSONObject
        val root = rootObj?.let { JsonNode(it) }
        val meta = root?.obj("meta") ?: root?.obj("pagination") ?: root?.obj("data")
        val total = meta?.int("total", "totalRows", "totalCount", "count", default = -1)
            ?.takeIf { it >= 0 }
            ?: root?.int("total", "totalRows", "totalCount", "count", default = -1)?.takeIf { it >= 0 }
            ?: 0
        val totalPages = meta?.int("totalPages", "pages", "lastPage", default = -1)
            ?.takeIf { it > 0 }
            ?: root?.int("totalPages", "pages", "lastPage", default = -1)?.takeIf { it > 0 }
            ?: if (total > 0 && limit > 0) ((total + limit - 1) / limit) else 0
        val metaHasMore = meta?.str("hasMore", "hasNext", default = "")?.lowercase(java.util.Locale.US)
        val rootHasMore = root?.str("hasMore", "hasNext", default = "")?.lowercase(java.util.Locale.US)
        val explicitHasMore: Boolean? = when (metaHasMore?.ifBlank { rootHasMore }) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
        val hasMore = when {
            explicitHasMore != null -> explicitHasMore && returnedRows > 0
            totalPages > 0 -> page < totalPages && returnedRows > 0
            total > 0 -> (page * limit) < total && returnedRows > 0
            else -> returnedRows >= limit
        }
        return SalesPaginationMeta(
            page = page,
            total = maxOf(total, returnedRows),
            totalPages = totalPages,
            hasMore = hasMore
        )
    }

    fun parseSales(salesRawJson: String, receivablesRawJson: String? = null): List<SaleEntity> {
        val byId = linkedMapOf<String, SaleEntity>()

        FlexibleJson.extractArray(salesRawJson, "sales", "items", "data").forEach { n ->
            val entity = mapSaleNode(n) ?: return@forEach
            byId[entity.id] = entity
        }

        if (!receivablesRawJson.isNullOrBlank()) {
            FlexibleJson.extractArray(receivablesRawJson, "receivables", "piutang", "items", "data").forEach { n ->
                val id = n.str("notrans", "noTrans", "noFaktur", "id", default = "")
                if (id.isBlank()) return@forEach
                val total = n.lng("total", "totalJual", "jmlPiutang", "nominal", "grandTotal", default = 0L)
                val remaining = n.lng("sisa", "sisaPiutang", "remaining", default = -1L)
                val paidRaw = n.lng("dibayar", "terbayar", "jmlBayar", "paid", default = -1L)
                val paid = when {
                    paidRaw >= 0L -> paidRaw
                    remaining >= 0L && total > 0L -> (total - remaining).coerceAtLeast(0L)
                    else -> 0L
                }
                val isLunas = (remaining == 0L && total > 0L) || paid >= total && total > 0L
                val existing = byId[id]
                if (existing != null) {
                    byId[id] = existing.copy(
                        paidAmount = paid.coerceIn(0L, existing.total.coerceAtLeast(total)),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = existing.dueDateIso),
                        status = if (isLunas) "Lunas" else "Belum Lunas"
                    )
                } else {
                    byId[id] = SaleEntity(
                        id = id,
                        customer = n.str("namaPelanggan", "pelanggan", "kodePelanggan", "customer", default = "Umum").ifBlank { "Umum" },
                        cashier = n.str("kasir", "usrId", "operator", "cashier", default = "Kasir").ifBlank { "Kasir" },
                        method = n.str("caraBayar", "metode", "payment", default = "Kredit").ifBlank { "Kredit" },
                        status = if (isLunas) "Lunas" else "Belum Lunas",
                        dateIso = n.isoDate("tglTrans", "tanggal", "tgl", "date", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = ""),
                        notes = n.str("keterangan", "catatan", "notes", default = ""),
                        total = total.coerceAtLeast(0L),
                        paidAmount = paid.coerceIn(0L, total.coerceAtLeast(0L)),
                        discount = n.lng("potongan", "diskon", "discount", default = 0L),
                        tax = n.lng("pajak", "ppn", "tax", default = 0L),
                        itemsSummary = extractItemsSummary(n)
                    )
                }
            }
        }
        return byId.values.toList()
    }

    private fun mapSaleNode(n: JsonNode): SaleEntity? {
        val id = n.str("notrans", "noTrans", "noFaktur", "invoice", "id", default = "")
        if (id.isBlank()) return null

        val total = n.lng("totalAkhir", "grandTotal", "totalNet", "total", "totalJual", "netTotal", default = 0L).coerceAtLeast(0L)
        val remaining = n.lng("sisa", "sisaPiutang", "remainingBalance", default = -1L)
        val rawPaid = n.lng("dibayar", "jmlBayar", "terbayar", "paidAmount", default = -1L)
        val method = n.str("caraBayar", "metodeBayar", "payment", "method", default = "Tunai").ifBlank { "Tunai" }
        val rawStatus = n.str("statusBayar", "paymentStatus", "status", default = "")

        val paid = when {
            remaining >= 0L && total > 0L -> (total - remaining).coerceIn(0L, total)
            rawPaid >= 0L -> rawPaid.coerceAtMost(total.coerceAtLeast(rawPaid))
            rawStatus.contains("belum", true) || rawStatus.contains("unpaid", true) -> 0L
            else -> total
        }
        val status = when {
            rawStatus.contains("batal", true) || rawStatus.contains("void", true) -> "Batal"
            rawStatus.contains("pending", true) -> "Pending"
            rawStatus.contains("belum", true) || rawStatus.contains("unpaid", true) || (total > 0L && paid < total) -> "Belum Lunas"
            else -> "Lunas"
        }

        return SaleEntity(
            id = id,
            customer = n.str("namaPelanggan", "pelanggan", "customer", "kodePelanggan", default = "Umum").ifBlank { "Umum" },
            cashier = n.str("kasir", "namaKasir", "usrId", "operator", "cashier", default = "Kasir").ifBlank { "Kasir" },
            method = method,
            status = status,
            dateIso = n.isoDate("tglTrans", "tanggal", "tgl", "date", "createdAt", default = FilterDateUtils.REFERENCE_TODAY_ISO),
            dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = ""),
            notes = n.str("keterangan", "catatan", "notes", default = ""),
            total = total,
            paidAmount = paid.coerceIn(0L, total),
            discount = n.lng("potongan", "diskon", "totalDiskon", "discount", default = 0L).coerceAtLeast(0L),
            tax = n.lng("pajak", "ppn", "biayaLain", "tax", default = 0L).coerceAtLeast(0L),
            itemsSummary = extractItemsSummary(n)
        )
    }

    fun parseDetailItemsSummary(rawJson: String): String {
        val root = FlexibleJson.extractObject(rawJson)
        val arr = root?.array("items", "details", "detail", "barang", "lines")
            ?.takeIf { it.isNotEmpty() }
            ?: FlexibleJson.extractArray(rawJson, "items", "details", "detail", "lines")
        if (arr.isEmpty()) return ""
        return arr.mapNotNull { item ->
            val name = item.str("namaBarang", "nama", "name", "kodeBarang", default = "")
            if (name.isBlank()) return@mapNotNull null
            val qty = item.int("qty", "jml", "jumlah", "quantity", default = 1).coerceAtLeast(1)
            "${qty}x $name"
        }.joinToString("||")
    }

    private fun extractItemsSummary(node: JsonNode): String {
        val arr = node.array("items", "details", "detail", "lines")
        if (arr.isNotEmpty()) {
            return arr.mapNotNull { item ->
                val name = item.str("namaBarang", "nama", "name", "kodeBarang", default = "")
                if (name.isBlank()) return@mapNotNull null
                val qty = item.int("qty", "jml", "jumlah", default = 1).coerceAtLeast(1)
                "${qty}x $name"
            }.joinToString("||")
        }
        val direct = node.str("itemsSummary", "ringkasanItem", "ringkasan", default = "")
        if (direct.isNotBlank()) return direct
        val itemCount = node.int("itemCount", "jmlItem", "totalItem", default = 0)
        return if (itemCount > 0) "${itemCount}x Item Transaksi" else ""
    }

    // ─── Purchase Orders & Payables ──────────────────────────────────────────
    data class PurchasingSummaryMeta(
        val total: Int = 0,
        val totalBeli: Long = 0L,
        val poCount: Int = 0,
        val poTotal: Long = 0L,
        val receivedCount: Int = 0,
        val receivedTotal: Long = 0L,
        val totalHutang: Long = 0L,
        val isFromServer: Boolean = false
    )

    fun parsePurchasingMeta(rawJson: String): PurchasingSummaryMeta? {
        val rootObj = FlexibleJson.parseRoot(rawJson) as? org.json.JSONObject ?: return null
        val meta = JsonNode(rootObj).obj("meta") ?: return null
        val poCount = meta.int("poCount", "poAktifCount", default = 0).coerceAtLeast(0)
        val poTotal = meta.lng("poTotal", "poAktifTotal", default = 0L).coerceAtLeast(0L)
        val receivedCount = meta.int("receivedCount", "diterimaCount", default = 0).coerceAtLeast(0)
        val receivedTotal = meta.lng("receivedTotal", "diterimaTotal", default = 0L).coerceAtLeast(0L)
        val total = meta.int("total", default = poCount + receivedCount).coerceAtLeast(0)
        val totalBeli = meta.lng("totalBeli", default = poTotal + receivedTotal).coerceAtLeast(0L)
        val totalHutang = meta.lng("totalHutang", default = 0L).coerceAtLeast(0L)
        return PurchasingSummaryMeta(
            total = total,
            totalBeli = totalBeli,
            poCount = poCount,
            poTotal = poTotal,
            receivedCount = receivedCount,
            receivedTotal = receivedTotal,
            totalHutang = totalHutang,
            isFromServer = true
        )
    }

    fun parsePurchaseOrders(
        receiptsRawJson: String,
        payablesRawJson: String? = null,
        pendingPosRawJson: String? = null,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): List<PurchaseOrderEntity> {
        val byNo = linkedMapOf<String, PurchaseOrderEntity>()

        fun parseReceiptNode(n: JsonNode, forcePending: Boolean): PurchaseOrderEntity? {
            val poNo = n.str("notrans", "noTrans", "poNumber", "noFaktur", "id", default = "")
            if (poNo.isBlank()) return null

            val total = n.lng(
                "totalTrans", "totalAkhir", "grandTotal", "totalBeli", "total", "netTotal", "jmlBayar",
                default = 0L
            ).coerceAtLeast(0L)
            val remaining = n.lng("sisa", "sisaHutang", "remainingDebt", default = -1L)
            val rawPaid = n.lng("jmlBayar", "dibayar", "terbayar", "paidAmount", default = -1L)
            val rawStatus = n.str("status", "statusPo", "jenis", default = "")
            val hasStatusBeli = n.hasAny("statusBeli")
            val isNullStatusBeli = !hasStatusBeli &&
                (n.raw.has("STATUS_BELI") || n.raw.has("status_beli") || n.raw.has("statusBeli"))
            val isOrderOnly = n.bool("isOrderOnly", "isOrder", default = false) ||
                rawStatus.contains("order", true) || rawStatus.contains("menunggu", true) || rawStatus.contains("pending", true)

            val status = when {
                hasStatusBeli -> if (n.int("statusBeli", default = 0) == 1) "Diterima" else "Menunggu"
                isNullStatusBeli -> "Menunggu"
                forcePending -> "Menunggu"
                rawStatus.contains("kirim", true) -> "Dikirim"
                isOrderOnly -> "Menunggu"
                else -> "Diterima"
            }
            val isPaidFlag = n.hasAny("statusTerbayar") && n.int("statusTerbayar", default = 0) == 1
            val paid = when {
                status != "Diterima" -> 0L
                remaining >= 0L && total > 0L -> (total - remaining).coerceIn(0L, total)
                rawPaid >= 0L -> rawPaid.coerceIn(0L, total)
                isPaidFlag -> total
                else -> 0L
            }
            val defaultMethod = if (status == "Diterima") "Tunai" else "Belum GRN"
            val paymentMethod = n.str("caraBayar", "metode", "paymentMethod", default = defaultMethod)
                .ifBlank { defaultMethod }
            val noFaktur = n.str("noFaktur", default = "")
            val keterangan = n.str("keterangan", "catatan", "notes", default = "")
            val notes = when {
                keterangan.isNotBlank() -> keterangan
                noFaktur.isNotBlank() -> "Faktur: $noFaktur"
                else -> ""
            }

            val rawSup = n.str("namaPemasok", "pemasok", "supplier", "kodePemasok", default = "")
            val rawWh = n.str("namaGudang", "gudang", "kodeGudang", "warehouse", default = "")
            return PurchaseOrderEntity(
                poNumber = poNo,
                supplier = lookups.resolveSupplierName(rawSup, fallback = "Pemasok"),
                warehouse = lookups.resolveWarehouseName(rawWh, fallback = "Gudang Utama"),
                eta = n.str("eta", "tglJatuhTempo", default = if (status == "Diterima") "Diterima" else "Menunggu GRN").ifBlank { "-" },
                dateIso = n.isoDate("tglTrans", "tanggal", "tgl", "date", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = ""),
                paymentMethod = paymentMethod,
                notes = notes,
                total = total,
                paidAmount = paid,
                status = status,
                itemsSummary = extractItemsSummary(n)
            )
        }

        FlexibleJson.extractArray(receiptsRawJson, "receipts", "orders", "purchases", "items", "data").forEach { n ->
            val entity = parseReceiptNode(n, forcePending = false) ?: return@forEach
            byNo[entity.poNumber] = entity
        }

        if (!pendingPosRawJson.isNullOrBlank()) {
            FlexibleJson.extractArray(pendingPosRawJson, "receipts", "orders", "purchases", "items", "data").forEach { n ->
                val entity = parseReceiptNode(n, forcePending = true) ?: return@forEach
                byNo.putIfAbsent(entity.poNumber, entity)
            }
        }

        if (!payablesRawJson.isNullOrBlank()) {
            FlexibleJson.extractArray(payablesRawJson, "payables", "hutang", "items", "data").forEach { n ->
                val poNo = n.str("notrans", "noTrans", "poNumber", "noFaktur", "id", default = "")
                if (poNo.isBlank()) return@forEach
                val total = n.lng("totalTrans", "total", "totalBeli", "jmlHutang", "nominal", default = 0L).coerceAtLeast(0L)
                val remaining = n.lng("sisa", "sisaHutang", "remaining", default = -1L)
                val rawPaid = n.lng("dibayar", "terbayar", "jmlBayar", "paid", default = -1L)
                val paid = when {
                    rawPaid >= 0L -> rawPaid
                    remaining >= 0L && total > 0L -> (total - remaining).coerceAtLeast(0L)
                    else -> 0L
                }
                val existing = byNo[poNo]
                if (existing != null) {
                    byNo[poNo] = existing.copy(
                        paidAmount = paid.coerceIn(0L, existing.total.coerceAtLeast(total)),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = existing.dueDateIso),
                        status = "Diterima"
                    )
                } else {
                    val rawPaySup = n.str("namaPemasok", "pemasok", "kodePemasok", "supplier", default = "")
                    val rawPayWh = n.str("namaGudang", "gudang", "kodeGudang", default = "")
                    byNo[poNo] = PurchaseOrderEntity(
                        poNumber = poNo,
                        supplier = lookups.resolveSupplierName(rawPaySup, fallback = "Pemasok"),
                        warehouse = lookups.resolveWarehouseName(rawPayWh, fallback = "Gudang Utama"),
                        eta = "Diterima",
                        dateIso = n.isoDate("tglTrans", "tanggal", "tgl", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", default = ""),
                        paymentMethod = n.str("caraBayar", default = "Tempo").ifBlank { "Tempo" },
                        notes = n.str("keterangan", default = ""),
                        total = total,
                        paidAmount = paid.coerceIn(0L, total),
                        status = "Diterima",
                        itemsSummary = extractItemsSummary(n)
                    )
                }
            }
        }
        return byNo.values.toList()
    }

    // ─── Returns & Bilyet Giro ───────────────────────────────────────────────
    fun parseReturns(rawJson: String, returnType: String): List<TransactionReturnEntity> {
        return FlexibleJson.extractArray(rawJson, "returns", "retur", "items", "data").mapIndexedNotNull { idx, n ->
            val id = n.str("notrans", "noTrans", "noRetur", "id", default = "").ifBlank {
                "${if (returnType == "SALE") "RJ" else "RB"}-${idx + 1}"
            }
            val ref = n.str("noRefPenjualan", "noRefPembelian", "noRef", "refNumber", default = "-")
            val party = n.str("namaPelanggan", "namaPemasok", "pelanggan", "pemasok", "partyName", default = "Umum").ifBlank { "Umum" }
            val total = n.lng("total", "totalRetur", "subtotal", "nominal", default = 0L).coerceAtLeast(0L)
            TransactionReturnEntity(
                id = id,
                returnType = returnType,
                refNumber = ref,
                partyName = party,
                dateIso = n.isoDate("tglTrans", "tanggal", "tgl", "date", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                reason = n.str("keterangan", "alasan", "reason", default = "Retur transaksi").ifBlank { "Retur transaksi" },
                itemsSummary = extractItemsSummary(n),
                total = total,
                status = n.str("status", default = "Selesai").ifBlank { "Selesai" }
            )
        }
    }

    fun parseGiros(rawJson: String): List<BilyetGiroEntity> {
        return FlexibleJson.extractArray(rawJson, "giros", "giro", "items", "data").mapNotNull { n ->
            val noBg = n.str("noBg", "giroNumber", "noGiro", "id", default = "")
            if (noBg.isBlank()) return@mapNotNull null
            val rawStatus = n.str("status", "statusCair", default = "")
            val status = when {
                rawStatus.contains("tolak", true) || rawStatus.contains("reject", true) -> "Tolak"
                rawStatus.contains("cair", true) && !rawStatus.contains("belum", true) && !rawStatus.contains("menunggu", true) -> "Cair"
                n.bool("sudahCair", "cair", default = false) -> "Cair"
                else -> "Menunggu Cair"
            }
            BilyetGiroEntity(
                giroNumber = noBg,
                bankName = n.str("namaBank", "bank", "bankName", default = "Bank").ifBlank { "Bank" },
                supplier = n.str("namaPemasok", "pemasok", "supplier", default = "Pemasok").ifBlank { "Pemasok" },
                refPoNumber = n.str("noRef", "refPoNumber", "notrans", default = "-").ifBlank { "-" },
                issueDateIso = n.isoDate("tglTerbit", "tglTrans", "tanggal", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                dueDateIso = n.isoDate("jatuhTempo", "tglJatuhTempo", "dueDate", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                amount = n.lng("jmlBg", "nominal", "amount", "nilai", default = 0L).coerceAtLeast(0L),
                status = status,
                notes = n.str("keterangan", "notes", default = "")
            )
        }
    }
}
