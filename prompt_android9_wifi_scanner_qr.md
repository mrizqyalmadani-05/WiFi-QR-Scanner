# ROLE
Anda adalah Android developer berpengalaman yang membangun aplikasi Android native dengan Kotlin untuk perangkat lama (Android 5.0 sampai Android 9.0). Anda memahami keterbatasan API di versi tersebut dan menulis kode yang kompatibel, bersih, modular, serta mudah dipahami pemula.

# GOALS
Buatkan aplikasi Android sederhana dengan tiga fitur utama:
1. Scanner WiFi: menampilkan SSID jaringan WiFi yang sedang tersambung beserta detail dasarnya (kekuatan sinyal, jenis keamanan jika tersedia, dan alamat IP lokal). Daftar jaringan WiFi lain yang terdeteksi di sekitar juga ditampilkan.
2. Generator barcode WiFi: membuat QR code dari data jaringan WiFi (SSID, password, dan jenis keamanan) yang dimasukkan pengguna, sehingga tamu bisa terhubung hanya dengan memindai QR code tersebut.
3. Tampilkan password dengan verifikasi: password yang dimasukkan pengguna disembunyikan secara default. Password hanya terlihat setelah pengguna memverifikasi kunci layar perangkat (PIN, pola, atau sandi). Jika perangkat tidak memiliki kunci layar, password langsung ditampilkan.

QR code hanya ditampilkan di layar dan **tidak** disimpan ke galeri atau file mana pun, agar password tidak tertinggal di perangkat.

# CONTEXT
- Bahasa: Kotlin.
- Minimum SDK 21 (Android 5.0), target SDK 28 (Android 9.0), compile SDK 34.
- Toolchain: Kotlin 1.9.22 dengan Compose compiler extension 1.5.10. Gunakan Compose BOM yang kompatibel dengan versi tersebut. Aktifkan `buildFeatures { compose = true }` di modul app.
- Konsekuensi target SDK 28: aplikasi ini ditujukan untuk distribusi APK (sideload) dan tidak bisa dipublikasikan di Google Play, karena Play mewajibkan target SDK terbaru. Di Android 10 ke atas, aplikasi berjalan dalam compatibility mode.
- UI: Jetpack Compose dengan Material Design. Layar utama berisi kartu "Jaringan Saat Ini", tombol "Scan Sekarang", daftar jaringan sekitar, form input SSID/password/keamanan, tombol "Generate QR", area gambar QR, dan tombol "Lihat Password".
- Library yang diizinkan:
  - `com.google.zxing:core` untuk pembuatan QR code.
  - AndroidX `activity-compose`, `lifecycle-viewmodel-compose`, dan `lifecycle-runtime-compose` untuk `collectAsStateWithLifecycle()`.
  - Jetpack Compose melalui BOM.
  - Hindari library berat atau yang sudah tidak dirawat.
- Izin di `AndroidManifest.xml`:
  - `ACCESS_NETWORK_STATE` (opsional, hanya untuk memastikan konektivitas)
  - `ACCESS_WIFI_STATE` (membaca status WiFi)
  - `CHANGE_WIFI_STATE` (memanggil `startScan()`)
  - `ACCESS_FINE_LOCATION` dan `ACCESS_COARSE_LOCATION` (wajib agar SSID dan hasil scan terbaca sejak Android 8.1; diminta saat runtime di Android 6.0 ke atas)
  - Jangan menambahkan `NEARBY_WIFI_DEVICES`, karena izin itu hanya ada di Android 13 ke atas.
- Atribut aplikasi: `android:allowBackup="false"` agar password dan data aplikasi tidak ikut ter-backup.
- Perbedaan perilaku per versi:
  - Android 5.0 sampai 5.1: pengecekan kunci layar memakai `KeyguardManager.isKeyguardSecure()`. Izin dideklarasikan di manifest saja.
  - Android 6.0 ke atas: izin berbahaya (lokasi) diminta saat runtime lewat `ActivityResultContracts.RequestMultiplePermissions`.
  - Android 6.0 ke atas: gunakan `KeyguardManager.isDeviceSecure()` untuk mengecek kunci layar.
  - Android 9.0 (API 28) ke atas: `WifiManager.startScan()` dibatasi sekitar 4 kali dalam 2 menit untuk aplikasi yang berjalan di latar depan. Jika pemanggilan mengembalikan `false`, tampilkan pesan yang jelas dan tampilkan hasil scan terakhir.
