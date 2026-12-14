package com.example.wifiscannerqr.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.Result
import com.google.zxing.client.result.WifiParsedResult
import com.google.zxing.client.result.WifiResultParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test logika murni di WifiQrGenerator (tanpa memanggil Bitmap/Android).
 *
 * Selain mengecek string secara literal, beberapa test memakai
 * WifiResultParser milik ZXing untuk memastikan hasil escape benar-benar
 * bisa dibaca kembali sebagai SSID/password asli.
 */
class WifiQrGeneratorTest {

    // --- escape karakter khusus ---

    @Test
    fun escape_memberi_backslash_pada_semua_karakter_khusus() {
        val input = "a;b,c\"d:e\\f"
        val expected = "a\\;b\\,c\\\"d\\:e\\\\f"
        assertEquals(expected, WifiQrGenerator.escape(input))
    }

    @Test
    fun escape_tidak_mengubah_karakter_biasa() {
        val input = "Kantor Lantai 2"
        assertEquals(input, WifiQrGenerator.escape(input))
    }

    // --- format string QR ---

    @Test
    fun contoh_dari_spec_menghasilkan_string_yang_tepat() {
        val qr = WifiQrGenerator.buildWifiQrString(
            ssid = "Kantor Lantai 2",
            password = "p@ss;word,123",
            security = WifiSecurity.WPA
        )
        assertEquals(
            "WIFI:T:WPA;S:Kantor Lantai 2;P:p@ss\\;word\\,123;H:false;;",
            qr
        )
    }

    @Test
    fun keamanan_open_memakai_token_nopass_dan_tanpa_field_password() {
        val qr = WifiQrGenerator.buildWifiQrString(
            ssid = "Cafe",
            password = "",
            security = WifiSecurity.OPEN
        )
        assertEquals("WIFI:T:nopass;S:Cafe;H:false;;", qr)
    }

    @Test
    fun keamanan_wep_memakai_token_wep() {
        val qr = WifiQrGenerator.buildWifiQrString("Lama", "12345", WifiSecurity.WEP)
        assertTrue(qr.startsWith("WIFI:T:WEP;S:Lama;P:12345;"))
    }

    @Test
    fun jaringan_tersembunyi_memakai_h_true() {
        val qr = WifiQrGenerator.buildWifiQrString(
            ssid = "Rahasia",
            password = "pw",
            security = WifiSecurity.WPA,
            hidden = true
        )
        assertTrue(qr.contains("H:true;"))
    }

    @Test
    fun spasi_tidak_di_trim() {
        val qr = WifiQrGenerator.buildWifiQrString(
            ssid = "  Spasi  ",
            password = " pw ",
            security = WifiSecurity.WPA
        )
        assertTrue(qr.contains("S:  Spasi  ;"))
        assertTrue(qr.contains("P: pw ;"))
    }

    // --- uji putar-balik dengan parser ZXing ---

    @Test
    fun parser_membaca_kembali_contoh_spec() {
        val qr = WifiQrGenerator.buildWifiQrString(
            ssid = "Kantor Lantai 2",
            password = "p@ss;word,123",
            security = WifiSecurity.WPA
        )
        val parsed = parse(qr)
        assertEquals("Kantor Lantai 2", parsed.ssid)
        assertEquals("p@ss;word,123", parsed.password)
    }

    @Test
    fun parser_membaca_kembali_karakter_khusus_yang_di_escape() {
        val ssid = "Wi\"Fi\\Net;A,B:C"
        val password = "kuat;sekali,\"banget\":\\oke"

        val parsed = parse(
            WifiQrGenerator.buildWifiQrString(ssid, password, WifiSecurity.WPA)
        )

        assertEquals(ssid, parsed.ssid)
        assertEquals(password, parsed.password)
    }

    @Test
    fun parser_membaca_kembali_karakter_unicode() {
        val ssid = "Kafe Ünïcode 日本語"
        val password = "pässwörd"

        val parsed = parse(
            WifiQrGenerator.buildWifiQrString(ssid, password, WifiSecurity.WPA)
        )

        assertEquals(ssid, parsed.ssid)
        assertEquals(password, parsed.password)
    }

    @Test
    fun parser_mengenali_jaringan_terbuka() {
        val parsed = parse(
            WifiQrGenerator.buildWifiQrString("Cafe", "", WifiSecurity.OPEN)
        )
        assertEquals("Cafe", parsed.ssid)
        assertEquals("nopass", parsed.networkEncryption)
    }

    private fun parse(text: String): WifiParsedResult {
        val result = Result(text, null, null, BarcodeFormat.QR_CODE)
        return WifiResultParser().parse(result) as WifiParsedResult
    }
}
