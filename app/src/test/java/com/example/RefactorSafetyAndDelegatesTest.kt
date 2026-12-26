package com.example

import com.example.data.api.ApiResult
import com.example.data.api.ConditionalJsonResult
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomePeriod
import com.example.data.api.KasirDtoMappers
import com.example.data.api.RawTrendRow
import com.example.data.api.safeConditionalJsonCall
import com.example.data.api.safeJsonCall
import com.example.data.api.safePdfCall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RefactorSafetyAndDelegatesTest {

    private fun errorResponse(code: Int, json: String, path: String = "/api/test"): Response<okhttp3.ResponseBody> {
        val req = Request.Builder().url("http://127.0.0.1$path").build()
        val raw = okhttp3.Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("HTTP $code")
            .build()
        return Response.error(json.toResponseBody("application/json".toMediaType()), raw)
    }

    @Test(expected = CancellationException::class)
    fun safeJsonCall_rethrowsCancellationException() = runBlocking {
        safeJsonCall { throw CancellationException("cancelled") }
        Unit
    }

    @Test(expected = CancellationException::class)
    fun safeConditionalJsonCall_rethrowsCancellationException() = runBlocking {
        safeConditionalJsonCall { throw CancellationException("cancelled") }
        Unit
    }

    @Test(expected = CancellationException::class)
    fun safePdfCall_rethrowsCancellationException() = runBlocking {
        val tmp = File.createTempFile("cancel_test", ".pdf")
        try {
            safePdfCall(tmp) { throw CancellationException("cancelled") }
        } finally {
            tmp.delete()
        }
        Unit
    }

    @Test
    fun safeJsonCall_mapsNetworkAndHttpErrorsCleanly() = runBlocking {
        val hostErr = safeJsonCall { throw UnknownHostException("no host") }
        assertTrue(hostErr is ApiResult.NetworkError)
        assertTrue((hostErr as ApiResult.NetworkError).message.contains("dijangkau", ignoreCase = true))

        val timeoutErr = safeJsonCall { throw SocketTimeoutException("timed out") }
        assertTrue(timeoutErr is ApiResult.NetworkError)
        assertTrue((timeoutErr as ApiResult.NetworkError).message.contains("timeout", ignoreCase = true))

        val unauth = safeJsonCall { errorResponse(401, """{"message":"Token expired"}""") }
        assertTrue(unauth is ApiResult.Unauthorized)
        assertEquals("Token expired", (unauth as ApiResult.Unauthorized).message)

        val badReq = safeJsonCall { errorResponse(400, """{"message":"Batas kredit terlampaui"}""") }
        assertTrue(badReq is ApiResult.HttpError)
        assertEquals(400, (badReq as ApiResult.HttpError).code)
        assertEquals("Batas kredit terlampaui", badReq.message)

        val notMod = safeConditionalJsonCall {
            errorResponse(304, "")
        }
        assertTrue(notMod is ConditionalJsonResult.NotModified)
    }

    @Test
    fun homeDashboardParser_handlesWeeklyBucketsWithoutNpe() {
        val window = HomeDashboardParser.resolveDateWindow(HomePeriod.THIS_MONTH)
        val rawRows = listOf(
            RawTrendRow(rawPeriod = "W1", isoDate = "", yearMonth = "", revenue = 100_000L, profit = 20_000L, txCount = 2),
            RawTrendRow(rawPeriod = "w 3", isoDate = "", yearMonth = "", revenue = 300_000L, profit = 60_000L, txCount = 5),
            RawTrendRow(rawPeriod = "periode tidak valid", isoDate = "2020-01-01", yearMonth = "", revenue = 50_000L, profit = 10_000L, txCount = 1)
        )
        val points = HomeDashboardParser.buildFixedChartSeries(rawRows, window)
        assertEquals(4, points.size)
        assertEquals("W1", points[0].label)
        assertEquals(100_000L, points[0].revenue)
        assertEquals("W3", points[2].label)
        assertEquals(300_000L, points[2].revenue)
    }

    @Test
    fun purchasingMeta_nullAndEmptySafe() {
        assertNull(KasirDtoMappers.parsePurchasingMeta("{}"))
        val parsed = KasirDtoMappers.parsePurchasingMeta(
            """{"meta":{"poCount":null,"poTotal":0,"receivedCount":2,"receivedTotal":500000}}"""
        )
        assertNotNull(parsed)
        assertEquals(0, parsed?.poCount)
        assertEquals(2, parsed?.receivedCount)
        assertEquals(2, parsed?.total)
        assertEquals(500_000L, parsed?.totalBeli)
    }
}
