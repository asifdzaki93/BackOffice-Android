package com.example

import com.example.data.OperationalRepository
import com.example.data.api.ApiResult
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import com.example.data.api.KasirApiClient
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExcelTransferContractTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun parseMetadata_sortsByDependencyOrder_andPreservesColumns() {
        val json = """
            {
              "success": true,
              "data": {
                "supportedFormats": ["xlsx", "xls"],
                "sheets": [
                  { "name": "Konversi", "tableName": "KONVERSI", "dependencyOrder": 8, "columns": ["KODE", "SATUAN", "ISI"] },
                  { "name": "Barang", "tableName": "BARANG", "dependencyOrder": 7, "columns": ["KODE", "NAMA", "HRGBELI", "HRGJUAL"] },
                  { "name": "Divisi", "tableName": "DIVISI", "dependencyOrder": 1, "columns": ["KODE", "NAMA"] }
                ]
              },
              "error": null
            }
        """.trimIndent()

        val meta = ExcelTransferRules.parseMetadata(json)
        assertEquals(listOf("xlsx", "xls"), meta.supportedFormats)
        assertEquals(listOf("Divisi", "Barang", "Konversi"), meta.sheets.map { it.name })
        assertEquals(4, meta.sheets[1].columns.size)
        assertEquals("DIVISI", meta.sheets[0].tableName)
    }

    @Test
    fun parseImportResult_parsesIssuesAndEnforcesStrictZeroErrorGuard() {
        val errorJson = """
            {
              "success": true,
              "data": {
                "dryRun": true,
                "fileName": "Master_Test.xlsx",
                "format": "xlsx",
                "updateExisting": true,
                "updateStock": false,
                "totalRows": 10,
                "totalInserted": 6,
                "totalUpdated": 2,
                "totalSkipped": 1,
                "totalErrors": 1,
                "sheets": [
                  {
                    "sheetName": "Barang",
                    "totalRows": 10,
                    "inserted": 6,
                    "updated": 2,
                    "skipped": 1,
                    "errors": 1,
                    "issues": [
                      { "rowNumber": 4, "code": "BRG001", "severity": "error", "message": "SATUAN tidak ditemukan." },
                      { "rowNumber": 7, "code": "BRG009", "severity": "warning", "message": "Margin nol." }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val previewWithErrors = ExcelTransferRules.parseImportResult(errorJson)
        assertTrue(previewWithErrors.dryRun)
        assertEquals(1, previewWithErrors.totalErrors)
        assertEquals(2, previewWithErrors.sheets.first().issues.size)
        assertTrue(previewWithErrors.sheets.first().issues[0].isError)
        assertFalse(previewWithErrors.sheets.first().issues[1].isError)
        assertFalse(
            "Commit must be strictly blocked when totalErrors > 0",
            ExcelTransferRules.canCommitImport(previewWithErrors, isBusy = false)
        )

        val cleanPreview = previewWithErrors.copy(totalErrors = 0)
        assertTrue(ExcelTransferRules.canCommitImport(cleanPreview, isBusy = false))
        assertFalse(ExcelTransferRules.canCommitImport(cleanPreview, isBusy = true))
        assertFalse(ExcelTransferRules.canCommitImport(cleanPreview.copy(totalRows = 0), isBusy = false))
        assertFalse(ExcelTransferRules.canCommitImport(cleanPreview.copy(dryRun = false), isBusy = false))
        assertFalse(ExcelTransferRules.canCommitImport(null, isBusy = false))
    }

    @Test
    fun parseContentDispositionFileName_handlesStandardRfc5987AndPathTraversal() {
        assertEquals(
            "Export_Master_SIMPOS_20261223_080000.xlsx",
            ExcelTransferRules.parseContentDispositionFileName(
                """attachment; filename="Export_Master_SIMPOS_20261223_080000.xlsx"""",
                "fallback.xlsx"
            )
        )
        assertEquals(
            "Template Grosir.xls",
            ExcelTransferRules.parseContentDispositionFileName(
                "attachment; filename*=UTF-8''Template%20Grosir.xls",
                "fallback.xls"
            )
        )
        assertEquals(
            "evil.xlsx",
            ExcelTransferRules.parseContentDispositionFileName(
                """attachment; filename="../../etc/evil.xlsx"""",
                "fallback.xlsx"
            )
        )
        assertEquals(
            "fallback.xlsx",
            ExcelTransferRules.parseContentDispositionFileName(null, "fallback.xlsx")
        )
    }

    @Test
    fun validateImportFile_checksExtensionEmptyAnd50MbLimit() {
        assertNull(ExcelTransferRules.validateImportFile("master.xlsx", 2048L))
        assertNull(ExcelTransferRules.validateImportFile("master.xls", ExcelTransferRules.MAX_FILE_SIZE_BYTES))
        assertNotNull(ExcelTransferRules.validateImportFile("master.csv", 100L))
        assertNotNull(ExcelTransferRules.validateImportFile("master.xlsx", 0L))
        assertNotNull(
            ExcelTransferRules.validateImportFile("huge.xlsx", ExcelTransferRules.MAX_FILE_SIZE_BYTES + 1L)
        )
    }

    @Test
    fun repository_wiresExportTemplateAndMultipartImportEndpointsCorrectly() = runBlocking {
        val captured = mutableListOf<Pair<Request, String>>()
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val bodyStr = req.body?.let { rb ->
                val buf = Buffer()
                rb.writeTo(buf)
                buf.readUtf8()
            }.orEmpty()
            captured.add(req to bodyStr)

            when (req.url.encodedPath) {
                "/api/admin/excel/export" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", ExcelTransferRules.XLS_MIME)
                    .header("Content-Disposition", """attachment; filename="Export_Test.xls"""")
                    .body("XLS-BINARY-DATA".toResponseBody(ExcelTransferRules.XLS_MIME.toMediaType()))
                    .build()

                "/api/admin/excel/template" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", ExcelTransferRules.XLSX_MIME)
                    .header("Content-Disposition", """attachment; filename="Template_Test.xlsx"""")
                    .body("XLSX-TEMPLATE".toResponseBody(ExcelTransferRules.XLSX_MIME.toMediaType()))
                    .build()

                "/api/admin/excel/import" -> {
                    val isDryRun = req.url.queryParameter("dryRun")?.toBooleanStrictOrNull() ?: true
                    val json = """
                        {
                          "success": true,
                          "data": {
                            "dryRun": $isDryRun,
                            "fileName": "upload.xlsx",
                            "format": "xlsx",
                            "updateExisting": true,
                            "updateStock": false,
                            "totalRows": 2,
                            "totalInserted": 2,
                            "totalUpdated": 0,
                            "totalSkipped": 0,
                            "totalErrors": 0,
                            "sheets": []
                          }
                        }
                    """.trimIndent()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(json.toResponseBody("application/json".toMediaType()))
                        .build()
                }

                else -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test/",
            extraInterceptor = interceptor
        )
        apiClient.updateToken("jwt-secret-test")
        val repo = OperationalRepository(apiClient)

        val exportRes = repo.downloadAdminExcel(
            kind = ExcelTransferKind.EXPORT,
            sheets = "Barang,Konversi",
            format = "xls",
            includeInactive = true,
            targetDir = tempDir.newFolder("reports")
        )
        assertTrue(exportRes is ApiResult.Success)
        val exportPayload = (exportRes as ApiResult.Success).data
        assertEquals("Export_Test.xls", exportPayload.fileName)
        assertTrue(exportPayload.file.exists())

        val exportReq = captured[0].first
        assertEquals("Bearer jwt-secret-test", exportReq.header("Authorization"))
        assertEquals("Barang,Konversi", exportReq.url.queryParameter("sheets"))
        assertEquals("xls", exportReq.url.queryParameter("format"))
        assertEquals("true", exportReq.url.queryParameter("includeInactive"))

        val tplRes = repo.downloadAdminExcel(
            kind = ExcelTransferKind.TEMPLATE,
            sheets = "all",
            format = "xlsx",
            includeInactive = false,
            targetDir = tempDir.newFolder("tpl")
        )
        assertTrue(tplRes is ApiResult.Success)
        assertEquals("Template_Test.xlsx", (tplRes as ApiResult.Success).data.fileName)

        val fakeExcel: File = tempDir.newFile("upload.xlsx").apply { writeText("PK-EXCEL") }
        val dryRes = repo.importAdminExcel(
            file = fakeExcel,
            fileName = "upload.xlsx",
            format = "xlsx",
            dryRun = true,
            sheets = "all",
            updateExisting = true,
            updateStock = false
        )
        assertTrue(dryRes is ApiResult.Success)
        assertTrue((dryRes as ApiResult.Success).data.dryRun)
        val dryReq = captured[2]
        assertEquals("true", dryReq.first.url.queryParameter("dryRun"))
        assertEquals("true", dryReq.first.url.queryParameter("updateExisting"))
        assertEquals("false", dryReq.first.url.queryParameter("updateStock"))
        assertTrue("Multipart must use field name 'file'", dryReq.second.contains("""name="file""""))

        val commitRes = repo.importAdminExcel(
            file = fakeExcel,
            fileName = "upload.xlsx",
            format = "xlsx",
            dryRun = false,
            sheets = "Barang",
            updateExisting = true,
            updateStock = false
        )
        assertTrue(commitRes is ApiResult.Success)
        assertFalse((commitRes as ApiResult.Success).data.dryRun)
        assertEquals("false", captured[3].first.url.queryParameter("dryRun"))
        assertEquals("Barang", captured[3].first.url.queryParameter("sheets"))
    }
}