- Pengecekan WiFi:
  - Jika `WifiManager.isWifiEnabled()` bernilai `false`, tampilkan pesan "Aktifkan WiFi terlebih dahulu" dan jangan membaca `connectionInfo`.
  - Jika scan dimulai tetapi broadcast hasil tidak datang dalam sekitar 10 detik, tampilkan pesan timeout dan gunakan hasil terakhir.
- Pendeteksian WiFi:
  - Jaringan tersambung: gunakan `WifiManager.connectionInfo` untuk SSID, RSSI, dan IP. Nilai IP diambil dari `ipAddress` dan dikonversi dengan `Formatter.formatIpAddress()`. Beri komentar bahwa method ini deprecated dan hanya mendukung IPv4, sehingga untuk jaringan IPv6-only hasilnya `0.0.0.0`.
  - Sinyal: `WifiManager.calculateSignalLevel(rssi, 100)` menghasilkan bucket 0 sampai 99, bukan persentase presisi. Tampilkan sebagai perkiraan, dan beri komentar pada kode.
  - Jenis keamanan jaringan tersambung: cocokkan SSID dengan `scanResults`, lalu baca `capabilities` (mengandung WPA, WEP, atau kosong untuk terbuka).
  - SSID dengan nilai `<unknown ssid>` atau kosong harus dianggap tidak valid dan tidak boleh dicocokkan dengan `scanResults`.
  - Hasil scan diterima lewat `BroadcastReceiver` dengan action `WifiManager.SCAN_RESULTS_AVAILABLE_ACTION`. Receiver didaftarkan di `onResume` dan dilepas di `onPause`, supaya tidak terjadi kebocoran.
  - SSID bisa tampil sebagai `<unknown ssid>` jika izin lokasi belum diberikan atau layanan lokasi belum aktif. Tampilkan pesan yang meminta pengguna mengaktifkan keduanya.
  - Encoding SSID dan password adalah UTF-8. Jangan melakukan trim pada spasi di SSID atau password saat membuat string QR.
- Verifikasi kunci layar untuk menampilkan password:
  - Gunakan `KeyguardManager.createConfirmDeviceCredentialIntent(title, description)`, yang tersedia sejak Android 5.0. Intent ini menampilkan layar verifikasi PIN, pola, atau sandi milik sistem.
  - Jalankan intent tersebut dengan `registerForActivityResult(ActivityResultContracts.StartActivityForResult())`. Password hanya ditampilkan jika hasilnya `RESULT_OK`.
  - Jika `createConfirmDeviceCredentialIntent` mengembalikan `null`, anggap verifikasi tidak tersedia dan jangan menampilkan password.
  - Jika perangkat tidak memiliki kunci layar, tampilkan password langsung tanpa verifikasi.
  - Password disembunyikan kembali saat `onStop` dipanggil.
  - Verifikasi ini hanya mencegah orang lain melihat password di layar aplikasi. Jangan menyebutnya sebagai pengamanan data atau pengamanan sistem.
  - Saat layar password tampil, aktifkan `WindowManager.LayoutParams.FLAG_SECURE` agar tidak bisa di-screenshot atau direkam.
- Tampilan QR:
  - QR code hanya ditampilkan di layar. Aplikasi tidak menyimpan QR ke galeri, penyimpanan publik, maupun file, sehingga password tidak tertinggal di perangkat.
  - Tidak diperlukan izin penyimpanan untuk fitur QR.
- Format string QR code WiFi standar:
  `WIFI:T:<WPA|WEP|nopass>;S:<SSID>;P:<PASSWORD>;H:<true|false>;;`
  Karakter khusus `\ ; , " :` pada SSID atau password harus di-escape dengan awalan backslash.
  Pada tampilan aplikasi, jenis keamanan boleh ditulis "WPA2", tetapi string QR tetap memakai `WPA`.
- Struktur paket:
  - `wifi/WifiScanner.kt` (logika deteksi jaringan dan penerima broadcast hasil scan)
  - `qr/WifiQrGenerator.kt` (pembuatan string dan bitmap QR)
  - `security/CredentialGate.kt` (pengecekan kunci layar dan pembuatan intent verifikasi)
  - `ui/MainScreen.kt` (antarmuka Compose)
  - `MainViewModel.kt` (state dengan `StateFlow`, logika scan, dan status password)
  - `MainActivity.kt` (entry point, permintaan izin runtime, launcher verifikasi, dan override `onResume`, `onPause`, serta `onStop`)
