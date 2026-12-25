package com.example.data.api

import com.example.data.BilyetGiroEntity
import com.example.data.BulkAttributePatch
import com.example.data.CustomerBulkPatch
import com.example.data.CustomerEntity
import com.example.data.EmployeeBulkPatch
import com.example.data.EmployeeEntity
import com.example.data.InstallmentPaymentEntity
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
                factoryBarcode = n.str(
                    "barcode2", "barcodePabrik", "BARCODE2", "BARCODE_PABRIK",
                    "ean", "EAN", "sBarcode", "S_BARCODE", "barcodeSatuan", "BARCODE_SATUAN",
                    "barcodeDus", "barcodeBox",
                    default = ""
                ),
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
                promoQtyNote = n.str("promoNote", "promoQtyNote", "keterangan", default = ""),
                createdAtIso = n.isoDateTime(
                    "tglInput", "TGL_INPUT", "tanggalInput", "createdAt", "CREATED_AT",
                    "tglBuat", "TGL_BUAT", "tglEntry", "TGL_ENTRY", "tglDaftar", "TGL_DAFTAR",
                    "inputDate", "dateCreated", "tglUpdate", "TGL_UPDATE", "updatedAt", "UPDATED_AT",
                    default = ""
                )
            )
        }
    }

    fun toUpsertItemRequest(
        e: MasterItemEntity,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): UpsertItemRequest {
        val safeCode = e.id.trim().take(20)
        val safeCari = e.sku.trim().ifBlank { safeCode }.take(20)
        val safeMargin = if (e.cost > 0L && e.price >= e.cost && e.price > 0L) {
            val rawPct = ((e.price - e.cost).toDouble() / e.cost.toDouble()) * 100.0
            if (rawPct.isFinite() && rawPct in 0.0..999.99) {
                kotlin.math.round(rawPct * 100.0) / 100.0
            } else {
                null
            }
        } else {
            null
        }
        return UpsertItemRequest(
            kodeBarang = safeCode,
            kodeCari = safeCari,
            namaBarang = e.name.trim().take(60),
            alias = e.alias.trim().take(30).ifBlank { null },
            barcode = e.sku.trim().take(20).ifBlank { null },
            barcode2 = e.factoryBarcode.trim().take(20).ifBlank { null },
            satuan = lookups.resolveUnitCode(e.unit).ifBlank { e.unit.trim().ifBlank { "PCS" } },
            divisi = e.category.trim().takeIf { it.isNotBlank() }?.let { lookups.resolveDivisionCode(it) },
            kelompok = e.groupName.trim().takeIf { it.isNotBlank() }?.let { lookups.resolveGroupCode(it) },
            pemasok = e.supplier.trim().takeIf { it.isNotBlank() && it != "-" }?.let { lookups.resolveSupplierCode(it) },
            kodeRak = e.rack.trim().takeIf { it.isNotBlank() && it != "-" }?.let { lookups.resolveRackCode(it) },
            jenis = lookups.resolveItemTypeCode(e.itemType).ifBlank { "Barang" },
            jmlReorder = e.reorderQty.coerceAtLeast(0).toDouble(),
            hrgBeli = e.cost.toDouble(),
            margin = safeMargin,
            hrgJual = e.price.toDouble(),
            hpp = e.cost.toDouble(),
            stokMin = e.minStock.coerceAtLeast(0).toDouble(),
            stokMaks = e.maxStock.coerceAtLeast(0).toDouble(),
            keterangan = e.promoQtyNote.trim().take(120).ifBlank { null },
            konsinyasi = if (e.isConsignment) 1 else 0,
            aktif = if (e.isActive) 1 else 0
        )
    }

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
        tglLahir = FlexibleJson.toIsoDateTimeOrNull(e.birthDate),
        batasKredit = e.creditLimit.toDouble(),
        plevel = e.tier.filter { it.isDigit() }.ifBlank { e.tier },
        poin = e.points,
        tglDaftar = FlexibleJson.toIsoDateTimeOrNull(e.joinDate),
        expired = FlexibleJson.toIsoDateTimeOrNull(e.expiryDate),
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
                terms = n.str("termin", "tempo", "terms", default = "Tunai").ifBlank { "Tunai" },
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
        tglLahir = FlexibleJson.toIsoDateTimeOrNull(e.establishedDate),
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
        tglLahir = FlexibleJson.toIsoDateTimeOrNull(e.birthDate),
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
    enum class PaymentBucket { CASH, NON_CASH, CREDIT }

    fun classifyPaymentMethod(rawMethod: String): PaymentBucket {
        val m = rawMethod.trim().lowercase(java.util.Locale.US)
        if (m.isEmpty()) return PaymentBucket.CASH
        return when {
            m.contains("non-tunai") || m.contains("non tunai") || m.contains("nontunai") ||
                m.contains("kartu kredit") || m.contains("credit card") || m.contains("kartu debit") ||
                m.contains("qris") || m.contains("transfer") || m == "tf" || m.contains(" tf") || m.contains("tf ") ||
                m.contains("debit") || m.contains("edc") || m.contains("kartu") || m.contains("card") ||
                m.contains("ewallet") || m.contains("e-wallet") || m.contains("ovo") || m.contains("gopay") ||
                m.contains("dana") || m.contains("shopee") || m.contains("linkaja") || m.contains("va ") ||
                m.contains("bca") || m.contains("bri") || m.contains("bni") || m.contains("mandiri") -> PaymentBucket.NON_CASH
            m.contains("kredit") || m.contains("credit") || m.contains("tempo") ||
                m.contains("piutang") || m.contains("hutang") || m.contains("bon") || m.contains("cicil") -> PaymentBucket.CREDIT
            m.contains("tunai") || m.contains("cash") -> PaymentBucket.CASH
            else -> PaymentBucket.NON_CASH
        }
    }

    fun matchesMethodFilter(rawMethod: String, filter: String): Boolean {
        if (filter == "Semua" || filter.isBlank()) return true
        return when (filter) {
            "Tunai" -> classifyPaymentMethod(rawMethod) == PaymentBucket.CASH
            "Non-Tunai" -> classifyPaymentMethod(rawMethod) == PaymentBucket.NON_CASH
            "Kredit" -> classifyPaymentMethod(rawMethod) == PaymentBucket.CREDIT
            else -> rawMethod.contains(filter, ignoreCase = true)
        }
    }

    data class SalesSummaryMeta(
        val totalCount: Int = 0,
        val totalRevenue: Long = 0L,
        val cashCount: Int? = null,
        val cashTotal: Long? = null,
        val nonCashCount: Int? = null,
        val nonCashTotal: Long? = null,
        val creditCount: Int? = null,
        val creditTotal: Long? = null,
        val hasPaymentBreakdown: Boolean = false,
        val openReceivablesCount: Int = 0,
        val openReceivablesTotal: Long = 0L,
        val isFromServer: Boolean = false
    )

    data class SalesPaginationMeta(
        val page: Int = 1,
        val total: Int = 0,
        val totalPages: Int = 0,
        val hasMore: Boolean = false
    )

    fun parseSalesSummaryMeta(
        salesRawJson: String,
        dashboardRawJson: String? = null,
        receivablesRawJson: String? = null,
        salesByPaymentRawJson: String? = null
    ): SalesSummaryMeta {
        val dashMetrics = dashboardRawJson?.takeIf { it.isNotBlank() }
            ?.let { HomeDashboardParser.parseDashboardSummary(it) }

        val rootObj = FlexibleJson.parseRoot(salesRawJson) as? org.json.JSONObject
        val root = rootObj?.let { JsonNode(it) }
        val meta = root?.obj("meta") ?: root?.obj("summary") ?: root?.obj("pagination")

        val metaTotalCount = meta?.int("total", "totalRows", "totalCount", "count", default = -1)
            ?.takeIf { it >= 0 }
            ?: root?.int("total", "totalRows", "totalCount", "count", default = -1)?.takeIf { it >= 0 }
            ?: 0
        val metaRevenue = meta?.lng(
            "totalOmzet", "totalPenjualan", "totalSales", "totalRevenue", "omzet", "grandTotal", "totalNet",
            default = -1L
        )?.takeIf { it >= 0L }
            ?: root?.lng(
                "totalOmzet", "totalPenjualan", "totalSales", "totalRevenue", "omzet",
                default = -1L
            )?.takeIf { it >= 0L }
            ?: 0L

        var payCashCount = 0
        var payCashTotal = 0L
        var payNonCashCount = 0
        var payNonCashTotal = 0L
        var payCreditCount = 0
        var payCreditTotal = 0L
        var payTotalCount = 0
        var payTotalRevenue = 0L
        var hasPaymentRows = false

        if (!salesByPaymentRawJson.isNullOrBlank()) {
            val paymentRows = FlexibleJson.extractArray(
                salesByPaymentRawJson,
                "items", "rows", "data", "records", "payments"
            )
            if (paymentRows.isNotEmpty()) {
                hasPaymentRows = true
                paymentRows.forEach { n ->
                    val method = n.str(
                        "caraBayar", "metode", "metodeBayar", "payment", "paymentMethod", "jenis", "nama", "label",
                        default = "Tunai"
                    )
                    val amount = n.lng(
                        "omzet", "omzetBersih", "totalJual", "penjualan", "netRevenue", "total",
                        "nilaiJual", "nilai", "nominal", "totalBayar",
                        default = 0L
                    ).coerceAtLeast(0L)
                    val count = n.int(
                        "jmlTrans", "jumlahTransaksi", "totalTransaksi", "txCount", "transaksi",
                        "totalStruk", "notaCount", "jmlNota", "jumlahNota", "totalNota",
                        "jmlTrx", "trxCount", "jumlahTrans", "transaksiCount", "jumlah", "jml",
                        "qty", "count",
                        default = 0
                    ).coerceAtLeast(0)
                    payTotalCount += count
                    payTotalRevenue += amount
                    when (classifyPaymentMethod(method)) {
                        PaymentBucket.CASH -> {
                            payCashCount += count
                            payCashTotal += amount
                        }
                        PaymentBucket.NON_CASH -> {
                            payNonCashCount += count
                            payNonCashTotal += amount
                        }
                        PaymentBucket.CREDIT -> {
                            payCreditCount += count
                            payCreditTotal += amount
                        }
                    }
                }
            }
        }

        val metaCashCount = meta?.int("cashCount", "tunaiCount", "jmlTunai", default = -1)?.takeIf { it >= 0 }
        val metaCashTotal = meta?.lng("cashTotal", "tunaiTotal", "totalTunai", default = -1L)?.takeIf { it >= 0L }
        val metaNonCashCount = meta?.int("nonCashCount", "nonTunaiCount", "jmlNonTunai", default = -1)?.takeIf { it >= 0 }
        val metaNonCashTotal = meta?.lng("nonCashTotal", "nonTunaiTotal", "totalNonTunai", default = -1L)?.takeIf { it >= 0L }

        val finalCashCount = if (hasPaymentRows) payCashCount else metaCashCount
        val finalCashTotal = if (hasPaymentRows) payCashTotal else metaCashTotal
        val finalNonCashCount = if (hasPaymentRows) payNonCashCount else metaNonCashCount
        val finalNonCashTotal = if (hasPaymentRows) payNonCashTotal else metaNonCashTotal
        val finalCreditCount = if (hasPaymentRows) payCreditCount else null
        val finalCreditTotal = if (hasPaymentRows) payCreditTotal else null
        val hasCompleteMetaPair = metaCashCount != null && metaCashTotal != null && metaNonCashCount != null && metaNonCashTotal != null
        val hasBreakdown = hasPaymentRows || hasCompleteMetaPair

        var openRecCount = 0
        var openRecTotal = 0L
        if (!receivablesRawJson.isNullOrBlank()) {
            FlexibleJson.extractArray(receivablesRawJson, "receivables", "piutang", "items", "data").forEach { n ->
                val total = n.lng("totalAkhir", "grandTotal", "totalNet", "total", "totalJual", "jmlPiutang", "nominal", default = 0L).coerceAtLeast(0L)
                val (paid, status) = resolveSalePaymentAndStatus(n, total)
                val remaining = if (status == "Batal" || status == "Lunas") 0L else (total - paid).coerceAtLeast(0L)
                if (remaining > 0L) {
                    openRecCount += 1
                    openRecTotal += remaining
                }
            }
        }

        val resolvedCount = maxOf(metaTotalCount, dashMetrics?.txCount ?: 0, payTotalCount)
        val resolvedRevenue = maxOf(metaRevenue, dashMetrics?.revenue ?: 0L, payTotalRevenue)
        val hasServerInfo = metaTotalCount > 0 || metaRevenue > 0L || dashMetrics != null ||
            hasPaymentRows || !receivablesRawJson.isNullOrBlank()

        return SalesSummaryMeta(
            totalCount = resolvedCount,
            totalRevenue = resolvedRevenue,
            cashCount = finalCashCount,
            cashTotal = finalCashTotal,
            nonCashCount = finalNonCashCount,
            nonCashTotal = finalNonCashTotal,
            creditCount = finalCreditCount,
            creditTotal = finalCreditTotal,
            hasPaymentBreakdown = hasBreakdown,
            openReceivablesCount = openRecCount,
            openReceivablesTotal = openRecTotal,
            isFromServer = hasServerInfo
        )
    }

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
                val total = n.lng("totalAkhir", "grandTotal", "totalNet", "total", "totalJual", "jmlPiutang", "nominal", default = 0L).coerceAtLeast(0L)
                val (paid, status) = resolveSalePaymentAndStatus(n, total)
                val existing = byId[id]
                if (existing != null) {
                    val effectiveTotal = existing.total.coerceAtLeast(total)
                    // Jangan timpa transaksi non-tunai/lunas (STATUS_TERBAYAR=1 atau SISA_KREDIT=0) menjadi Belum Lunas
                    if (existing.status == "Lunas" && existing.remainingBalance == 0L && status == "Belum Lunas" && !existing.method.contains("Kredit", true) && !existing.method.contains("Tempo", true)) {
                        return@forEach
                    }
                    byId[id] = existing.copy(
                        paidAmount = paid.coerceIn(0L, effectiveTotal),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = existing.dueDateIso),
                        status = status
                    )
                } else {
                    byId[id] = SaleEntity(
                        id = id,
                        customer = n.str("namaPelanggan", "pelanggan", "kodePelanggan", "customer", default = "Umum").ifBlank { "Umum" },
                        cashier = n.str("kasir", "usrId", "operator", "cashier", default = "Kasir").ifBlank { "Kasir" },
                        method = n.str("caraBayar", "metode", "payment", default = "Kredit").ifBlank { "Kredit" },
                        status = status,
                        dateIso = n.isoDate("tglTrans", "tanggal", "tgl", "date", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = ""),
                        notes = n.str("keterangan", "catatan", "notes", default = ""),
                        total = total,
                        paidAmount = paid.coerceIn(0L, total),
                        discount = n.lng("potongan", "diskon", "discount", default = 0L),
                        tax = n.lng("pajak", "ppn", "tax", default = 0L),
                        itemsSummary = extractItemsSummary(n)
                    )
                }
            }
        }
        return byId.values.toList()
    }

    /**
     * Menghitung nominal dibayar efektif dan status lunas penjualan secara konsisten dengan
     * aturan Firebird `DATA.FDB` / `KasirApiService` (commit de7a8f4):
     * - Jika `STATUS_TERBAYAR = 1` → sisa kredit 0, status Lunas, dibayar = total.
     * - Nilai non-tunai (`NILAI_KARTU` QRIS/kartu + `NILAI_VOUCHER` + `NILAI_POIN`) ikut dihitung
     *   sebagai pengurang saldo walaupun `JML_BAYAR = 0`.
     * - Membaca `SISA_KREDIT` / `sisaKredit` / `sisaPiutang` / `sisa`.
     */
    internal fun resolveSalePaymentAndStatus(n: JsonNode, total: Long): Pair<Long, String> {
        val safeTotal = total.coerceAtLeast(0L)
        val rawStatus = n.str("statusBayar", "paymentStatus", "status", default = "")
        val hasStatusTerbayar = n.hasAny("statusTerbayar", "STATUS_TERBAYAR", "isPaid", "lunas")
        val statusTerbayar = hasStatusTerbayar && n.bool("statusTerbayar", "STATUS_TERBAYAR", "isPaid", "lunas", default = false)

        val remaining = n.lng(
            "sisaKredit", "SISA_KREDIT", "sisa", "sisaPiutang", "remainingBalance", "remaining",
            default = -1L
        )
        val totalKredit = n.lng("totalKredit", "TOTAL_KREDIT", default = -1L)
        val rawPaid = n.lng("dibayar", "jmlBayar", "JML_BAYAR", "terbayar", "paidAmount", "paid", default = -1L)
        val nilaiKartu = n.lng("nilaiKartu", "NILAI_KARTU", default = 0L).coerceAtLeast(0L)
        val nilaiVoucher = n.lng("nilaiVoucher", "NILAI_VOUCHER", default = 0L).coerceAtLeast(0L)
        val nilaiPoin = n.lng("nilaiPoin", "NILAI_POIN", default = 0L).coerceAtLeast(0L)
        val nonCashPaid = nilaiKartu + nilaiVoucher + nilaiPoin
        val hasAnyPaymentField = rawPaid >= 0L || nonCashPaid > 0L

        val isVoid = rawStatus.contains("batal", true) || rawStatus.contains("void", true)
        val isPending = rawStatus.contains("pending", true)
        val isExplicitUnpaid = rawStatus.contains("belum", true) || rawStatus.contains("unpaid", true)
        val isExplicitPaid = !isExplicitUnpaid && (
            rawStatus.contains("lunas", true) || rawStatus.contains("paid", true)
        )

        val paid = when {
            isVoid -> 0L
            statusTerbayar -> safeTotal
            remaining == 0L && safeTotal > 0L -> safeTotal
            remaining > 0L && safeTotal > 0L -> {
                val byRemaining = (safeTotal - remaining).coerceIn(0L, safeTotal)
                val byComponents = if (hasAnyPaymentField) {
                    (rawPaid.coerceAtLeast(0L) + nonCashPaid).coerceIn(0L, safeTotal)
                } else {
                    0L
                }
                // Jika server mengirim SISA_KREDIT > 0 (mis. transaksi kredit), utamakan saldo resmi server
                // kecuali non-tunai (QRIS/kartu/voucher/poin) ternyata sudah menutup penuh total nota.
                if (byComponents >= safeTotal && safeTotal > 0L) safeTotal else byRemaining
            }
            hasAnyPaymentField -> {
                val combined = (rawPaid.coerceAtLeast(0L) + nonCashPaid).coerceIn(0L, safeTotal)
                if (combined == 0L && totalKredit > 0L && safeTotal > 0L) {
                    (safeTotal - totalKredit).coerceIn(0L, safeTotal)
                } else if (combined == 0L && isExplicitPaid && safeTotal > 0L) {
                    safeTotal
                } else {
                    combined
                }
            }
            totalKredit == 0L && safeTotal > 0L -> safeTotal
            totalKredit > 0L && safeTotal > 0L -> (safeTotal - totalKredit).coerceIn(0L, safeTotal)
            isExplicitPaid -> safeTotal
            isExplicitUnpaid -> 0L
            else -> safeTotal
        }.coerceIn(0L, safeTotal)

        val status = when {
            isVoid -> "Batal"
            isPending -> "Pending"
            statusTerbayar -> "Lunas"
            remaining == 0L && safeTotal > 0L -> "Lunas"
            safeTotal > 0L && paid >= safeTotal -> "Lunas"
            isExplicitUnpaid || (safeTotal > 0L && paid < safeTotal) -> "Belum Lunas"
            else -> "Lunas"
        }
        return paid to status
    }

    private fun mapSaleNode(n: JsonNode): SaleEntity? {
        val id = n.str("notrans", "noTrans", "noFaktur", "invoice", "id", default = "")
        if (id.isBlank() || BundleAndReturnRules.isReturnSalesId(id)) return null

        val total = n.lng("totalAkhir", "grandTotal", "totalNet", "total", "totalJual", "netTotal", default = 0L).coerceAtLeast(0L)
        val method = n.str("caraBayar", "metodeBayar", "payment", "method", default = "Tunai").ifBlank { "Tunai" }
        val (paid, status) = resolveSalePaymentAndStatus(n, total)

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

    fun parseReceivableCreditMetaMap(receivablesRawJson: String?): Map<String, ReceivableCreditMeta> {
        if (receivablesRawJson.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, ReceivableCreditMeta>()
        FlexibleJson.extractArray(receivablesRawJson, "receivables", "piutang", "items", "data").forEach { n ->
            val notrans = n.str("notrans", "noTrans", "noFaktur", "id", default = "").trim()
            if (notrans.isBlank()) return@forEach
            val hasMeta = n.hasAny(
                "jmlCicilan", "JML_CICILAN", "cicilanTerbayar", "nextDueDate",
                "nextInstallmentAmount", "nextSetoranKe", "isOverdue", "totalKredit",
                "TOTAL_KREDIT", "biayaAdminPersen", "BIAYA_ADMIN_PERSEN", "biayaAdminNilai",
                "BIAYA_ADMIN", "jenisJatuhTempo", "JNS_CICILAN"
            )
            if (!hasMeta) return@forEach
            result[notrans] = ReceivableCreditMeta(
                notrans = notrans,
                jmlCicilan = n.int("jmlCicilan", "JML_CICILAN", default = 0).coerceAtLeast(0),
                cicilanTerbayar = n.int("cicilanTerbayar", default = 0).coerceAtLeast(0),
                totalKredit = n.lng("totalKredit", "TOTAL_KREDIT", default = 0L).coerceAtLeast(0L),
                biayaAdminPersen = n.dbl("biayaAdminPersen", "BIAYA_ADMIN_PERSEN", default = 0.0).coerceAtLeast(0.0),
                biayaAdminNilai = n.lng("biayaAdminNilai", "biayaAdmin", "BIAYA_ADMIN", default = 0L).coerceAtLeast(0L),
                jenisJatuhTempo = n.str("jenisJatuhTempo", "JNS_CICILAN", default = ""),
                nextDueDate = n.isoDate("nextDueDate", "tglJatuhTempo", "TGL_JTH_TEMPO", default = ""),
                nextInstallmentAmount = n.lng("nextInstallmentAmount", default = 0L).coerceAtLeast(0L),
                nextSetoranKe = n.int("nextSetoranKe", default = 0).coerceAtLeast(0),
                isOverdue = n.bool("isOverdue", default = false)
            )
        }
        return result
    }

    data class SaleDetailParseResult(
        val sale: SaleEntity,
        val hasInstallmentsField: Boolean,
        val installments: List<InstallmentPaymentEntity>,
        val creditSummary: SaleCreditSummary? = null,
        val scheduleRows: List<InstallmentScheduleRow> = emptyList()
    )

    fun parseSaleDetailResult(baseSale: SaleEntity, rawJson: String): SaleDetailParseResult {
        val root = FlexibleJson.extractObject(rawJson, "data") ?: FlexibleJson.extractObject(rawJson)
        val header = root?.obj("header", "sale", "penjualan", "transaksi") ?: root
        val summary = parseDetailItemsSummary(rawJson, isPurchase = false)
            .ifBlank { baseSale.itemsSummary }

        val updatedSale = if (header != null) {
            val total = header.lng(
                "totalAkhir", "grandTotal", "totalNet", "total", "totalJual", "netTotal",
                default = baseSale.total
            ).coerceAtLeast(0L).takeIf { it > 0L } ?: baseSale.total
            val hasPaymentInfo = header.hasAny(
                "statusTerbayar", "STATUS_TERBAYAR", "isPaid", "lunas",
                "sisaKredit", "SISA_KREDIT", "sisa", "sisaPiutang", "remainingBalance",
                "dibayar", "jmlBayar", "JML_BAYAR", "terbayar", "paidAmount",
                "nilaiKartu", "NILAI_KARTU", "nilaiVoucher", "NILAI_VOUCHER", "nilaiPoin", "NILAI_POIN",
                "statusBayar", "paymentStatus", "status", "totalKredit", "TOTAL_KREDIT"
            )
            val (paid, status) = if (hasPaymentInfo) {
                resolveSalePaymentAndStatus(header, total)
            } else {
                baseSale.paidAmount.coerceIn(0L, total) to baseSale.status
            }
            baseSale.copy(
                customer = header.str("namaPelanggan", "pelanggan", "customer", default = baseSale.customer).ifBlank { baseSale.customer },
                cashier = header.str("kasir", "namaKasir", "usrId", "operator", default = baseSale.cashier).ifBlank { baseSale.cashier },
                method = header.str("caraBayar", "metodeBayar", "payment", "method", default = baseSale.method).ifBlank { baseSale.method },
                status = status,
                dueDateIso = header.isoDate("tglJatuhTempo", "TGL_JTH_TEMPO", "jatuhTempo", "dueDate", default = baseSale.dueDateIso),
                notes = header.str("keterangan", "catatan", "notes", default = baseSale.notes),
                total = total,
                paidAmount = paid.coerceIn(0L, total),
                discount = header.lng("potongan", "diskon", "totalDiskon", "discount", default = baseSale.discount).coerceAtLeast(0L),
                tax = header.lng("pajak", "ppn", "biayaLain", "tax", default = baseSale.tax).coerceAtLeast(0L),
                itemsSummary = summary
            )
        } else {
            baseSale.copy(itemsSummary = summary)
        }

        val creditNode = root?.obj("creditSummary") ?: header?.obj("creditSummary")
        val hasCreditOnHeader = header?.hasAny(
            "piutangLalu", "PIUTANG_LALU", "kreditPokok", "KREDIT_POKOK",
            "jenisJatuhTempo", "JNS_CICILAN", "biayaAdminPersen", "BIAYA_ADMIN_PERSEN",
            "biayaAdminNilai", "BIAYA_ADMIN", "totalKredit", "TOTAL_KREDIT",
            "jmlCicilan", "JML_CICILAN", "cicilanTerbayar", "sudahDibayar", "sisaPiutang",
            "nilaiTunai", "NILAI_TUNAI", "nilaiKartu", "NILAI_KARTU", "jenisKartu", "JNS_KARTU",
            "adminKartuPersen", "ADMIN_KARTU_PERSEN", "adminKartuNilai", "ADMIN_KARTU_NILAI",
            "nilaiVoucher", "NILAI_VOUCHER", "kodeVoucher", "KODE_VOUCHER",
            "nilaiPoin", "NILAI_POIN", "poinTukar", "POIN_TUKAR"
        ) == true

        fun csLng(vararg aliases: String): Long =
            (if (creditNode?.hasAny(*aliases) == true) creditNode.lng(*aliases, default = 0L)
            else header?.lng(*aliases, default = 0L) ?: 0L).coerceAtLeast(0L)

        fun csDbl(vararg aliases: String): Double =
            (if (creditNode?.hasAny(*aliases) == true) creditNode.dbl(*aliases, default = 0.0)
            else header?.dbl(*aliases, default = 0.0) ?: 0.0).coerceAtLeast(0.0)

        fun csInt(vararg aliases: String): Int =
            (if (creditNode?.hasAny(*aliases) == true) creditNode.int(*aliases, default = 0)
            else header?.int(*aliases, default = 0) ?: 0).coerceAtLeast(0)

        fun csStr(vararg aliases: String): String =
            (if (creditNode?.hasAny(*aliases) == true) creditNode.str(*aliases, default = "")
            else header?.str(*aliases, default = "").orEmpty()).trim()

        fun csIso(vararg aliases: String): String =
            (if (creditNode?.hasAny(*aliases) == true) creditNode.isoDate(*aliases, default = "")
            else header?.isoDate(*aliases, default = "").orEmpty()).trim()

        val rawCreditSummary = if (creditNode != null || hasCreditOnHeader) {
            val sisaDefault = updatedSale.remainingBalance
            val sudahDefault = updatedSale.paidAmount
            val hasSisaField = creditNode?.hasAny("sisaPiutang", "sisaKredit", "SISA_KREDIT") == true ||
                header?.hasAny("sisaPiutang", "sisaKredit", "SISA_KREDIT") == true
            val hasSudahField = creditNode?.hasAny("sudahDibayar") == true || header?.hasAny("sudahDibayar") == true
            SaleCreditSummary(
                piutangLalu = csLng("piutangLalu", "PIUTANG_LALU"),
                kreditPokok = csLng("kreditPokok", "KREDIT_POKOK"),
                jenisJatuhTempo = csStr("jenisJatuhTempo", "JNS_CICILAN"),
                tglJatuhTempo = csIso("tglJatuhTempo", "TGL_JTH_TEMPO", "jatuhTempo", "dueDate")
                    .ifBlank { updatedSale.dueDateIso },
                biayaAdminPersen = csDbl("biayaAdminPersen", "BIAYA_ADMIN_PERSEN"),
                biayaAdminNilai = csLng("biayaAdminNilai", "biayaAdmin", "BIAYA_ADMIN"),
                totalKredit = csLng("totalKredit", "TOTAL_KREDIT"),
                jmlCicilan = csInt("jmlCicilan", "JML_CICILAN"),
                cicilanTerbayar = csInt("cicilanTerbayar"),
                sudahDibayar = if (hasSudahField) csLng("sudahDibayar") else sudahDefault,
                sisaPiutang = if (hasSisaField) csLng("sisaPiutang", "sisaKredit", "SISA_KREDIT") else sisaDefault,
                nilaiTunai = csLng("nilaiTunai", "NILAI_TUNAI"),
                nilaiKartu = csLng("nilaiKartu", "NILAI_KARTU"),
                jenisKartu = csStr("jenisKartu", "JNS_KARTU"),
                adminKartuPersen = csDbl("adminKartuPersen", "ADMIN_KARTU_PERSEN"),
                adminKartuNilai = csLng("adminKartuNilai", "ADMIN_KARTU_NILAI"),
                nilaiVoucher = csLng("nilaiVoucher", "NILAI_VOUCHER"),
                kodeVoucher = csStr("kodeVoucher", "KODE_VOUCHER"),
                nilaiPoin = csLng("nilaiPoin", "NILAI_POIN"),
                poinTukar = csInt("poinTukar", "POIN_TUKAR")
            )
        } else null

        val installmentKeys = arrayOf("installments", "cicilan", "pembayaran", "payments", "piutangBayar", "angsuran", "jadwalCicilan", "schedule")
        val hasInstallmentsField = root?.hasAny(*installmentKeys) == true || header?.hasAny(*installmentKeys) == true
        val rawInstallments = root?.array(*installmentKeys)?.takeIf { it.isNotEmpty() }
            ?: header?.array(*installmentKeys).orEmpty()

        val seenKeys = linkedSetOf<String>()
        val seenScheduleIds = linkedSetOf<String>()
        val scheduleRows = mutableListOf<InstallmentScheduleRow>()
        val installments = rawInstallments.mapIndexedNotNull { idx, n ->
            val isEnriched = n.hasAny("jmlTagihan", "JML_TAGIHAN", "sisa", "SISA", "isOverdue", "setoranKe", "SETORAN_KE")
            val seq = n.int(
                "setoranKe", "SETORAN_KE", "cicilanKe", "CICILAN_KE", "angsuranKe", "ANGSURAN_KE",
                "noUrut", "NO_URUT", "urutan", "urut", "termin", "ke", "seq",
                default = 0
            ).coerceAtLeast(0)
            val effectiveSetoranKe = if (seq > 0) seq else idx + 1
            val rawStatus = n.str("statusBayar", "status", "STATUS", default = "")
            val hasPaidFlag = n.hasAny("statusTerbayar", "STATUS_TERBAYAR", "terbayar", "TERBAYAR", "isPaid", "lunas", "sudahBayar")
            val isRowPaidFlag = if (hasPaidFlag) {
                n.bool("statusTerbayar", "STATUS_TERBAYAR", "terbayar", "TERBAYAR", "isPaid", "lunas", "sudahBayar", default = false)
            } else {
                rawStatus.equals("Lunas", true) || rawStatus.contains("paid", true)
            }
            val potongan = n.lng("potongan", "POTONGAN", default = 0L).coerceAtLeast(0L)
            val denda = n.lng("denda", "DENDA", default = 0L).coerceAtLeast(0L)

            val tagihan = if (n.hasAny("jmlTagihan", "JML_TAGIHAN", "tagihan")) {
                n.lng("jmlTagihan", "JML_TAGIHAN", "tagihan", default = 0L).coerceAtLeast(0L)
            } else {
                n.lng(
                    "jmlBayar", "JML_BAYAR", "jmlCicilan", "JML_CICILAN",
                    "nominal", "dibayar", "amount", "nilai", "total", "angsuran", "sisa", "SISA",
                    default = 0L
                ).coerceAtLeast(0L)
            }
            val paidRowAmount = if (isEnriched) {
                if (n.hasAny("jmlBayar", "jmlTerbayar", "JMLTERBAYAR")) {
                    n.lng("jmlTerbayar", "JMLTERBAYAR", "jmlBayar", "JML_BAYAR", default = 0L).coerceAtLeast(0L)
                } else if (isRowPaidFlag) {
                    tagihan
                } else 0L
            } else {
                if (isRowPaidFlag) tagihan else n.lng("jmlTerbayar", "JMLTERBAYAR", default = 0L).coerceAtLeast(0L)
            }
            val sisaRow = when {
                n.hasAny("sisa", "SISA") -> n.lng("sisa", "SISA", default = 0L).coerceAtLeast(0L)
                isRowPaidFlag -> 0L
                else -> (tagihan - paidRowAmount - potongan).coerceAtLeast(0L)
            }
            val displayAmount = if (tagihan > 0L) tagihan else paidRowAmount
            if (displayAmount <= 0L && sisaRow <= 0L) return@mapIndexedNotNull null

            val tglJatuhTempo = n.isoDate(
                "tglJatuhTempo", "TGL_JATUH_TEMPO", "tglJthTempo", "TGL_JTH_TEMPO",
                "tglTempo", "TGL_TEMPO", "jatuhTempo", "dueDate",
                default = ""
            )
            val tglBayar = n.isoDate("tglBayar", "TGL_BAYAR", default = "")
            val dateIso = tglBayar.ifBlank {
                tglJatuhTempo.ifBlank {
                    n.isoDate("tanggal", "tgl", "date", default = baseSale.dateIso)
                }
            }
            val method = n.str("caraBayar", "CARA_BAYAR", "metode", "method", default = if (paidRowAmount > 0L) "Tunai" else "")
            val isOverdue = n.bool("isOverdue", default = false) ||
                rawStatus.contains("jatuh tempo", ignoreCase = true)
            val resolvedStatus = when {
                rawStatus.isNotBlank() -> rawStatus
                isRowPaidFlag || (tagihan > 0L && sisaRow <= 0L) -> "Lunas"
                paidRowAmount > 0L || potongan > 0L -> "Sebagian"
                isOverdue -> "Jatuh Tempo"
                else -> "Belum Bayar"
            }
            val rawNotes = n.str("keterangan", "catatan", "notes", "noRef", "uraian", default = "")
            val rawId = n.str("id", "tid", "TID", "noBukti", "noBayar", "kodeBayar", "cicilanId", "installmentId", default = "")
                .trim()
                .takeIf { it.isNotBlank() && !it.equals(baseSale.id, ignoreCase = true) }
                .orEmpty()
            val scheduleId = if (rawId.isNotBlank() && rawId.contains("#")) rawId else "${baseSale.id}#$effectiveSetoranKe"
            if (seenScheduleIds.add(scheduleId)) {
                scheduleRows.add(
                    InstallmentScheduleRow(
                        id = scheduleId,
                        notrans = baseSale.id,
                        setoranKe = effectiveSetoranKe,
                        tglJatuhTempo = tglJatuhTempo.ifBlank { dateIso },
                        tglBayar = tglBayar,
                        jmlTagihan = displayAmount,
                        jmlBayar = paidRowAmount,
                        sisa = sisaRow,
                        potongan = potongan,
                        denda = denda,
                        caraBayar = method,
                        status = resolvedStatus,
                        isOverdue = isOverdue && !resolvedStatus.equals("Lunas", ignoreCase = true),
                        keterangan = rawNotes
                    )
                )
            }

            val notes = buildString {
                if (rawNotes.isNotBlank()) {
                    append(rawNotes)
                } else if (rawInstallments.size > 1 || seq > 0) {
                    append("Cicilan #$effectiveSetoranKe")
                }
                val statusHint = when {
                    resolvedStatus.isNotBlank() && !contains(resolvedStatus, ignoreCase = true) -> resolvedStatus
                    else -> ""
                }
                if (statusHint.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(statusHint)
                }
            }
            // Jangan pakai noTrans sebagai ID unik karena semua jadwal cicilan dalam satu nota memakai noTrans yang sama.
            val dedupKey = when {
                rawId.isNotBlank() -> "id:$rawId"
                seq > 0 -> "seq:$seq"
                else -> "idx:$idx"
            }
            if (!seenKeys.add(dedupKey)) return@mapIndexedNotNull null
            val entityId = if (rawId.isNotBlank()) {
                if (rawId.startsWith("SR-") || rawId.contains(baseSale.id)) rawId else "SR-${baseSale.id}-$rawId"
            } else {
                "SR-${baseSale.id}-C$effectiveSetoranKe-$dateIso-$displayAmount"
            }
            InstallmentPaymentEntity(
                id = entityId,
                txType = "RECEIVABLE",
                refNumber = baseSale.id,
                partyName = updatedSale.customer,
                dateIso = dateIso,
                amount = displayAmount,
                method = method.ifBlank { "Tunai" },
                notes = notes
            )
        }

        val sortedSchedule = scheduleRows.sortedWith(
            compareBy<InstallmentScheduleRow> { it.setoranKe }.thenBy { it.tglJatuhTempo }
        )
        val enrichedCreditSummary = rawCreditSummary?.let { cs ->
            if (cs.jmlCicilan == 0 && sortedSchedule.isNotEmpty()) {
                cs.copy(
                    jmlCicilan = sortedSchedule.size,
                    cicilanTerbayar = sortedSchedule.count { it.isPaid }
                )
            } else {
                cs
            }
        }

        return SaleDetailParseResult(
            sale = updatedSale,
            hasInstallmentsField = hasInstallmentsField,
            installments = installments,
            creditSummary = enrichedCreditSummary,
            scheduleRows = sortedSchedule
        )
    }

    fun parseDetailItemsSummary(rawJson: String, isPurchase: Boolean = false): String {
        val root = FlexibleJson.extractObject(rawJson)
        val arr = root?.array("items", "details", "detail", "barang", "lines")
            ?.takeIf { it.isNotEmpty() }
            ?: FlexibleJson.extractArray(rawJson, "items", "details", "detail", "lines")
        if (arr.isEmpty()) return ""
        return arr.mapNotNull { item -> encodeLineNode(item, isPurchase = isPurchase) }
            .joinToString("||")
    }

    private fun extractItemsSummary(node: JsonNode, isPurchase: Boolean = false): String {
        val arr = node.array("items", "details", "detail", "lines")
        if (arr.isNotEmpty()) {
            return arr.mapNotNull { item -> encodeLineNode(item, isPurchase = isPurchase) }
                .joinToString("||")
        }
        val direct = node.str("itemsSummary", "ringkasanItem", "ringkasan", default = "")
        if (direct.isNotBlank()) return direct
        val itemCount = node.int("itemCount", "jmlItem", "totalItem", default = 0)
        return if (itemCount > 0) "${itemCount}x Item Transaksi" else ""
    }

    private fun encodeLineNode(item: JsonNode, isPurchase: Boolean): String? {
        val name = item.str("namaBarang", "nama", "name", "kodeBarang", default = "")
        if (name.isBlank()) return null
        val qty = item.int("qty", "jml", "jumlah", "quantity", default = 1).coerceAtLeast(1)
        val unitPrice = if (isPurchase) {
            item.lng("hargaBeli", "hargaSatuan", "harga", "unitPrice", "cost", "price", default = 0L)
        } else {
            item.lng("hargaJual", "hargaSatuan", "harga", "unitPrice", "price", "hargaBeli", default = 0L)
        }.takeIf { it > 0L }
        val lineTotal = item.lng(
            "subtotal", "subTotal", "total", "lineTotal", "jumlahHarga", "totalHarga", "nominal",
            default = 0L
        ).takeIf { it > 0L }
        return com.example.data.TransactionLineItem.encode(
            qty = qty,
            name = name,
            unitPrice = unitPrice,
            lineTotal = lineTotal
        )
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

    fun parsePurchasingPagination(
        receiptsRawJson: String,
        returnedRows: Int,
        page: Int,
        limit: Int
    ): SalesPaginationMeta = parseSalesPagination(
        salesRawJson = receiptsRawJson,
        returnedRows = returnedRows,
        page = page,
        limit = limit
    )

    /**
     * Menggabungkan ringkasan pembelian periode aktif (`allRaw`) dengan daftar PO terbuka
     * lintas periode (`pendingRaw`) serta sisa hutang terbuka (`payablesRaw`), agar
     * kartu `PO Menunggu` tidak menjadi 0 saat periode `Bulan Ini` dipilih.
     */
    fun mergePurchasingSummaryMeta(
        allRawJson: String,
        pendingRawJson: String?,
        payablesRawJson: String?,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): PurchasingSummaryMeta {
        val allMeta = if (allRawJson.isNotBlank()) parsePurchasingMeta(allRawJson) else null
        val pendingMeta = if (!pendingRawJson.isNullOrBlank()) parsePurchasingMeta(pendingRawJson) else null

        val pendingList = if (!pendingRawJson.isNullOrBlank()) {
            parsePurchaseOrders(
                receiptsRawJson = "",
                payablesRawJson = null,
                pendingPosRawJson = pendingRawJson,
                lookups = lookups
            ).filter { it.status != "Diterima" }
        } else emptyList()

        val pendingRowsCount = pendingList.size
        val pendingRowsTotal = pendingList.sumOf { it.total }
        val pendingMetaCount = when {
            (pendingMeta?.poCount ?: 0) > 0 -> pendingMeta!!.poCount
            pendingMeta != null && pendingMeta.receivedCount == 0 && pendingMeta.total > 0 -> pendingMeta.total
            else -> 0
        }
        val pendingMetaTotal = when {
            (pendingMeta?.poTotal ?: 0L) > 0L -> pendingMeta!!.poTotal
            pendingMeta != null && pendingMeta.receivedTotal == 0L && pendingMeta.totalBeli > 0L -> pendingMeta.totalBeli
            else -> 0L
        }

        val resolvedPoCount = maxOf(allMeta?.poCount ?: 0, pendingMetaCount, pendingRowsCount)
        val resolvedPoTotal = maxOf(allMeta?.poTotal ?: 0L, pendingMetaTotal, pendingRowsTotal)

        val receivedRows = if (allRawJson.isNotBlank()) {
            parsePurchaseOrders(allRawJson, null, null, lookups).filter { it.status == "Diterima" }
        } else emptyList()
        val resolvedReceivedCount = allMeta?.receivedCount ?: receivedRows.size
        val resolvedReceivedTotal = allMeta?.receivedTotal ?: receivedRows.sumOf { it.total }

        val periodTotal = maxOf(
            allMeta?.total ?: 0,
            resolvedReceivedCount + (allMeta?.poCount ?: 0),
            resolvedReceivedCount
        )
        val periodTotalBeli = when {
            (allMeta?.totalBeli ?: 0L) > 0L -> allMeta!!.totalBeli
            else -> resolvedReceivedTotal + (allMeta?.poTotal ?: 0L)
        }

        var openPayablesTotal = 0L
        if (!payablesRawJson.isNullOrBlank()) {
            openPayablesTotal = parsePurchaseOrders("", payablesRawJson, null, lookups)
                .sumOf { it.remainingDebt }
        }
        val resolvedTotalHutang = maxOf(allMeta?.totalHutang ?: 0L, openPayablesTotal)
        val hasServer = allMeta != null || pendingMeta != null || !payablesRawJson.isNullOrBlank()

        return PurchasingSummaryMeta(
            total = periodTotal,
            totalBeli = periodTotalBeli,
            poCount = resolvedPoCount,
            poTotal = resolvedPoTotal,
            receivedCount = resolvedReceivedCount,
            receivedTotal = resolvedReceivedTotal,
            totalHutang = resolvedTotalHutang,
            isFromServer = hasServer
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
            if (poNo.isBlank() || BundleAndReturnRules.isReturnPurchaseId(poNo)) return null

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
            val dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = "")
            val defaultMethod = when {
                status != "Diterima" -> "Belum GRN"
                (total > 0L && paid < total) || dueDateIso.isNotBlank() -> "Tempo"
                else -> "Tunai"
            }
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
                warehouse = lookups.resolveWarehouseName(rawWh, fallback = rawWh),
                eta = n.str("eta", "tglJatuhTempo", default = if (status == "Diterima") "Diterima" else "Menunggu GRN").ifBlank { "-" },
                dateIso = n.isoDate("tglTrans", "tanggal", "tgl", "date", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                dueDateIso = dueDateIso,
                paymentMethod = paymentMethod,
                notes = notes,
                total = total,
                paidAmount = paid,
                status = status,
                itemsSummary = extractItemsSummary(n, isPurchase = true)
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
                    val rawPayMethod = n.str("caraBayar", "metode", "paymentMethod", default = "")
                    val mergedMethod = when {
                        rawPayMethod.isNotBlank() && !PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(rawPayMethod) -> rawPayMethod
                        !PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(existing.paymentMethod) -> existing.paymentMethod
                        else -> rawPayMethod.takeIf { it.isNotBlank() && !PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(it) } ?: "Tempo"
                    }
                    byNo[poNo] = existing.copy(
                        paidAmount = paid.coerceIn(0L, existing.total.coerceAtLeast(total)),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = existing.dueDateIso),
                        paymentMethod = mergedMethod,
                        status = "Diterima"
                    )
                } else {
                    val rawPaySup = n.str("namaPemasok", "pemasok", "kodePemasok", "supplier", default = "")
                    val rawPayWh = n.str("namaGudang", "gudang", "kodeGudang", default = "")
                    byNo[poNo] = PurchaseOrderEntity(
                        poNumber = poNo,
                        supplier = lookups.resolveSupplierName(rawPaySup, fallback = "Pemasok"),
                        warehouse = lookups.resolveWarehouseName(rawPayWh, fallback = rawPayWh),
                        eta = "Diterima",
                        dateIso = n.isoDate("tglTrans", "tanggal", "tgl", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                        dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", default = ""),
                        paymentMethod = n.str("caraBayar", default = "Tempo").ifBlank { "Tempo" },
                        notes = n.str("keterangan", default = ""),
                        total = total,
                        paidAmount = paid.coerceIn(0L, total),
                        status = "Diterima",
                        itemsSummary = extractItemsSummary(n, isPurchase = true)
                    )
                }
            }
        }
        return byNo.values.toList()
    }

    // ─── Returns & Bilyet Giro ───────────────────────────────────────────────
    fun parseReturns(rawJson: String, returnType: String): List<TransactionReturnEntity> {
        return FlexibleJson.extractArray(rawJson, "returns", "retur", "items", "data").mapIndexedNotNull { idx, n ->
            val id = n.str("returnNo", "notrans", "noTrans", "noRetur", "id", default = "").ifBlank {
                "${if (returnType == "SALE") "RJ" else "RB"}-${idx + 1}"
            }
            val ref = n.str("refNo", "noRefPenjualan", "noRefPembelian", "noRef", "refNumber", default = "-")
            val party = n.str("namaPelanggan", "namaPemasok", "pelanggan", "pemasok", "partyName", default = "Umum").ifBlank { "Umum" }
            val total = n.lng("totalReturn", "total", "totalRetur", "subtotal", "nominal", default = 0L).coerceAtLeast(0L)
            val rawReason = n.str("keterangan", "alasan", "reason", default = "").trim()
            val method = n.str("metodeRefund", "metodePenyelesaian", "settlementMethod", default = "").trim()
            val reason = when {
                method.isNotBlank() && rawReason.isNotBlank() && !rawReason.contains(method, true) -> "[$method] $rawReason"
                method.isNotBlank() && rawReason.isBlank() -> "[$method] Retur transaksi"
                rawReason.isNotBlank() -> rawReason
                else -> "Retur transaksi"
            }
            TransactionReturnEntity(
                id = id,
                returnType = returnType,
                refNumber = ref,
                partyName = party,
                dateIso = n.isoDate("tglRetur", "tglTrans", "tanggal", "tgl", "date", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                reason = reason,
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
