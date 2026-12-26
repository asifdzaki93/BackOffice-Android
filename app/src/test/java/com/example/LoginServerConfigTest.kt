package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.api.DiscoveredServer
import com.example.data.api.KasirApiClient
import com.example.data.api.LanScanEvent
import com.example.data.api.LanServerScanner
import com.example.data.api.ServerHealthResult
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.BackOfficeTheme
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoginServerConfigTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun normalizeBaseUrl_infersHttpForLocalAndHttpsForTunnel() {
        assertEquals("http://192.168.1.10:5050/", KasirApiClient.normalizeBaseUrl("192.168.1.10:5050"))
        assertEquals("http://192.168.1.10/", KasirApiClient.normalizeBaseUrl("192.168.1.10"))
        assertEquals("http://localhost:5050/", KasirApiClient.normalizeBaseUrl("localhost:5050"))
        assertEquals("http://kasir.local:5050/", KasirApiClient.normalizeBaseUrl("kasir.local:5050"))
        assertEquals("http://10.0.2.2:5050/", KasirApiClient.normalizeBaseUrl("10.0.2.2:5050/swagger"))
        assertEquals("https://kasir.sarungtambalan.my.id/", KasirApiClient.normalizeBaseUrl("kasir.sarungtambalan.my.id"))
        assertEquals("https://kasir.sarungtambalan.my.id/", KasirApiClient.normalizeBaseUrl("https://kasir.sarungtambalan.my.id/api"))
        assertEquals("https://8.8.8.8/", KasirApiClient.normalizeBaseUrl("8.8.8.8"))
        assertEquals("https://public.tokobaru.id:5050/", KasirApiClient.normalizeBaseUrl("public.tokobaru.id:5050"))
        assertEquals(null, KasirApiClient.normalizeBaseUrl("   "))
    }

    @Test
    fun cleartextPolicy_allowsOnlyPrivateLanHosts() {
        assertTrue(KasirApiClient.isPrivateLanHost("192.168.1.10"))
        assertTrue(KasirApiClient.isPrivateLanHost("10.0.2.2"))
        assertTrue(KasirApiClient.isPrivateLanHost("172.16.0.5"))
        assertTrue(KasirApiClient.isPrivateLanHost("localhost"))
        assertTrue(KasirApiClient.isPrivateLanHost("kasir.local"))
        assertFalse(KasirApiClient.isPrivateLanHost("172.32.0.1"))
        assertFalse(KasirApiClient.isPrivateLanHost("8.8.8.8"))
        assertFalse(KasirApiClient.isPrivateLanHost("kasir.sarungtambalan.my.id"))
    }

    @Test
    fun lanHealthParser_acceptsKasirJsonAndRejectsHtmlOrErrors() {
        assertTrue(LanServerScanner.isKasirHealthResponse(200, "application/json", """{"status":"ok","service":"Kasir API","version":"2.4"}"""))
        assertTrue(LanServerScanner.isKasirHealthResponse(200, "text/plain", "OK"))
        assertFalse(LanServerScanner.isKasirHealthResponse(500, "application/json", """{"status":"error"}"""))
        assertFalse(LanServerScanner.isKasirHealthResponse(200, "text/html", "<!DOCTYPE html><html><body>Router</body></html>"))
        assertEquals("Kasir API • v2.4", LanServerScanner.parseHealthLabel("""{"service":"Kasir API","version":"2.4"}"""))
    }

    @Test
    fun loginScreen_hidesServerUrl_autoScansOnGearClick_andSavesDiscoveredServer() {
        var scanStartedCount = 0
        var savedUrl = ""
        var loginServerUsed = ""
        val discovered = DiscoveredServer(
            baseUrl = "http://192.168.1.55:5050/",
            host = "192.168.1.55:5050",
            latencyMs = 14L,
            label = "Kasir API • v2.4"
        )

        composeRule.setContent {
            BackOfficeTheme {
                LoginScreen(
                    initialServerUrl = "https://kasir.sarungtambalan.my.id",
                    onServerUrlSaved = { savedUrl = it },
                    onLogin = { url, _, _ -> loginServerUsed = url },
                    healthChecker = { url ->
                        ServerHealthResult(
                            isOnline = url.contains("192.168.1.55"),
                            normalizedUrl = url,
                            latencyMs = 14L,
                            label = "Kasir API",
                            errorMessage = "Tidak dapat terhubung ke server."
                        )
                    },
                    lanScanner = { port ->
                        assertEquals(5050, port)
                        scanStartedCount += 1
                        flow {
                            emit(LanScanEvent.Progress(10, 254))
                            emit(LanScanEvent.Found(discovered))
                            emit(LanScanEvent.Completed(foundCount = 1))
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()

        // Server URL input is completely hidden on Login screen
        composeRule.onAllNodesWithTag("login_server_input").assertCountEquals(0)
        composeRule.onNodeWithTag("login_server_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("login_server_status_dot").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pengaturan server, tidak terhubung").assertIsDisplayed()

        // Open gear bottom sheet -> auto-scan triggers immediately
        composeRule.onNodeWithTag("login_server_settings_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, scanStartedCount)
        composeRule.onNodeWithTag("server_config_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("server_discovered_192.168.1.55:5050").performScrollTo().assertIsDisplayed()

        // Tap discovered server -> verifies /api/app/health, saves, and turns dot green
        composeRule.onNodeWithTag("server_discovered_192.168.1.55:5050").performClick()
        composeRule.waitForIdle()
        assertEquals("http://192.168.1.55:5050/", savedUrl)
        composeRule.onNodeWithContentDescription("Pengaturan server, terhubung").assertIsDisplayed()

        // Submitting login uses the newly verified LAN server URL
        composeRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("http://192.168.1.55:5050/", loginServerUsed)
    }

    @Test
    fun loginScreen_manualTunnelUrl_showsErrorOnFailedHealth_thenSavesOnSuccess() {
        var savedUrl = ""

        composeRule.setContent {
            BackOfficeTheme {
                LoginScreen(
                    initialServerUrl = "https://old.example.com",
                    onServerUrlSaved = { savedUrl = it },
                    onLogin = { _, _, _ -> },
                    healthChecker = { url ->
                        if (url == "https://tunnel.tokobaru.my.id/") {
                            ServerHealthResult(
                                isOnline = true,
                                normalizedUrl = url,
                                latencyMs = 32L,
                                label = "Kasir API"
                            )
                        } else {
                            ServerHealthResult(
                                isOnline = false,
                                normalizedUrl = url,
                                errorMessage = "Server tidak merespons pada /api/app/health."
                            )
                        }
                    },
                    lanScanner = {
                        flow { emit(LanScanEvent.Completed(foundCount = 0)) }
                    }
                )
            }
        }

        composeRule.onNodeWithTag("login_server_settings_button").performClick()
        composeRule.waitForIdle()

        val urlInput = composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("server_config_url_input"))
        )

        // Failed health check keeps sheet open with inline error and does NOT save
        urlInput.performTextClearance()
        urlInput.performTextInput("https://mati.tokobaru.my.id")
        composeRule.onNodeWithTag("server_config_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals("", savedUrl)
        composeRule.onNodeWithTag("server_config_feedback").assertIsDisplayed()
        composeRule.onNodeWithText("Server tidak merespons pada /api/app/health.").assertIsDisplayed()

        // Valid tunnel domain without scheme normalizes to https://, verifies, and saves
        urlInput.performTextClearance()
        urlInput.performTextInput("tunnel.tokobaru.my.id")
        composeRule.onNodeWithTag("server_config_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals("https://tunnel.tokobaru.my.id/", savedUrl)
        composeRule.onNodeWithContentDescription("Pengaturan server, terhubung").assertIsDisplayed()
    }
}
