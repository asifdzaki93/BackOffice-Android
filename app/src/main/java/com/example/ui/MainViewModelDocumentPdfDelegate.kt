package com.example.ui

import android.content.Context
import com.example.data.BilyetGiroEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.TransactionExporter
import com.example.data.TransactionReturnEntity
import java.io.File

internal fun MainViewModel.openPurchasePdfPreviewImpl(po: PurchaseOrderEntity) {
    val isPo = po.status != "Diterima"
    openDocumentPdfPreviewImpl(
        DocumentPdfPreviewPayload(
            kind = DocumentPdfKind.PURCHASE_ORDER,
            title = if (isPo) "Rencana PO · ${po.poNumber}" else "Faktur Pembelian · ${po.poNumber}",
            subtitle = "${po.supplier} • ${po.warehouse}",
            docNumber = po.poNumber,
            po = po
        )
    )
}

internal fun MainViewModel.openSalePdfPreviewImpl(sale: SaleEntity) {
    openDocumentPdfPreviewImpl(
        DocumentPdfPreviewPayload(
            kind = DocumentPdfKind.SALE_RECEIPT,
            title = "Struk Penjualan · ${sale.id}",
            subtitle = "${sale.customer} • ${sale.method}",
            docNumber = sale.id,
            sale = sale
        )
    )
}

internal fun MainViewModel.openReturnPdfPreviewImpl(ret: TransactionReturnEntity) {
    openDocumentPdfPreviewImpl(
        DocumentPdfPreviewPayload(
            kind = DocumentPdfKind.RETURN_NOTE,
            title = "Nota Retur · ${ret.id}",
            subtitle = "${ret.partyName} • Ref ${ret.refNumber}",
            docNumber = ret.id,
            ret = ret
        )
    )
}

internal fun MainViewModel.openGiroPdfPreviewImpl(giro: BilyetGiroEntity) {
    openDocumentPdfPreviewImpl(
        DocumentPdfPreviewPayload(
            kind = DocumentPdfKind.GIRO_MEMO,
            title = "Memo Bilyet Giro · ${giro.giroNumber}",
            subtitle = "${giro.supplier} • ${giro.bankName}",
            docNumber = giro.giroNumber,
            giro = giro
        )
    )
}

private fun MainViewModel.openDocumentPdfPreviewImpl(payload: DocumentPdfPreviewPayload) {
    val currentDest = currentUiState.destination
    val backDest = when (currentDest) {
        AppDestination.DOCUMENT_PDF_PREVIEW -> currentUiState.previousDestinationBeforePdf
        AppDestination.PURCHASE_EDITOR -> currentUiState.purchaseEditorOriginDestination
        AppDestination.GOODS_RECEIPT_EDITOR -> currentUiState.goodsReceiptOriginDestination
        AppDestination.MASTER_EDITOR -> currentUiState.activeMasterEditor?.originDestination ?: AppDestination.MASTER
        else -> currentDest
    }
    updateUiState {
        it.copy(
            activeSheet = null,
            previousDestinationBeforePdf = backDest,
            documentPdfPayload = payload,
            destination = AppDestination.DOCUMENT_PDF_PREVIEW
        )
    }
}

internal fun MainViewModel.closeDocumentPdfPreviewImpl() {
    val back = currentUiState.previousDestinationBeforePdf
    updateUiState {
        it.copy(
            destination = back,
            documentPdfPayload = null
        )
    }
}

internal suspend fun MainViewModel.loadDocumentPdfFileImpl(
    context: Context,
    payload: DocumentPdfPreviewPayload
): File? {
    val storeSettings = operational.state.value.storeSettings
    val storeName = storeSettings.namaPerusahaan.ifBlank {
        preferences.value.printerSettings.storeName.ifBlank { "BackOffice Toko" }
    }
    val storeMeta = listOf(storeSettings.alamat, storeSettings.telp)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

    // 1. Prioritaskan PDF resmi dari server untuk PO/GRN dan Struk Penjualan bila online
    if (currentUiState.isServerOnline) {
        val serverFile = when (payload.kind) {
            DocumentPdfKind.PURCHASE_ORDER -> payload.po?.let { fetchServerPurchasePdf(context, it.poNumber) }
            DocumentPdfKind.SALE_RECEIPT -> payload.sale?.let { fetchServerSaleReceiptPdf(context, it.id) }
            else -> null
        }
        if (serverFile != null) return serverFile
    }

    // 2. Fallback generator A4 lokal bergaya resmi
    return when (payload.kind) {
        DocumentPdfKind.PURCHASE_ORDER -> payload.po?.let {
            TransactionExporter.generatePurchaseOrderPdfFile(context, it, storeName, storeMeta)
        }
        DocumentPdfKind.SALE_RECEIPT -> payload.sale?.let {
            TransactionExporter.generateSalePdfFile(context, it, storeName, storeMeta)
        }
        DocumentPdfKind.RETURN_NOTE -> payload.ret?.let {
            TransactionExporter.generateReturnPdfFile(context, it, storeName, storeMeta)
        }
        DocumentPdfKind.GIRO_MEMO -> payload.giro?.let {
            TransactionExporter.generateGiroPdfFile(context, it, storeName, storeMeta)
        }
    }
}

internal fun writeTempDocumentPdf(context: Context, baseName: String, bytes: ByteArray): File {
    val dir = File(context.cacheDir, "doc_pdfs").apply { mkdirs() }
    val safeName = baseName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = File(dir, "$safeName.pdf")
    file.writeBytes(bytes)
    return file
}
