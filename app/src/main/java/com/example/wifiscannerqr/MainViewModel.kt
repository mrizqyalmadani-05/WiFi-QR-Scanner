package com.example.wifiscannerqr

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.wifiscannerqr.qr.WifiQrGenerator
import com.example.wifiscannerqr.qr.WifiSecurity
import com.example.wifiscannerqr.wifi.CurrentNetwork
import com.example.wifiscannerqr.wifi.ScannedNetwork
import com.example.wifiscannerqr.wifi.WifiScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Seluruh state layar utama. Password tidak pernah disimpan permanen. */
data class MainUiState(
    val currentNetwork: CurrentNetwork? = null,
    val nearbyNetworks: List<ScannedNetwork> = emptyList(),
    val isScanning: Boolean = false,
    val wifiEnabled: Boolean = true,
    val message: String? = null,
    val ssidInput: String = "",
    val passwordInput: String = "",
    val securityInput: WifiSecurity = WifiSecurity.WPA,
    val qrString: String = "",
    val qrBitmap: Bitmap? = null,
    val passwordVisible: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = WifiScanner(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var scanTimeoutJob: Job? = null

    init {
        refreshCurrentNetwork()
    }

    /** Membaca ulang jaringan yang sedang tersambung. */
    fun refreshCurrentNetwork() {
        if (!scanner.isWifiEnabled) {
            _uiState.update { it.copy(wifiEnabled = false, currentNetwork = null) }
            return
        }
        _uiState.update {
            it.copy(wifiEnabled = true, currentNetwork = scanner.readCurrentNetwork())
        }
    }

    /** Memulai scan. Hasil sebenarnya datang lewat broadcast. */
    fun startScan() {
        if (!scanner.isWifiEnabled) {
            _uiState.update {
                it.copy(wifiEnabled = false, message = "Aktifkan WiFi terlebih dahulu.")
            }
            return
        }

        val started = scanner.startScan()
        refreshCurrentNetwork()

        if (!started) {
            // Android 9+ membatasi scan (±4 kali/2 menit untuk app foreground).
            _uiState.update {
                it.copy(
                    isScanning = false,
                    message = "Scan ditolak atau dibatasi sistem (maksimal ±4 kali dalam 2 menit). " +
                        "Menampilkan hasil terakhir."
                )
            }
            return
        }

        _uiState.update { it.copy(isScanning = true, message = null) }

        // Timeout: jika broadcast tidak datang dalam 10 detik, hentikan indikator.
        scanTimeoutJob?.cancel()
        scanTimeoutJob = viewModelScope.launch {
            delay(SCAN_TIMEOUT_MS)
            if (_uiState.value.isScanning) {
                _uiState.update {
                    it.copy(isScanning = false, message = "Scan timeout. Menampilkan hasil terakhir.")
                }
            }
        }
    }

    /** Dipanggil ketika broadcast hasil scan diterima. */
    fun onScanResultsReceived() {
        scanTimeoutJob?.cancel()
        refreshCurrentNetwork()
        _uiState.update {
            it.copy(nearbyNetworks = scanner.readScanResults(), isScanning = false)
        }
    }

    fun onSsidChange(value: String) = _uiState.update { it.copy(ssidInput = value) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(passwordInput = value) }

    fun onSecurityChange(value: WifiSecurity) = _uiState.update { it.copy(securityInput = value) }

    /** Membuat string dan bitmap QR dari input pengguna. */
    fun generateQr() {
        val state = _uiState.value
        if (state.ssidInput.isBlank()) {
            showMessage("SSID tidak boleh kosong.")
            return
        }
        val content = WifiQrGenerator.buildWifiQrString(
            ssid = state.ssidInput,
            password = state.passwordInput,
            security = state.securityInput
        )
        val bitmap = WifiQrGenerator.generateBitmap(content)
        _uiState.update {
            // Sembunyikan lagi password setiap kali QR baru dibuat.
            it.copy(qrString = content, qrBitmap = bitmap, passwordVisible = false)
        }
    }

    fun revealPassword() = _uiState.update { it.copy(passwordVisible = true) }

    fun hidePassword() = _uiState.update { it.copy(passwordVisible = false) }

    fun showMessage(message: String) = _uiState.update { it.copy(message = message) }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    companion object {
        private const val SCAN_TIMEOUT_MS = 10_000L
    }
}
