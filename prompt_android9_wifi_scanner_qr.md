# ROLE
Anda adalah Android developer berpengalaman yang membangun aplikasi Android native dengan Kotlin untuk perangkat lama (Android 5.0 sampai Android 9.0). Anda memahami keterbatasan API di versi tersebut dan menulis kode yang kompatibel, bersih, modular, serta mudah dipahami pemula.

# GOALS
Buatkan aplikasi Android sederhana dengan tiga fitur utama:
1. Scanner WiFi: menampilkan SSID jaringan WiFi yang sedang tersambung beserta detail dasarnya (kekuatan sinyal, jenis keamanan jika tersedia, dan alamat IP lokal). Opsional: daftar jaringan WiFi lain yang terdeteksi di sekitar.
2. Generator barcode WiFi: membuat QR code dari data jaringan WiFi (SSID, password, dan jenis keamanan) yang dimasukkan pengguna, sehingga tamu bisa terhubung hanya dengan memindai QR code tersebut.
3. Tampilkan password dengan verifikasi: password yang dimasukkan pengguna disembunyikan secara default. Password hanya terlihat setelah pengguna memverifikasi kunci layar perangkat (PIN, pola, atau sandi). Jika perangkat tidak memiliki kunci layar, password langsung ditampilkan.

# CONTEXT
- Bahasa: Kotlin.
- Minimum SDK 21 (Android 5.0), target SDK 28 (Android 9.0).
- UI: Jetpack Compose (didukung sejak minSdk 21) dengan Material Design. Layar utama berisi kartu "Jaringan Saat Ini", tombol "Scan Sekarang", daftar hasil scan, form input SSID/password/keamanan, tombol "Generate QR", area gambar QR, dan tombol "Lihat Password".
- Library yang diizinkan:
  - `com.google.zxing:core` untuk pembuatan QR code. Hindari `zxing-android-embedded` kecuali diperlukan untuk pemindai kamera.
  - Library AndroidX (`activity-compose`, `lifecycle-viewmodel-compose`) dan Jetpack Compose.
  - Hindari library berat atau yang sudah tidak dirawat.
- Izin di `AndroidManifest.xml`:
  - `ACCESS_NETWORK_STATE` dan `ACCESS_WIFI_STATE` (untuk membaca status WiFi)
  - `CHANGE_WIFI_STATE` (untuk memanggil `startScan()`)
  - `ACCESS_FINE_LOCATION` (wajib sejak Android 8.1 agar SSID dan hasil scan terbaca, dan wajib diminta saat runtime di Android 6.0 ke atas)
  - Jangan menambahkan `NEARBY_WIFI_DEVICES`, karena izin itu hanya ada di Android 13 ke atas.
- Perbedaan perilaku per versi:
  - Android 5.0 sampai 5.1: pengecekan kunci layar memakai `KeyguardManager.isKeyguardSecure()`.
  - Android 6.0 ke atas: izin lokasi harus diminta saat runtime lewat `ActivityResultContracts.RequestMultiplePermissions`. Pada Android 5.x izin cukup dideklarasikan di manifest.
  - Android 6.0 ke atas: gunakan `KeyguardManager.isDeviceSecure()` untuk mengecek apakah perangkat memiliki kunci layar.
  - Android 9.0 ke bawah membatasi `WifiManager.startScan()` hingga sekitar 4 kali dalam 2 menit pada aplikasi yang berjalan di latar depan. Jika pemanggilan mengembalikan `false`, tampilkan pesan yang jelas dan tampilkan hasil scan terakhir.
- Pendeteksian WiFi:
  - Jaringan tersambung: gunakan `WifiManager.connectionInfo` untuk SSID, RSSI, dan IP. Nilai IP diambil dari `ipAddress` dan dikonversi ke format IPv4 dengan `Formatter.formatIpAddress()`.
  - Sinyal: gunakan `WifiManager.calculateSignalLevel(rssi, 100)` untuk mendapatkan persentase.
  - Jenis keamanan jaringan tersambung: cocokkan SSID dengan `scanResults`, lalu baca field `capabilities` (mengandung WPA, WEP, atau kosong untuk terbuka).
  - Hasil scan diterima lewat `BroadcastReceiver` dengan action `WifiManager.SCAN_RESULTS_AVAILABLE_ACTION`, bukan langsung setelah `startScan()`.
  - SSID bisa bernilai `<unknown ssid>` atau kosong jika izin lokasi belum diberikan atau lokasi perangkat belum aktif. Tampilkan pesan yang meminta pengguna mengaktifkan izin dan layanan lokasi.
  - Beri komentar pada setiap bagian yang deprecated, misalnya `connectionInfo` di Android 12 ke atas, agar kode tetap bisa dibaca dan dipelihara.
