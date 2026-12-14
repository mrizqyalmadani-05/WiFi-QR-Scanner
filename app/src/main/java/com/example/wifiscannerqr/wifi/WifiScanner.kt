package com.example.wifiscannerqr.wifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.text.format.Formatter

/** Data jaringan yang sedang tersambung. */
data class CurrentNetwork(
    val ssid: String,
    val signalLevel: Int,
    val securityLabel: String,
    val ipAddress: String
)

/** Data satu jaringan yang terdeteksi lewat scan. */
data class ScannedNetwork(
    val ssid: String,
    val signalLevel: Int,
    val securityLabel: String
)

/**
 * Logika deteksi WiFi memakai WifiManager.
 *
 * Semua pembacaan SSID dan hasil scan membutuhkan izin lokasi pada
 * Android 8.1+ (dan izin runtime pada Android 6.0+).
 */
class WifiScanner(context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    val isWifiEnabled: Boolean get() = wifiManager.isWifiEnabled

    /** Meminta sistem memulai scan. Mengembalikan false jika ditolak/dibatasi. */
    fun startScan(): Boolean {
        return try {
            wifiManager.startScan()
        } catch (e: SecurityException) {
            // Izin lokasi belum diberikan.
            false
        }
    }

    /**
     * Membaca jaringan yang sedang tersambung.
     * WifiManager.connectionInfo deprecated sejak Android 12, tetapi tetap
     * dipakai di sini karena target aplikasi adalah Android 5.0-9.0.
     */
    @Suppress("DEPRECATION")
    fun readCurrentNetwork(): CurrentNetwork? {
        val info = wifiManager.connectionInfo ?: return null
        val ssid = info.getSSID().orEmpty().unquoteSsid()
        if (!isValidSsid(ssid)) return null

        // calculateSignalLevel(rssi, 100) menghasilkan bucket 0..99 (perkiraan).
        val level = WifiManager.calculateSignalLevel(info.getRssi(), SIGNAL_BUCKETS)

        // Formatter.formatIpAddress deprecated dan hanya mendukung IPv4.
        // Untuk jaringan IPv6-only nilainya 0.0.0.0.
        val ip = Formatter.formatIpAddress(info.getIpAddress())

        return CurrentNetwork(
            ssid = ssid,
            signalLevel = level,
            securityLabel = securityLabelForSsid(ssid),
            ipAddress = if (info.getIpAddress() == 0) "-" else ip
        )
    }

    /**
     * Membaca daftar jaringan sekitar. Hasil bisa kosong jika izin lokasi
     * belum diberikan atau layanan lokasi belum aktif.
     */
    @Suppress("DEPRECATION")
    fun readScanResults(): List<ScannedNetwork> {
        val results = try {
            wifiManager.scanResults
        } catch (e: SecurityException) {
            return emptyList()
        }
        val currentSsid = readCurrentNetwork()?.ssid

        return results
            .mapNotNull { result ->
                val ssid = result.SSID.orEmpty().unquoteSsid()
                if (!isValidSsid(ssid) || ssid == currentSsid) return@mapNotNull null
                ScannedNetwork(
                    ssid = ssid,
                    signalLevel = WifiManager.calculateSignalLevel(result.level, SIGNAL_BUCKETS),
                    securityLabel = securityLabelFromCapabilities(result.capabilities)
                )
            }
            .distinctBy { it.ssid }
            .sortedByDescending { it.signalLevel }
    }

    /**
     * Jenis keamanan jaringan tersambung hanya bisa diketahui dengan
     * mencocokkan SSID ke hasil scan.
     */
    @Suppress("DEPRECATION")
    private fun securityLabelForSsid(ssid: String): String {
        val results = try {
            wifiManager.scanResults
        } catch (e: SecurityException) {
            return "Tidak diketahui"
        }
        val capabilities = results.firstOrNull {
            it.SSID.orEmpty().unquoteSsid() == ssid
        }?.capabilities ?: return "Tidak diketahui"
        return securityLabelFromCapabilities(capabilities)
    }

    private fun securityLabelFromCapabilities(capabilities: String): String = when {
        capabilities.contains("WPA3", ignoreCase = true) -> "WPA3"
        capabilities.contains("WPA2", ignoreCase = true) ||
            capabilities.contains("RSN", ignoreCase = true) -> "WPA2"
        capabilities.contains("WPA", ignoreCase = true) -> "WPA"
        capabilities.contains("WEP", ignoreCase = true) -> "WEP"
        else -> "Terbuka"
    }

    companion object {
        // Jumlah bucket sinyal. Nilai 100 dipakai agar mirip persentase,
        // walaupun tetap hanya perkiraan.
        const val SIGNAL_BUCKETS = 100
    }
}

/**
 * Menerima broadcast WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.
 * Didaftarkan di onResume dan dilepas di onPause oleh MainActivity.
 */
class WifiScanReceiver(
    private val onResultsAvailable: () -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
            onResultsAvailable()
        }
    }

    companion object {
        fun intentFilter(): IntentFilter =
            IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
    }
}

/** WifiManager kadang mengembalikan SSID dengan tanda kutip. */
private fun String.unquoteSsid(): String =
    if (length >= 2 && startsWith('"') && endsWith('"')) substring(1, length - 1) else this

/**
 * SSID dianggap tidak valid jika kosong, "<unknown ssid>", atau berupa
 * alamat MAC tersamar ("0x...").
 */
private fun isValidSsid(ssid: String): Boolean =
    ssid.isNotBlank() &&
        !ssid.contains("<unknown ssid>", ignoreCase = true) &&
        !ssid.startsWith("0x", ignoreCase = true)
