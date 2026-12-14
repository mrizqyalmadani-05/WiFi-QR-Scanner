package com.example.wifiscannerqr.security

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Penjaga tampilan password memakai verifikasi kunci layar milik sistem.
 *
 * Catatan: ini hanya mencegah orang lain melihat password di layar aplikasi.
 * Ini bukan pengamanan data atau pengamanan tingkat sistem.
 */
object CredentialGate {

    private fun keyguardManager(context: Context): KeyguardManager =
        context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

    /**
     * Mengembalikan true jika perangkat punya kunci layar (PIN/pola/sandi).
     * - Android 6.0+ : isDeviceSecure()
     * - Android 5.x  : isKeyguardSecure() (isDeviceSecure belum ada)
     */
    fun isDeviceSecure(context: Context): Boolean {
        val keyguard = keyguardManager(context)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            keyguard.isDeviceSecure
        } else {
            @Suppress("DEPRECATION")
            keyguard.isKeyguardSecure
        }
    }

    /**
     * Membuat intent verifikasi kunci layar.
     * Mengembalikan null jika perangkat tidak punya kunci layar atau
     * layar verifikasi tidak tersedia.
     */
    fun createVerificationIntent(
        context: Context,
        title: String,
        description: String
    ): Intent? {
        if (!isDeviceSecure(context)) return null
        return keyguardManager(context)
            .createConfirmDeviceCredentialIntent(title, description)
    }
}
