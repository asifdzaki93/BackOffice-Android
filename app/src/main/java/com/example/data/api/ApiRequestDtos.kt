package com.example.data.api

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val usrId: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class SetApiPasswordRequest(
    val newPassword: String
)

@JsonClass(generateAdapter = true)
data class LoyaltySettingsDto(
    val nilaiPoin: Double = 0.0,
    val minBeliVoucher: Double = 0.0,
    val hadiahMember: Int = 0,
    val poinDariTotalJual: Int = 0,
    val operatorPoin: String? = ">=",
    val nominalPoin: Double = 0.0,
    val poinBonus: Int = 0,
    val aktifLevel: Int = 0,
    val hrgLevelDgnPersen: Int = 0,
    val ijinUserUpdateDiskon: Int = 0,
    val aktifPromo: Int = 0,
    val promoVcrAktif: Int = 0,
    val promoVcrMinTrans: Double = 0.0,
    val promoVcrNominal: Double = 0.0,
    val promoVcrMasa: Int = 30
)

@JsonClass(generateAdapter = true)
data class ItemPricingRequest(
    val margin1: Double = 0.0,
    val margin2: Double = 0.0,
    val margin3: Double = 0.0,
    val margin4: Double = 0.0,
    val margin5: Double = 0.0,
    val levelHrg1: Double = 0.0,
    val levelHrg2: Double = 0.0,
    val levelHrg3: Double = 0.0,
    val levelHrg4: Double = 0.0,
    val levelHrg5: Double = 0.0,
    val hrgTingkat1Min: Double = 0.0,
    val hrgTingkat1Max: Double = 0.0,
    val hrgTingkat1: Double = 0.0,
    val hrgTingkat2Min: Double = 0.0,
    val hrgTingkat2Max: Double = 0.0,
    val hrgTingkat2: Double = 0.0,
    val hrgTingkat3Min: Double = 0.0,
    val hrgTingkat3Max: Double = 0.0,
    val hrgTingkat3: Double = 0.0,
    val hrgTingkat4Min: Double = 0.0,
    val hrgTingkat4Max: Double = 0.0,
    val hrgTingkat4: Double = 0.0,
    val hrgTingkat5Min: Double = 0.0,
    val hrgTingkat5Max: Double = 0.0,
    val hrgTingkat5: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class UnitConversionRequest(
    val kodeSatuan: String? = null,
    val jmlKonversi: Int = 1,
    val hrgPersatuan: Double = 0.0,
    val sBarcode: String? = null
)

@JsonClass(generateAdapter = true)
data class BundleComponentRequest(
    val kodeBarang: String? = null,
    val jml: Double = 1.0
)

@JsonClass(generateAdapter = true)
data class UpsertItemRequest(
    val kodeBarang: String? = null,
    val kodeCari: String? = null,
    val namaBarang: String? = null,
    val alias: String? = null,
    val barcode: String? = null,
    val barcode2: String? = null,
    val satuan: String? = null,
    val divisi: String? = null,
    val kelompok: String? = null,
    val pemasok: String? = null,
    val kodeRak: String? = null,
    val jenis: String? = null,
    val thnProduksi: String? = null,
    val jmlReorder: Double = 0.0,
    val hrgBeli: Double = 0.0,
    val margin: Double? = null,
    val hrgJual: Double = 0.0,
    val hpp: Double? = null,
    val stokMin: Double = 0.0,
    val stokMaks: Double = 0.0,
    val exp: String? = null,
    val keterangan: String? = null,
    val cekFisik: Int = 0,
    val dptVoucher: Int = 0,
    val stPoin: Int = 0,
    val poin: Int = 0,
    val poinPenukaran: Int = 0,
    val komisi: Int = 0,
    val konsinyasi: Int = 0,
    val aktif: Int = 1,
    val pricing: ItemPricingRequest? = null,
    val units: List<UnitConversionRequest>? = null,
    val bundleComponents: List<BundleComponentRequest>? = null
)

@JsonClass(generateAdapter = true)
data class BulkItemStatusRequest(
    val codes: List<String>,
    val aktif: Boolean
)

@JsonClass(generateAdapter = true)
data class BulkItemAttributesRequest(
    val codes: List<String>,
    val divisi: String? = null,
    val kelompok: String? = null,
    val kodeRak: String? = null,
    val pemasok: String? = null,
    val satuan: String? = null,
    val jenis: String? = null,
    val konsinyasi: Int? = null,
    val cekFisik: Int? = null,
    val stPoin: Int? = null,
    val dptVoucher: Int? = null
)

@JsonClass(generateAdapter = true)
data class BulkItemPricingRequest(
    val codes: List<String>,
    val mode: String,
    val value: Double,
    val roundingStep: Int = 0,
    val previewOnly: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BulkDeleteRequest(
    val codes: List<String>
)

@JsonClass(generateAdapter = true)
data class BarcodePdfItem(
    val kodeBarang: String,
    val copies: Int = 1
)

@JsonClass(generateAdapter = true)
data class BarcodePdfRequest(
    val items: List<BarcodePdfItem>,
    val paperMode: String? = null,
    val preset: String? = null,
    val template: String? = null,
    val labelWidthMm: Float = 50f,
    val labelHeightMm: Float = 30f,
    val columns: Int = 2,
    val horizontalGapMm: Float = 2f,
    val verticalGapMm: Float = 2f,
    val pageMarginLeftMm: Float = 2f,
    val pageMarginTopMm: Float = 2f,
    val storeName: String? = null,
    val showStoreName: Boolean = true,
    val showName: Boolean = true,
    val showPrice: Boolean = true,
    val showUnit: Boolean = true,
    val showPlu: Boolean = true,
    val showRackCode: Boolean = false,
    val showWholesalePrice: Boolean = false,
    val codeSource: String? = null,
    val labelTopInfo: String? = null
)

@JsonClass(generateAdapter = true)
data class UpsertCustomerRequest(
    val kodePelanggan: String? = null,
    val namaPelanggan: String? = null,
    val kodePelanggan2: String? = null,
    val alamat: String? = null,
    val kota: String? = null,
    val noTlp: String? = null,
    val noHp: String? = null,
    val email: String? = null,
    val tglLahir: String? = null,
    val batasKredit: Double = 0.0,
    val jenisPelanggan: String? = null,
    val plevel: String? = null,
    val poin: Int? = null,
    val tglDaftar: String? = null,
    val expired: String? = null,
    val stPoin: Int = 0,
    val stDiskon: Int = 1,
    val aktif: Int = 1
)

@JsonClass(generateAdapter = true)
data class CustomerBulkOptionsRequest(
    val codes: List<String>,
    val plevel: String? = null,
    val stPoin: Int? = null,
    val stDiskon: Int? = null
)

@JsonClass(generateAdapter = true)
data class UpsertSupplierRequest(
    val kodePemasok: String? = null,
    val namaPemasok: String? = null,
    val alamat: String? = null,
    val kota: String? = null,
    val noTlp: String? = null,
    val noHp: String? = null,
    val email: String? = null,
    val tglLahir: String? = null,
    val batasKredit: Double = 0.0,
    val aktif: Int = 1
)

@JsonClass(generateAdapter = true)
data class UpsertEmployeeRequest(
    val kodeKaryawan: String? = null,
    val namaKaryawan: String? = null,
    val alamat: String? = null,
    val kota: String? = null,
    val jabatan: String? = null,
    val noTlp: String? = null,
    val noHp: String? = null,
    val email: String? = null,
    val tglLahir: String? = null,
    val jnsKomisi: String? = null,
    val komisi: Double = 0.0,
    val aktif: Int = 1
)

@JsonClass(generateAdapter = true)
data class EmployeeBulkCommissionRequest(
    val codes: List<String>,
    val jnsKomisi: String? = null,
    val komisi: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class PartnerBulkStatusRequest(
    val codes: List<String>,
    val aktif: Boolean
)

@JsonClass(generateAdapter = true)
data class PartnerBulkDeleteRequest(
    val codes: List<String>
)

@JsonClass(generateAdapter = true)
data class PurchaseItemRequest(
    val kodeBarang: String,
    val qty: Double,
    val hargaBeli: Double,
    val hargaJual: Double? = null,
    val diskon: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class CreatePurchaseRequest(
    val kodePemasok: String? = null,
    val noFaktur: String? = null,
    val caraBayar: String? = null,
    val keterangan: String? = null,
    val kodeGudang: String? = null,
    val potongan: Double = 0.0,
    val biayaLain: Double = 0.0,
    val jmlBayar: Double = 0.0,
    val jmlCicilan: Int = 1,
    val tglJatuhTempo: String? = null,
    val isOrderOnly: Boolean = false,
    val items: List<PurchaseItemRequest>
)

@JsonClass(generateAdapter = true)
data class BulkReceiveRequest(
    val notransList: List<String>,
    val kodeGudang: String? = null
)

@JsonClass(generateAdapter = true)
data class ReceiveOrderItemRequest(
    val kodeBarang: String,
    val qty: Double,
    val hargaBeli: Double,
    val hargaJual: Double? = null,
    val diskon: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class ReceiveOrderRequest(
    val kodeGudang: String? = null,
    val noFaktur: String? = null,
    val caraBayar: String? = null,
    val potongan: Double = 0.0,
    val biayaLain: Double = 0.0,
    val jmlBayar: Double = 0.0,
    val jmlCicilan: Int = 1,
    val tglJatuhTempo: String? = null,
    val catatan: String? = null,
    val items: List<ReceiveOrderItemRequest>? = null
)

@JsonClass(generateAdapter = true)
data class InstallmentPayRequest(
    val setoranKe: Int = 1,
    val jmlBayar: Double,
    val potongan: Double = 0.0,
    val denda: Double = 0.0,
    val caraBayar: String? = null,
    val tglBayar: String? = null,
    val kodeBank: String? = null,
    val noRef: String? = null,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class BatchPayItem(
    val notrans: String,
    val setoranKe: Int = 1,
    val jmlBayar: Double,
    val potongan: Double = 0.0,
    val denda: Double = 0.0,
    val caraBayar: String? = null,
    val tglBayar: String? = null,
    val kodeBank: String? = null,
    val noRef: String? = null,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class BatchPayRequest(
    val items: List<BatchPayItem>
)

@JsonClass(generateAdapter = true)
data class SaleReturnItem(
    val kodeBarang: String,
    val qty: Double
)

@JsonClass(generateAdapter = true)
data class SaleReturnRequest(
    val noRefPenjualan: String,
    val kodeGudang: String? = null,
    val keterangan: String? = null,
    val metodeRefund: String? = null,
    val tglRetur: String? = null,
    val items: List<SaleReturnItem>
)

@JsonClass(generateAdapter = true)
data class PurchaseReturnRequest(
    val noRefPembelian: String,
    val kodeGudang: String? = null,
    val keterangan: String? = null,
    val metodePenyelesaian: String? = null,
    val tglRetur: String? = null,
    val items: List<SaleReturnItem>
)

@JsonClass(generateAdapter = true)
data class GiroRequest(
    val noBg: String,
    val jmlBg: Double,
    val jatuhTempo: String,
    val noRef: String? = null,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class StockAdjustmentItem(
    val kodeBarang: String,
    val stokFisik: Double
)

@JsonClass(generateAdapter = true)
data class StockAdjustmentRequest(
    val kodeGudang: String? = null,
    val keterangan: String? = null,
    val items: List<StockAdjustmentItem>
)
