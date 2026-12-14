package com.example.wifiscannerqr.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Jenis keamanan WiFi yang bisa dipilih pengguna saat membuat QR.
 * Token QR mengikuti standar: WPA, WEP, atau nopass.
 */
enum class WifiSecurity(val label: String, val qrToken: String) {
    WPA("WPA", "WPA"),
    WEP("WEP", "WEP"),
    OPEN("Terbuka", "nopass");

    companion object {
        fun fromLabel(label: String): WifiSecurity =
            values().firstOrNull { it.label == label } ?: WPA
    }
}

/**
 * Membuat string QR WiFi dan bitmap-nya.
 *
 * Format standar:
 * WIFI:T:<WPA|WEP|nopass>;S:<SSID>;P:<PASSWORD>;H:<true|false>;;
 *
 * Karakter khusus pada SSID/password di-escape dengan backslash agar
 * pemindai tidak salah membaca pemisah field.
 */
object WifiQrGenerator {

    // Karakter yang punya arti khusus di format QR WiFi.
    private val SPECIAL_CHARS = charArrayOf('\\', ';', ',', '"', ':')

    /** Menambahkan backslash sebelum karakter khusus. */
    fun escape(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            if (ch in SPECIAL_CHARS) sb.append('\\')
            sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Membuat string QR. Spasi pada SSID/password sengaja tidak di-trim
     * karena spasi adalah bagian dari nama jaringan.
     */
    fun buildWifiQrString(
        ssid: String,
        password: String,
        security: WifiSecurity,
        hidden: Boolean = false
    ): String {
        val sb = StringBuilder("WIFI:")
        sb.append("T:").append(security.qrToken).append(';')
        sb.append("S:").append(escape(ssid)).append(';')
        // Password hanya ditulis untuk jaringan yang memang memakai password.
        if (security != WifiSecurity.OPEN || password.isNotEmpty()) {
            sb.append("P:").append(escape(password)).append(';')
        }
        sb.append("H:").append(if (hidden) "true" else "false").append(';')
        sb.append(';')
        return sb.toString()
    }

    /** Mengubah string QR menjadi bitmap hitam-putih. */
    fun generateBitmap(content: String, size: Int = 720): Bitmap {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val black = Color.BLACK
        val white = Color.WHITE
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) black else white)
            }
        }
        return bitmap
    }
}