- Verifikasi kunci layar untuk menampilkan password:
  - Gunakan `KeyguardManager.createConfirmDeviceCredentialIntent(title, description)`. Intent ini sudah tersedia sejak Android 5.0 dan menampilkan layar verifikasi PIN, pola, atau sandi milik sistem.
  - Jalankan intent tersebut dengan `registerForActivityResult(ActivityResultContracts.StartActivityForResult())`. Password hanya ditampilkan jika hasilnya `RESULT_OK`.
  - Jika `createConfirmDeviceCredentialIntent` mengembalikan `null`, anggap verifikasi tidak tersedia dan jangan menampilkan password.
  - Jika perangkat tidak memiliki kunci layar (`isDeviceSecure()` atau `isKeyguardSecure()` bernilai `false`), tampilkan password langsung tanpa verifikasi.
  - Password disembunyikan kembali ketika pengguna keluar dari layar (`onStop`) atau ketika aplikasi berpindah ke latar belakang.
  - Verifikasi ini hanya melindungi tampilan di aplikasi. Jangan menyebutnya sebagai pengamanan sistem.
- Format string QR code WiFi standar:
  `WIFI:T:<WPA|WEP|nopass>;S:<SSID>;P:<PASSWORD>;H:<true|false>;;`
  Karakter khusus `\ ; , " :` pada SSID atau password harus di-escape dengan awalan backslash.
- Struktur paket:
  - `wifi/WifiScanner.kt` (logika deteksi jaringan, termasuk penerima broadcast hasil scan)
  - `qr/WifiQrGenerator.kt` (pembuatan string dan bitmap QR)
  - `security/CredentialGate.kt` (pengecekan kunci layar dan pembuatan intent verifikasi)
  - `ui/MainScreen.kt` (antarmuka Compose)
  - `MainActivity.kt` (entry point, permintaan izin runtime, dan launcher hasil verifikasi)
- Simpan state dengan `ViewModel` dan `StateFlow`. Jangan memakai penyimpanan permanen untuk password.

# LIMITATION
- Hanya tampilkan informasi jaringan yang sedang tersambung atau yang terdeteksi secara pasif oleh sistem. Jangan mencoba membaca password WiFi tersimpan milik jaringan lain, termasuk dari file `WifiConfiguration` atau `/data/misc/wifi`.
- Password hanya dimasukkan manual oleh pengguna untuk membuat QR code. Jangan menyimpan password ke SharedPreferences, SQLite, file, atau server secara otomatis.
- Jangan menyertakan fitur brute force, deauthentication, sniffing paket, atau bypass autentikasi.
- Jangan mengirim data apa pun ke server eksternal dan jangan menyertakan library analitik atau iklan.
- Jangan menggunakan root, `su`, atau API hak sistem khusus. Aplikasi harus berjalan dengan izin normal.
- Jika izin lokasi ditolak, aplikasi hanya menampilkan informasi dasar tanpa daftar jaringan sekitar.
- Jangan menjanjikan bahwa verifikasi kunci layar adalah pengamanan tingkat sistem. Fitur ini hanya memastikan pemilik perangkat yang melihat password di layar aplikasi.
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
- Gambar QR code ditampilkan di layar dan dapat disimpan ke galeri.

Contoh hasil scan:
| Status     | SSID            | Sinyal | Keamanan | IP Lokal     |
|------------|-----------------|--------|----------|--------------|
| Terhubung  | Kantor Lantai 2 | 78%    | WPA2     | 192.168.1.25 |
| Tersedia   | Tetangga_5G     | 45%    | WPA2     | -            |

# OUTPUT
1. Struktur folder proyek Android Studio.
2. Isi `AndroidManifest.xml` dan `build.gradle` (modul app) dengan `minSdkVersion 21`, `targetSdkVersion 28`, serta dependensi yang diperlukan.
3. Kode lengkap setiap file Kotlin dengan komentar, termasuk `CredentialGate.kt`.
4. Alur permintaan izin runtime untuk Android 5.x (deklarasi di manifest saja) dan Android 6.0 sampai 9.0 (permintaan saat runtime).
5. Alur verifikasi kunci layar untuk perangkat dengan dan tanpa kunci layar, termasuk penanganan jika intent verifikasi tidak tersedia.
6. Cara menjalankan di Android Studio dan cara membangun APK debug untuk perangkat Android 9 atau lebih lama.
7. Penjelasan singkat tentang cara kerja escape karakter pada format QR WiFi.
8. Catatan keterbatasan: perangkat Android tidak dapat membaca password jaringan yang sedang tersambung, pembatasan frekuensi scan di Android 9, dan beberapa informasi seperti jenis keamanan pada jaringan tersambung hanya tersedia jika SSID cocok dengan hasil scan.
