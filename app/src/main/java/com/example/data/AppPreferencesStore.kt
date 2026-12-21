package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.BackdropSurface
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "backoffice_prefs")

data class AppPreferences(
    val isDarkMode: Boolean = false,
    val isHighContrast: Boolean = false,
    val surfaceMode: BackdropSurface = BackdropSurface.MICA,
    val labelSize: String = "33 x 15 mm (3 Kolom)",
    val printerDpi: String = "203 DPI",
    val serverUrl: String = "https://api.kasir-toko.local/v2"
)

class AppPreferencesStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val SURFACE_MODE = stringPreferencesKey("surface_mode")
        val LABEL_SIZE = stringPreferencesKey("label_size")
        val PRINTER_DPI = stringPreferencesKey("printer_dpi")
        val SERVER_URL = stringPreferencesKey("server_url")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val surfaceStr = prefs[Keys.SURFACE_MODE] ?: BackdropSurface.MICA.name
        AppPreferences(
            isDarkMode = prefs[Keys.DARK_MODE] ?: false,
            isHighContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            surfaceMode = if (surfaceStr == BackdropSurface.ACRYLIC.name) {
                BackdropSurface.ACRYLIC
            } else {
                BackdropSurface.MICA
            },
            labelSize = prefs[Keys.LABEL_SIZE] ?: "33 x 15 mm (3 Kolom)",
            printerDpi = prefs[Keys.PRINTER_DPI] ?: "203 DPI",
            serverUrl = prefs[Keys.SERVER_URL] ?: "https://api.kasir-toko.local/v2"
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setHighContrast(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setSurfaceMode(mode: BackdropSurface) {
        context.dataStore.edit { it[Keys.SURFACE_MODE] = mode.name }
    }

    suspend fun setLabelSize(size: String) {
        context.dataStore.edit { it[Keys.LABEL_SIZE] = size }
    }

    suspend fun setPrinterDpi(dpi: String) {
        context.dataStore.edit { it[Keys.PRINTER_DPI] = dpi }
    }

    suspend fun setServerUrl(url: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = url }
    }
}
