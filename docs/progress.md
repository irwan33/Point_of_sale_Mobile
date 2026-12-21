# Progres Aplikasi KMP UbyKasir

Gerbang tiap tahap (Android dulu, keputusan pemilik no. 10):
`./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug :shared:compileKotlinIosSimulatorArm64 :shared:compileTestKotlinIosSimulatorArm64 :shared:compileKotlinIosArm64`

## Tahap 2.1: Setup Gradle KMP (commit 345d8a1)

- Gradle 9.9.3 (wrapper dengan sha256, dicek terhadap services.gradle.org), AGP 9.5.3, Kotlin 2.5.0, Compose Multiplatform 1.13.0, activity-compose 1.13.0. Semua versi dirilis lebih dari 14 hari sebelum dipilih; Gradle 9.9.4, Ktor 3.6.3, kotlinx-datetime 0.9.0, dan Coil 3.7.0 ditolak karena masih di bawah 14 hari.
- Modul `shared` memakai plugin `com.android.kotlin.multiplatform.library` (cara AGP 9) dengan target android, iosArm64, dan iosSimulatorArm64. Modul `androidApp` memakai `com.android.application` dengan Kotlin bawaan AGP 9.
- applicationId `com.ubykasir.pos`, targetSdk 36, minSdk 26. compileSdk 37.2 karena material3 dan animation dari Compose MP 1.13 menolak build dengan compileSdk di bawah 37.1 (platform android-37.2 dipasang lewat sdkmanager).
- Signing: debug keystore bawaan; `.gitignore` menolak `*.jks`, `*.keystore`, dan `keystore.properties`.

## Tahap 2.2: Model dan domain

- Perhitungan uang: tes dulu, baru port. `tools/fixtures/generate.mjs` menjalankan `packages/shared/src/utils/money.ts` asli (repo POS commit 13497b5) dan menulis `MoneyFixtures.kt`: 300 kasus total (diskon, layanan, pajak, pembulatan), 161 kasus `roundTo`, 27 kasus `formatIDR`, 60 kasus harga baris dan subtotal keranjang. Rumus keranjang disalin dari `apps/web/app/app/pos/page.tsx` (`addLine` dan `subtotal`).
- Bukti tes gagal sebelum port: `testAndroidHostTest` gagal kompilasi dengan "Unresolved reference 'computeOrderTotals'". Setelah port: MoneyTest 5/5 lolos.
- Keputusan desain: semua nilai uang Double persis seperti number JavaScript. Awalnya hasil dikonversi ke Long, lalu diperbaiki karena kolom uang di DB `Decimal(14,2)` (harga dan total bisa pecahan); fixture ditambah subtotal pecahan (1500,5; 25500,25; 0,1+0,2) dan harga keranjang pecahan, keranjang menjadi 60 kasus. `jsRound` meniru `Math.round` JS: .5 selalu ke atas (-2,5 jadi -2) dan nol negatif dipertahankan, sehingga `formatIDR(-0.5)` = "Rp-0" sama dengan web. `kotlin.math.round` tidak dipakai karena membulatkan ke genap.
- Tidak diport karena tidak dipakai web staf: `formatNumberID`, `toSafeInteger`, `sumLineTotals` (subtotal Kasir dihitung inline dan sudah diport sebagai `cartSubtotal`).
- Tidak ada perhitungan kembalian di web (popup pembayaran hanya memilih metode), jadi tidak ada yang diport untuk itu.
- Konstanta domain (peran, tab, izin, jenis/status pesanan, status/metode pembayaran, kanal, alasan batal, tampilan beranda, area meja) diport ke `Domain.kt`. `DomainFixtures.kt` dibuat generator dari file TS asli; DomainTest membandingkan isi dan urutan 14 daftar dan 16 peta. `roleCan` dan `visibleTabs` (aturan tab dari `staff-shell.tsx`) dites dengan 7 kombinasi peran, izin, dan fitur.
- Hasil: MoneyTest 5, DomainTest 3, total 8 lolos (Android host test). Kode Kotlin iOS dan tes iOS berhasil dikompilasi; belum dijalankan karena Xcode belum ada.
- Penyimpangan: Android lint tidak bisa dijalankan di lingkungan ini. Lint crash sebelum menganalisis kode ("Could not initialize class sun.lwawt.macosx.LWCToolkit") karena sandbox menolak akses JVM ke toolkit grafis macOS. Dua perbaikan dicoba (`-Djava.awt.headless=true` di `org.gradle.jvmargs`, lalu lewat `JAVA_TOOL_OPTIONS`), keduanya gagal, lalu dikembalikan. Lint dikeluarkan dari gerbang; perlu dijalankan di Android Studio atau terminal biasa.
