package com.example.wifiscannerqr.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wifiscannerqr.MainUiState
import com.example.wifiscannerqr.qr.WifiSecurity
import com.example.wifiscannerqr.wifi.ScannedNetwork

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainUiState,
    onScan: () -> Unit,
    onSsidChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSecurityChange: (WifiSecurity) -> Unit,
    onGenerateQr: () -> Unit,
    onTogglePassword: () -> Unit,
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // Tampilkan pesan sebagai snackbar, lalu bersihkan agar tidak berulang.
    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onMessageShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("WiFi QR Scanner") })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CurrentNetworkCard(state)

            Button(
                onClick = onScan,
                enabled = !state.isScanning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isScanning) "Memindai..." else "Scan Sekarang")
            }

            if (!state.wifiEnabled) {
                Text(
                    text = "WiFi mati. Aktifkan WiFi terlebih dahulu.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            NearbyNetworksSection(state.nearbyNetworks)

            HorizontalDivider()

            QrForm(
                ssid = state.ssidInput,
                password = state.passwordInput,
                security = state.securityInput,
                passwordVisible = state.passwordVisible,
                qrBitmap = state.qrBitmap,
                onSsidChange = onSsidChange,
                onPasswordChange = onPasswordChange,
                onSecurityChange = onSecurityChange,
                onGenerateQr = onGenerateQr,
                onTogglePassword = onTogglePassword
            )

            Text(
                text = "QR hanya tampil di layar dan tidak disimpan. " +
                    "Siapa pun yang memindainya dapat tersambung ke jaringan ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CurrentNetworkCard(state: MainUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Jaringan Saat Ini", style = MaterialTheme.typography.titleMedium)

            val current = state.currentNetwork
            if (current == null) {
                Text(
                    text = "Tidak ada koneksi WiFi atau SSID tidak terbaca.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Pastikan WiFi aktif, izin lokasi diberikan, dan layanan lokasi menyala.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                InfoRow("SSID", current.ssid)
                InfoRow("Sinyal", "${current.signalLevel} (perkiraan)")
                InfoRow("Keamanan", current.securityLabel)
                InfoRow("IP Lokal", current.ipAddress)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun NearbyNetworksSection(networks: List<ScannedNetwork>) {
    Text("Jaringan Sekitar", style = MaterialTheme.typography.titleMedium)

    if (networks.isEmpty()) {
        Text(
            text = "Belum ada hasil scan. Tekan \"Scan Sekarang\".",
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            networks.forEachIndexed { index, network ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = network.ssid,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = network.securityLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = network.signalLevel.toString(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (index != networks.lastIndex) {
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QrForm(
    ssid: String,
    password: String,
    security: WifiSecurity,
    passwordVisible: Boolean,
    qrBitmap: android.graphics.Bitmap?,
    onSsidChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSecurityChange: (WifiSecurity) -> Unit,
    onGenerateQr: () -> Unit,
    onTogglePassword: () -> Unit
) {
    var securityExpanded by remember { mutableStateOf(false) }

    Text("Buat QR WiFi", style = MaterialTheme.typography.titleMedium)

    OutlinedTextField(
        value = ssid,
        onValueChange = onSsidChange,
        label = { Text("SSID") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text("Password") },
        singleLine = true,
        // Password tersembunyi kecuali pengguna sudah lolos verifikasi.
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            TextButton(onClick = onTogglePassword) {
                Text(if (passwordVisible) "Sembunyikan" else "Lihat")
            }
        },
        modifier = Modifier.fillMaxWidth()
    )

    ExposedDropdownMenuBox(
        expanded = securityExpanded,
        onExpandedChange = { securityExpanded = it }
    ) {
        OutlinedTextField(
            value = security.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Keamanan") },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = securityExpanded)
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = securityExpanded,
            onDismissRequest = { securityExpanded = false }
        ) {
            WifiSecurity.values().forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSecurityChange(option)
                        securityExpanded = false
                    }
                )
            }
        }
    }

    Button(
        onClick = onGenerateQr,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Generate QR")
    }

    if (qrBitmap != null) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "QR code WiFi",
                modifier = Modifier.size(260.dp)
            )
        }
    }
}
