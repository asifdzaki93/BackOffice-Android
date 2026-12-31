# SIMPOS BackOffice Android

![Version](https://img.shields.io/badge/version-1.2.0-blue)
![Platform](https://img.shields.io/badge/platform-Android%207.0%2B%20(API%2024%2B)-3DDC84)
![Language](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%7C%20Material%203-7F52FF)
![Icons](https://img.shields.io/badge/icons-Fluent%20System%20Icons-0078D6)

Aplikasi mobile pendamping **SIMPOS BackOffice** berbasis **Kotlin & Jetpack Compose** untuk memantau performa toko secara *real-time*, mengelola master barang & stok gudang, menerima pembelian dengan bantuan **OCR/AI**, serta berinteraksi dengan **Asisten Data AI** langsung dari perangkat Android.

---

## Ekosistem SIMPOS

| Komponen | Repository | Deskripsi |
| --- | --- | --- |
| **API Service** | [asifdzaki93/KasirApiService](https://github.com/asifdzaki93/KasirApiService) | Backend REST API bridge ke Firebird 2.5 (`DATA.FDB`), PDF, AI proxy, & Tunnel |
| **BackOffice Desktop** | [asifdzaki93/BackOffice](https://github.com/asifdzaki93/BackOffice) | Manajemen master data, pembelian, inventori, analitik, PDF, & Utility (WinUI 3) |
| **FrontDesk POS** | [asifdzaki93/FrontDesk](https://github.com/asifdzaki93/FrontDesk) | Aplikasi kasir *keyboard-first*, multi-payment, & cetak thermal ESC/POS (WinUI 3) |
| **BackOffice Android** | [asifdzaki93/BackOffice-Android](https://github.com/asifdzaki93/BackOffice-Android) | Aplikasi monitoring, master, pembelian, & scanner barcode mobile (Compose) |

---

## Fitur Utama

- **Dashboard & Analitik Real-Time:** Pantau omzet, laba kotor, transaksi penjualan, serta laporan ringkas langsung dari HP.
- **Master Barang & Stok Gudang (Offline-First):** Caching lokal menggunakan **Room Database** (`GudangStockCacheEntity`) agar pencarian barang & cek stok tetap responsif bahkan saat koneksi tidak stabil.
- **Pembelian, PO, Konsinyasi & Penerimaan:**
  - Alur pembuatan PO, penerimaan barang ke stok gudang, sanitasi metode pembayaran (tunai/kredit/transfer), dan pengelolaan konsinyasi.
  - **Scan Faktur AI (OCR):** Ekstraksi otomatis item nota pembelian dan pencocokan (*matching*) ke master barang.
- **Scanner Barcode Kamera:** Pemindaian barcode cepat berbasis **CameraX** + **ML Kit Barcode Scanning**.
- **Asisten Data AI:** Tanya data penjualan, stok menipis, dan rekomendasi restok menggunakan konfigurasi AI terpusat dari server `KasirApiService`.
- **Koneksi Fleksibel (LAN & Jarak Jauh):** Mendukung alamat lokal (`http://<IP-LAN>:5050`) maupun URL publik **Cloudflare Auto-Tunnel** melalui pemindaian QR Pairing dari aplikasi API.

---

## Teknologi & Arsitektur

- **UI:** Jetpack Compose, Material 3, **Microsoft Fluent System Icons** (`fluent-system-icons`)
- **State & Lifecycle:** ViewModel, Kotlin Coroutines, StateFlow
- **Networking:** Retrofit, OkHttp, Logging Interceptor, Moshi (KSP codegen)
- **Local Storage:** Room Database (KSP) & DataStore Preferences
- **Kamera & AI:** CameraX, ML Kit Barcode Scanning, Firebase AI / App Check

```text
BackOffice-android/
├── app/
│   ├── build.gradle.kts        # Konfigurasi aplikasi, dependency, & signing via env var
│   └── src/
│       ├── main/java/com/example/
│       │   ├── data/           # Repository, API client, Room entities/DAO, DraftStore, AI coordinator
│       │   └── ui/             # Screens, Compose components, & ViewModels
│       └── test/               # Unit test (JUnit, Robolectric, Coroutines Test)
└── gradle/                     # Version catalog (libs.versions.toml)
```

---

## Prasyarat

- **JDK 17**
- **Android SDK** (`minSdk 24`, `compileSdk 37`, `targetSdk 37`)
- **KasirApiService** aktif (LAN atau Cloudflare Tunnel)

## Konfigurasi Lingkungan

Salin file contoh environment bila tersedia (`.env.example` → `.env`) untuk kebutuhan plugin Secrets Gradle. **Jangan pernah meng-commit `.env`, keystore (`.jks`), atau password ke repository.**

## Build & Pengujian

```powershell
# Jalankan unit test
& "C:\Program Files\Git\bin\bash.exe" -c "./gradlew testDebugUnitTest --no-daemon"

# Build Debug APK
& "C:\Program Files\Git\bin\bash.exe" -c "./gradlew assembleDebug --no-daemon"
```

### Build Signed Release APK

Siapkan variabel environment penandatanganan hanya pada sesi terminal saat build (file `.jks` disimpan di luar repository):

```powershell
$env:KEYSTORE_PATH  = "<path-ke-file-keystore.jks>"
$env:STORE_PASSWORD = "<store-password>"
$env:KEY_PASSWORD   = "<key-password>"

& "C:\Program Files\Git\bin\bash.exe" -c "./gradlew assembleRelease --no-daemon"

# Bersihkan variabel sensitif setelah selesai
Remove-Item Env:STORE_PASSWORD, Env:KEY_PASSWORD, Env:KEYSTORE_PATH -ErrorAction SilentlyContinue
```

Hasil APK berada di `app\build\outputs\apk\release\app-release.apk`.

---

## Rilis

Unduh APK rilis terbaru yang telah ditandatangani melalui halaman [Releases](https://github.com/asifdzaki93/BackOffice-Android/releases).