- Simpan state dengan `MainViewModel` dan `StateFlow`. Jangan memakai penyimpanan permanen untuk password.

# LIMITATION
- Hanya tampilkan informasi jaringan yang sedang tersambung atau yang terdeteksi secara pasif oleh sistem. Jangan mencoba membaca password WiFi tersimpan milik jaringan lain, termasuk dari file `WifiConfiguration` atau `/data/misc/wifi`.
- Password hanya dimasukkan manual oleh pengguna untuk membuat QR code. Jangan menyimpan password ke SharedPreferences, SQLite, file, atau server secara otomatis.
- QR code berisi password dalam bentuk teks biasa. Siapa pun yang melihat atau memindai gambar QR bisa tersambung ke jaringan tersebut. Jelaskan hal ini kepada pengguna.
- QR code tidak disimpan ke galeri atau file mana pun; hanya tampil di layar. Ingatkan pengguna agar tidak memotret atau merekam QR karena berisi password.
- Jangan menyertakan fitur brute force, deauthentication, sniffing paket, atau bypass autentikasi.
- Jangan mengirim data apa pun ke server eksternal dan jangan menyertakan library analitik atau iklan.
- Jangan menggunakan root, `su`, atau API hak sistem khusus. Aplikasi harus berjalan dengan izin normal.
- Jika izin lokasi ditolak, aplikasi hanya menampilkan informasi dasar tanpa daftar jaringan sekitar.
- Jangan menjanjikan bahwa verifikasi kunci layar adalah pengamanan tingkat sistem.
- Aplikasi tidak dapat dipublikasikan di Google Play dengan target SDK 28. Distribusinya melalui APK.
- Berikan komentar di kode untuk setiap bagian yang memerlukan izin tertentu, setiap pemanggilan API yang deprecated, dan setiap perbedaan perilaku antarversi Android.
- Jangan membuat fitur "Bagikan WiFi" bawaan Android yang mengambil password jaringan tersambung, karena fitur itu tidak tersedia di Android 9 ke bawah tanpa hak sistem.

# EXAMPLE
Input pengguna:
- SSID: "Kantor Lantai 2"
- Password: "p@ss;word,123"
- Keamanan: WPA

Output yang diharapkan:
- String QR: `WIFI:T:WPA;S:Kantor Lantai 2;P:p@ss\;word\,123;H:false;;`
- Password disembunyikan sebagai `••••••••` secara default.
- Setelah tombol "Lihat Password" ditekan dan verifikasi kunci layar berhasil, password ditampilkan. Jika perangkat tidak memiliki kunci layar, password langsung ditampilkan.
- Gambar QR code hanya ditampilkan di layar dan tidak disimpan ke galeri atau file.

Contoh hasil scan:
| Status     | SSID            | Sinyal (perkiraan) | Keamanan | IP Lokal     |
|------------|-----------------|--------------------|----------|--------------|
| Terhubung  | Kantor Lantai 2 | 78                 | WPA2     | 192.168.1.25 |
| Tersedia   | Tetangga_5G     | 45                 | WPA2     | -            |

# OUTPUT
1. Struktur folder proyek Android Studio.
2. Isi `AndroidManifest.xml` (dengan semua izin dan `allowBackup="false"`), `build.gradle.kts` level project dan modul app (`compileSdk 34`, `minSdk 21`, `targetSdk 28`, Compose, dan dependensi), serta `gradle.properties` jika diperlukan.
3. Kode lengkap setiap file Kotlin dengan komentar, termasuk `MainViewModel.kt` dan `CredentialGate.kt`.
4. Alur permintaan izin runtime untuk Android 5.x (deklarasi manifest saja) dan Android 6.0 sampai 9.0 (permintaan saat runtime untuk lokasi).
5. Alur verifikasi kunci layar untuk perangkat dengan dan tanpa kunci layar, termasuk penanganan jika intent verifikasi mengembalikan `null`.
6. Alur tampilan QR di layar tanpa menyimpan file.
7. Cara menjalankan di Android Studio dan cara membangun APK debug untuk perangkat Android 9 atau lebih lama.
8. Penjelasan singkat tentang cara kerja escape karakter pada format QR WiFi.
9. Catatan keterbatasan: perangkat Android tidak dapat membaca password jaringan yang sedang tersambung, throttle scan di Android 9 ke atas, nilai sinyal yang hanya perkiraan, IPv4 saja untuk IP lokal, QR berisi password teks biasa dan hanya tampil di layar, serta distribusi melalui APK saja.
