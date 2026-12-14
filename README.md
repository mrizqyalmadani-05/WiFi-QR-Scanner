# WiFi QR Scanner

Aplikasi Android native (Kotlin + Jetpack Compose) untuk perangkat Android 5.0–9.0.
Tiga fitur:

1. **Scanner WiFi** — menampilkan SSID yang tersambung, perkiraan sinyal, jenis keamanan, IP lokal, dan daftar jaringan sekitar.
2. **Generator QR WiFi** — membuat QR dari SSID/password/keamanan yang diketik pengguna.
3. **Lihat password dengan verifikasi** — password tersembunyi sampai pengguna memverifikasi kunci layar (PIN/pola/sandi). Jika tidak ada kunci layar, password langsung tampil.

QR **hanya ditampilkan di layar** dan tidak disimpan ke galeri/file, agar password tidak tertinggal di perangkat.

## Struktur proyek

```
scanner wifi android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/
├── local.properties            (sdk.dir, jangan di-commit)
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── values/strings.xml
        │   ├── values/themes.xml
        │   ├── values/colors.xml
        │   ├── mipmap-anydpi-v26/ic_launcher.xml (+ ic_launcher_round.xml)
        │   └── mipmap-*/ic_launcher.png, ic_launcher_round.png, ic_launcher_foreground.png
        └── java/com/example/wifiscannerqr/
            ├── MainActivity.kt
            ├── MainViewModel.kt
            ├── wifi/WifiScanner.kt
            ├── qr/WifiQrGenerator.kt
            ├── security/CredentialGate.kt
            └── ui/MainScreen.kt
```

## Spesifikasi build

- `compileSdk 34`, `minSdk 21`, `targetSdk 28`
- Kotlin 1.9.22, Compose compiler 1.5.10, Compose BOM 2024.02.00
- AGP 8.5.2, Gradle 8.7, JDK 17/21

## Menjalankan di Android Studio

1. Buka folder proyek ini di Android Studio (File → Open).
2. Pastikan SDK 34 dan JDK (Android Studio JBR) terpasang.
3. Tunggu Gradle sync selesai.
4. Pilih perangkat/emulator, lalu klik **Run**.

> Emulator tidak punya antena WiFi sungguhan, jadi hasil scan bisa kosong. Uji fitur WiFi di perangkat fisik untuk hasil terbaik.

## Membangun APK debug

```bash
# Windows
set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr
gradlew.bat assembleDebug

# macOS/Linux
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew assembleDebug
```

APK dihasilkan di:

```
app/build/outputs/apk/debug/app-debug.apk
```

Pasang di perangkat Android 9 atau lebih lama:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK ini untuk *sideload*, bukan untuk Google Play, karena `targetSdk` 28 tidak memenuhi kebijakan Play terbaru.

## Menjalankan unit test

Unit test mencakup logika escape dan pembentukan string QR (tanpa Android runtime):

```bash
gradlew.bat testDebugUnitTest
```

Laporan hasil ada di `app/build/reports/tests/testDebugUnitTest/index.html`.

## Alur izin runtime

- **Android 5.0–5.1**: izin berbahaya diberikan saat instalasi. Cukup dideklarasikan di `AndroidManifest.xml`.
- **Android 6.0–9.0**: `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` diminta saat runtime lewat `ActivityResultContracts.RequestMultiplePermissions`. SSID dan daftar scan tidak terbaca jika izin ditolak atau layanan lokasi mati.

Tidak ada izin penyimpanan karena QR tidak disimpan.

## Alur verifikasi kunci layar

1. Pengguna menekan **Lihat**.
2. `CredentialGate.isDeviceSecure()`:
   - `false` → password langsung ditampilkan.
   - `true` → `createConfirmDeviceCredentialIntent()` dijalankan.
3. Hasil `RESULT_OK` → password ditampilkan. Selain itu → tetap tersembunyi.
4. Jika intent bernilai `null` → dianggap verifikasi tidak tersedia, password tidak ditampilkan.
5. `FLAG_SECURE` aktif selama password terlihat (mencegah screenshot/rekaman).
6. `onStop()` menyembunyikan password kembali.

Verifikasi ini hanya mencegah orang lain melihat layar aplikasi, bukan pengamanan sistem.

## Escape karakter pada format QR WiFi

Format standar:

```
WIFI:T:WPA;S:<SSID>;P:<PASSWORD>;H:false;;
```

Karakter `;`, `,`, `"`, `:`, dan `\` adalah pemisah/penanda khusus di dalam format. Jika muncul di SSID atau password, karakter itu diberi awalan backslash agar pemindai tidak salah memotong field.

Contoh `p@ss;word,123` menjadi `p@ss\;word\,123`, sehingga string QR:

```
WIFI:T:WPA;S:Kantor Lantai 2;P:p@ss\;word\,123;H:false;;
```

## Keterbatasan

- Android **tidak bisa membaca password** jaringan yang sedang tersambung tanpa hak sistem. Karena itu password untuk QR diketik manual.
- `WifiManager.startScan()` dibatasi sekitar **4 kali/2 menit** pada Android 9+ untuk aplikasi foreground. Jika ditolak, aplikasi menampilkan hasil scan terakhir.
- Nilai sinyal dari `calculateSignalLevel(rssi, 100)` hanya perkiraan (bucket 0–99), bukan persentase presisi.
- `Formatter.formatIpAddress()` hanya mendukung **IPv4**; jaringan IPv6-only tampil `-`.
- Jenis keamanan jaringan tersambung hanya diketahui jika SSID-nya cocok dengan hasil scan.
- QR berisi **password teks biasa**; siapa pun yang melihat/memindainya bisa tersambung.
- Distribusi hanya lewat APK (target SDK 28), bukan Google Play.
