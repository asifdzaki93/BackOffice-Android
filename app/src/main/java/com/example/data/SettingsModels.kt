package com.example.data

enum class ThemePreference(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

enum class AppLanguageOption(val code: String, val label: String) {
    INDONESIA("id-ID", "Bahasa Indonesia"),
    ENGLISH("en-US", "English")
}

enum class AndroidPrinterTarget(val code: String, val label: String) {
    ANDROID_PRINT_PDF("android_print", "Android Print Service / PDF A4"),
    THERMAL_BT_58("thermal_58", "Printer Thermal Bluetooth 58mm"),
    THERMAL_BT_80("thermal_80", "Printer Thermal Bluetooth 80mm")
}

data class LabelPresetOption(
    val code: String,
    val label: String,
    val paperMode: String, // "a4" | "roll"
    val widthMm: Float,
    val heightMm: Float,
    val columns: Int,
    val gapHMm: Float,
    val gapVMm: Float,
    val marginLeftMm: Float,
    val marginTopMm: Float
)

data class LabelOptionItem(
    val code: String,
    val label: String
)

data class BarcodeLabelProfile(
    val printerTarget: String = AndroidPrinterTarget.ANDROID_PRINT_PDF.code,
    val paperMode: String = "a4",
    val preset: String = "a4_3x8",
    val template: String = "pricetag_normal",
    val labelTopInfo: String = "nama",
    val labelWidthMm: Float = 70f,
    val labelHeightMm: Float = 37f,
    val columns: Int = 3,
    val horizontalGapMm: Float = 0f,
    val verticalGapMm: Float = 0f,
    val pageMarginLeftMm: Float = 0f,
    val pageMarginTopMm: Float = 0.5f,
    val showStoreName: Boolean = true,
    val showName: Boolean = true,
    val showPrice: Boolean = true,
    val showUnit: Boolean = true,
    val showPlu: Boolean = true,
    val showRackCode: Boolean = true,
    val showWholesalePrice: Boolean = false,
    val codeSource: String = "barcode"
) {
    fun applyPreset(option: LabelPresetOption): BarcodeLabelProfile {
        if (option.code == "custom") return copy(preset = option.code)
        return copy(
            preset = option.code,
            paperMode = option.paperMode,
            labelWidthMm = option.widthMm,
            labelHeightMm = option.heightMm,
            columns = option.columns,
            horizontalGapMm = option.gapHMm,
            verticalGapMm = option.gapVMm,
            pageMarginLeftMm = option.marginLeftMm,
            pageMarginTopMm = option.marginTopMm
        )
    }
}

data class PrinterLabelSettings(
    val storeName: String = "",
    val printerDpi: String = "203 DPI",
    val priceTagProfile: BarcodeLabelProfile = SettingsCatalog.defaultPriceTagProfile(),
    val barcodeLabelProfile: BarcodeLabelProfile = SettingsCatalog.defaultBarcodeLabelProfile()
) {
    val activeBarcodeSizeSummary: String
        get() {
            val b = barcodeLabelProfile
            val w = formatMm(b.labelWidthMm)
            val h = formatMm(b.labelHeightMm)
            return "$w x $h mm (${b.columns} Kolom)"
        }
}

data class LoyaltySettings(
    val poinDariTotalJual: Boolean = true,
    val operatorPoin: String = ">=",
    val nominalPoin: Long = 20_000L,
    val poinBonus: Int = 1,
    val nilaiPoin: Long = 750L,
    val minBeliVoucher: Long = 100_000L,
    val promoVcrAktif: Boolean = false,
    val promoVcrMinTrans: Long = 100_000L,
    val promoVcrNominal: Long = 5_000L,
    val promoVcrMasa: Int = 30,
    val hadiahMember: Boolean = false,
    val aktifLevel: Boolean = true,
    val hrgLevelDgnPersen: Boolean = false,
    val aktifPromo: Boolean = true,
    val ijinUserUpdateDiskon: Boolean = true
)

object SettingsCatalog {
    val allLabelPresets: List<LabelPresetOption> = listOf(
        LabelPresetOption("a4_3x8", "A4 3×8 (70×37 mm — Label Rak)", "a4", 70f, 37f, 3, 0f, 0f, 0f, 0.5f),
        LabelPresetOption("a4_3x7", "A4 3×7 (70×42.4 mm — Label Rak Besar)", "a4", 70f, 42.4f, 3, 0f, 0f, 0f, 0f),
        LabelPresetOption("a4_4x10", "A4 4×10 (52.5×29.7 mm — Stiker A4)", "a4", 52.5f, 29.7f, 4, 0f, 0f, 0f, 0f),
        LabelPresetOption("roll_1c_58x40", "Thermal 1 Kolom · 58×40 mm", "roll", 58f, 40f, 1, 0f, 0f, 1.5f, 0f),
        LabelPresetOption("roll_1c_50x30", "Thermal 1 Kolom · 50×30 mm", "roll", 50f, 30f, 1, 0f, 0f, 1.5f, 0f),
        LabelPresetOption("roll_1c_40x30", "Thermal 1 Kolom · 40×30 mm", "roll", 40f, 30f, 1, 0f, 0f, 1.5f, 0f),
        LabelPresetOption("roll_2c_40x30", "Thermal 2 Kolom · 40×30 mm (gap 2mm)", "roll", 40f, 30f, 2, 2f, 0f, 1.5f, 0f),
        LabelPresetOption("roll_2c_35x22", "Thermal 2 Kolom · 35×22 mm (gap 2mm)", "roll", 35f, 22f, 2, 2f, 0f, 1.5f, 0f),
        LabelPresetOption("roll_3c_33x15", "Thermal 3 Kolom · 33×15 mm (gap 2mm)", "roll", 33f, 15f, 3, 2f, 0f, 1.5f, 0f),
        LabelPresetOption("custom", "Kustom (Atur mm manual)", "roll", 50f, 30f, 1, 2f, 0f, 1.5f, 0f)
    )

    val priceTagTemplates: List<LabelOptionItem> = listOf(
        LabelOptionItem("pricetag_normal", "Normal Lengkap (Multi-Satuan + Grosir)"),
        LabelOptionItem("pricetag_compact", "Normal Ringkas (Rak Kecil)"),
        LabelOptionItem("pricetag_promo", "Promosi (Harga Coret + Min/Max)")
    )

    val labelTopInfoOptions: List<LabelOptionItem> = listOf(
        LabelOptionItem("alias", "Alias (Brcd_Info)"),
        LabelOptionItem("nama", "Nama Barang"),
        LabelOptionItem("barcode2", "Barcode 2"),
        LabelOptionItem("none", "Kosong")
    )

    val codeSourceOptions: List<LabelOptionItem> = listOf(
        LabelOptionItem("barcode", "Barcode Utama (barcode)"),
        LabelOptionItem("plu", "Kode Barang / PLU (plu)")
    )

    val pointOperators: List<String> = listOf(">=", ">", "=")

    val dpiOptions: List<String> = listOf("203 DPI", "300 DPI")

    fun defaultPriceTagProfile(): BarcodeLabelProfile = BarcodeLabelProfile(
        printerTarget = AndroidPrinterTarget.ANDROID_PRINT_PDF.code,
        paperMode = "a4",
        preset = "a4_3x8",
        template = "pricetag_normal",
        labelTopInfo = "nama",
        labelWidthMm = 70f,
        labelHeightMm = 37f,
        columns = 3,
        horizontalGapMm = 0f,
        verticalGapMm = 0f,
        pageMarginLeftMm = 0f,
        pageMarginTopMm = 0.5f,
        showStoreName = true,
        showName = true,
        showPrice = true,
        showUnit = true,
        showPlu = true,
        showRackCode = true,
        showWholesalePrice = false,
        codeSource = "barcode"
    )

    fun defaultBarcodeLabelProfile(): BarcodeLabelProfile = BarcodeLabelProfile(
        printerTarget = AndroidPrinterTarget.THERMAL_BT_80.code,
        paperMode = "roll",
        preset = "roll_3c_33x15",
        template = "barcode_label",
        labelTopInfo = "alias",
        labelWidthMm = 33f,
        labelHeightMm = 15f,
        columns = 3,
        horizontalGapMm = 2f,
        verticalGapMm = 0f,
        pageMarginLeftMm = 1.5f,
        pageMarginTopMm = 0f,
        showStoreName = false,
        showName = true,
        showPrice = true,
        showUnit = false,
        showPlu = true,
        showRackCode = false,
        showWholesalePrice = false,
        codeSource = "barcode"
    )

    fun presetByCode(code: String): LabelPresetOption =
        allLabelPresets.firstOrNull { it.code == code } ?: allLabelPresets.first()

    fun presetByLabel(label: String): LabelPresetOption =
        allLabelPresets.firstOrNull { it.label == label } ?: allLabelPresets.first()

    fun templateByCode(code: String): LabelOptionItem =
        priceTagTemplates.firstOrNull { it.code == code } ?: priceTagTemplates.first()

    fun topInfoByCode(code: String): LabelOptionItem =
        labelTopInfoOptions.firstOrNull { it.code == code } ?: labelTopInfoOptions.first()

    fun codeSourceByCode(code: String): LabelOptionItem =
        codeSourceOptions.firstOrNull { it.code == code } ?: codeSourceOptions.first()

    fun printerTargetByCode(code: String): AndroidPrinterTarget =
        AndroidPrinterTarget.entries.firstOrNull { it.code == code } ?: AndroidPrinterTarget.ANDROID_PRINT_PDF
}

fun formatMm(value: Float): String {
    val rounded = kotlin.math.round(value * 10f) / 10f
    return if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString()
    } else {
        rounded.toString()
    }
}
