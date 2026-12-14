package com.example.wifiscannerqr

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.wifiscannerqr.security.CredentialGate
import com.example.wifiscannerqr.ui.MainScreen
import com.example.wifiscannerqr.wifi.WifiScanReceiver

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    // Receiver hasil scan. Nama action: WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.
    private val scanReceiver = WifiScanReceiver {
        viewModel.onScanResultsReceived()
    }

    /** Izin runtime Android 6.0+ untuk lokasi. */
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!granted) {
            viewModel.showMessage(
                "Izin lokasi ditolak. Daftar jaringan sekitar tidak tersedia."
            )
        }
    }

    /** Hasil verifikasi kunci layar. Password hanya tampil jika RESULT_OK. */
    private val credentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.revealPassword()
        } else {
            viewModel.showMessage("Verifikasi dibatalkan. Password tetap tersembunyi.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            // FLAG_SECURE hanya aktif selama password ditampilkan,
            // agar layar tidak bisa di-screenshot/direkam saat itu.
            LaunchedEffect(state.passwordVisible) {
                if (state.passwordVisible) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            MaterialTheme {
                MainScreen(
                    state = state,
                    onScan = { requestScan() },
                    onSsidChange = viewModel::onSsidChange,
                    onPasswordChange = viewModel::onPasswordChange,
                    onSecurityChange = viewModel::onSecurityChange,
                    onGenerateQr = viewModel::generateQr,
                    onTogglePassword = { togglePasswordVisibility() },
                    onMessageShown = viewModel::clearMessage
                )
            }
        }

        // Di Android 5.x izin cukup dideklarasikan di manifest (install-time).
        // Di Android 6.0+ izin lokasi harus diminta saat runtime.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !hasLocationPermission()) {
            requestLocationPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        // Daftarkan receiver hasil scan selama layar aktif.
        ContextCompat.registerReceiver(
            this,
            scanReceiver,
            WifiScanReceiver.intentFilter(),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        viewModel.refreshCurrentNetwork()
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(scanReceiver)
        } catch (ignored: IllegalArgumentException) {
            // Receiver memang belum terdaftar.
        }
    }

    override fun onStop() {
        super.onStop()
        // Password selalu disembunyikan ketika aplikasi ditinggalkan.
        viewModel.hidePassword()
    }

    private fun requestScan() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !hasLocationPermission()) {
            viewModel.showMessage("Izin lokasi diperlukan untuk membaca daftar jaringan.")
            requestLocationPermission()
            return
        }
        viewModel.startScan()
    }

    private fun requestLocationPermission() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Alur "Lihat Password":
     * - Perangkat tanpa kunci layar  -> tampilkan langsung.
     * - Perangkat dengan kunci layar -> jalankan intent verifikasi sistem.
     * - Intent null                  -> verifikasi tidak tersedia, jangan tampilkan.
     */
    private fun togglePasswordVisibility() {
        val state = viewModel.uiState.value
        if (state.passwordVisible) {
            viewModel.hidePassword()
            return
        }

        if (!CredentialGate.isDeviceSecure(this)) {
            viewModel.revealPassword()
            return
        }

        val intent = CredentialGate.createVerificationIntent(
            context = this,
            title = "Lihat password",
            description = "Verifikasi kunci layar untuk menampilkan password WiFi."
        )
        if (intent == null) {
            viewModel.showMessage("Verifikasi kunci layar tidak tersedia di perangkat ini.")
        } else {
            credentialLauncher.launch(intent)
        }
    }
}
