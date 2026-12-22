# Rencana Aplikasi POS KMP (Android + iOS)

Status: **Tahap 1 selesai: analisis saja, belum ada kode.** Menunggu persetujuan dan jawaban atas bagian "Keputusan yang dibutuhkan".

Tanggal analisis: 2026-12-21. Sumber yang dianalisis: repo `SWIFTProject/POS`, commit `13497b5` (main).

## 1. Temuan utama: ini bukan migrasi aplikasi Android

Folder `POS_apps_android` kosong, dan tidak ada aplikasi Android POS di mana pun:
- Repo POS hanya berisi `apps/web`, `apps/admin-web`, `apps/api`, dan `apps/landing`. Tidak ada Gradle, Kotlin, Java, atau Capacitor.
- `SWIFTProject/CycloPhone/android` adalah aplikasi lain (`com.cyclecomputer.cycle_computer`).
- `POS.zip` tidak berisi `build.gradle`, `AndroidManifest.xml`, atau file `.kt`.

Sumber yang ditunjuk pemilik adalah aplikasi **web** POS. Jadi pekerjaannya adalah **membuat aplikasi native baru** dengan Kotlin Multiplatform dan Compose Multiplatform. Aplikasi itu meniru perilaku dan tampilan aplikasi staf web (`apps/web`, rute `/app/*`) dan memakai API yang sudah ada (`apps/api`, `/api/v1`) tanpa mengubah server.

Akibatnya, beberapa aturan di prompt tidak bisa diterapkan apa adanya:
- **"Pertahankan applicationId dan signing":** belum ada applicationId maupun keystore. Keduanya harus diputuskan baru (lihat bagian 9).
- **"Database pengguna lama tidak boleh hilang":** aplikasi web tidak punya database lokal; semua data ada di server (MariaDB lewat API). Satu-satunya data lokal adalah `localStorage['pos.homeView']`. Tidak ada skema lokal yang perlu dimigrasi. Aturan ini berlaku penuh bila nanti ditambahkan penyimpanan lokal.
- **"Perhitungan uang identik":** tetap berlaku. Acuannya fungsi TypeScript di `packages/shared/src/utils/money.ts` (lihat bagian 5).
- **"Jangan menambah fitur":** acuan fiturnya adalah aplikasi web staf. Hal yang tidak ada di web (cetak ESC/POS lewat Bluetooth, mode offline, pemindai barcode) tidak dibuat tanpa persetujuan.

## 2. Analisis sumber (aplikasi web staf)

### Bahasa, UI, dan arsitektur
- TypeScript, Next.js 15.5.29 (App Router, semua halaman staf `'use client'`), React 18.3.
- UI: Tailwind CSS dan komponen bersama `@pos/ui` (Button, Input, Card, Badge, Tabs, Modal, Toast, Switch, Table). Design system "Lavender OS" (token di `apps/web/app/globals.css`).
- Data: `@tanstack/react-query` 5 (cache dan polling), `fetch` lewat `apps/web/lib/api.ts`. Validasi: `zod` 3 di `@pos/shared`.
- Arsitektur: halaman besar berisi state, query, dan mutation sekaligus (tanpa lapisan ViewModel). Logika bisnis yang dipakai ulang ada di `@pos/shared`: konstanta, label, skema, perhitungan uang, dan aturan peran.
- Tidak ada DI framework. Tidak ada state global selain React Query dan `AuthProvider`.

### Halaman staf (`apps/web/app/app/*`, jumlah baris)
- Beranda `home` 1145, Kasir `pos` 1434, Pesanan `orders` 755, Dapur `kds` 152.
- Produk & HPP `products` 808, Inventory `inventory` 937, Meja & QR `tables` 569, Website `website`.
- Laporan `reports` 514 (Closing Harian dan laporan periode), Pengaturan `settings` 1644, Tagihan `billing`.
- Finance: ringkasan, `expenses`, `purchases`, `cash-counts`, `period-close`, `assets`, `loans`, `equity`, `audit`.
- Di luar staf: login (`/login`, `/masuk`, `/pilih-tenant`, `/setup-owner`, `/lupa-password`), pendaftaran (`/daftar`), pemesanan pelanggan (`/order`, `/m/[token]`), dan legal.

### Navigasi dan peran
- Tab per peran ada di `@pos/shared` `STAFF_ROLE_TABS`, dan izin aksi di `ROLE_PERMISSIONS` (OWNER, MANAGER, CASHIER, KITCHEN).
- Tab juga dibatasi fitur paket (`entitlements.features`: `qr`, `kds`, `inv`, `web`, dan lain-lain).
- Kasir di ponsel memakai navigasi bawah; peran lain memakai tab atas.

### Networking dan autentikasi (API yang dipakai ulang tanpa perubahan)
- REST JSON `/api/v1`, 208 rute (Fastify 5). Format balasan: `{ success, data, error: { code, message, details } }`.
- Tenant ditentukan dari subdomain (`<slug>.ubykasir.com`) atau header `x-tenant-slug` pada host root.
- Login staf `POST /auth/staff/login { staffId, pin }` mengembalikan `accessToken` dan `refreshToken` **di body**. Server menerima `Authorization: Bearer`, jadi aplikasi native tidak perlu cookie. Refresh: `POST /auth/staff/refresh { refreshToken }`.
- Login email pemilik (`/auth/login`, kode verifikasi, pilih tenant, handoff) memakai alur berlapis dan cookie. Pendaftaran memakai CAPTCHA.
- Polling: dashboard 60 detik, kasir 20 detik, pesanan 15 detik, dapur 10 detik. Tidak ada WebSocket.

### Penyimpanan lokal
- Web: hanya `localStorage['pos.homeView']`. Sesi disimpan di cookie httpOnly.
- Native: token harus disimpan aman, yaitu Keystore/EncryptedSharedPreferences di Android dan Keychain di iOS.

### Integrasi perangkat di web
- **Cetak struk:** `window.print()` dengan CSS khusus thermal 58 mm (`.print-receipt`), di 4 tempat (struk pesanan, rekap Closing Harian).
- **Bluetooth:** `bluetooth-printer-card.tsx` hanya melakukan pairing GATT dan menyimpan izin. Teks di layar: "Integrasi perintah cetak ESC/POS belum termasuk pada tahap ini."
- **Ekspor:** `lib/financial-export.ts` membuat PDF (`jspdf`) dan Excel (`xlsx`) laporan keuangan.
- **QR meja:** gambar QR dibuat server (`apps/api/src/lib/qr.ts`), dan klien hanya menampilkan atau mencetaknya.
- Tidak ada pemindai barcode, kamera, USB, NFC, atau notifikasi push.

## 3. Pemetaan dependensi

Semua dependensi web dipetakan ke padanan KMP. Versi di bawah adalah versi stabil terbaru dari Maven Central / Google Maven per 2026-12-21. Kompatibilitas antarversi (terutama Kotlin, Compose Multiplatform, dan AGP) diverifikasi saat setup Gradle. Versi dikunci persis di `libs.versions.toml`.

- **React / Next.js → Compose Multiplatform 1.13.0** (`commonMain`). UI dibagi untuk Android dan iOS.
- **Navigasi App Router → `org.jetbrains.androidx.navigation:navigation-compose` 2.10.0** (`commonMain`).
- **State halaman → `org.jetbrains.androidx.lifecycle` ViewModel 2.11.0 + Kotlin Coroutines/Flow 1.11.0** (`commonMain`).
- **React Query (cache, polling, invalidasi) → repository + `StateFlow` + loop polling di ViewModel** (`commonMain`). Tidak ada padanan langsung; perilaku polling dan muat ulang ditiru per halaman.
- **fetch + `lib/api.ts` → Ktor Client 3.6.3** (`commonMain`, engine OkHttp di `androidMain` dan Darwin di `iosMain`), dengan plugin Auth bearer + refresh.
- **zod (skema dan DTO) → kotlinx.serialization 1.13.0** (`commonMain`). DTO ditulis ulang dari tipe `apps/web/lib/types.ts`. Validasi form ditulis ulang sesuai aturan zod yang dipakai di layar.
- **`@pos/shared` (konstanta, label, peran, perhitungan uang) → modul Kotlin `commonMain`**, diport satu per satu dengan tes (lihat bagian 5).
- **`Intl` / `toLocaleString('id-ID')` → formatter Rupiah sendiri di `commonMain`** (pemisah ribuan titik), karena format angka per platform berbeda. Untuk tanggal dan zona waktu (WIB, `Asia/Jakarta`): **kotlinx-datetime**. Versi stabil perlu dipastikan saat setup, karena metadata Maven menampilkan `0.9.0-0.6.x-compat` sebagai versi terakhir.
- **DI (tidak ada) → Koin 4.2.2** (`commonMain`), hanya untuk merakit HttpClient, repository, dan ViewModel.
- **`localStorage` → DataStore Preferences 1.3.0** (`commonMain`, multiplatform) untuk preferensi non-rahasia seperti `homeView` dan tenant terakhir.
- **Cookie sesi → penyimpanan token aman, platform-specific:** `expect/actual` `TokenStore` dengan EncryptedSharedPreferences/Keystore di `androidMain` dan Keychain di `iosMain`.
- **Gambar produk (`<img>`) → Coil 3.7.0** (`commonMain`, dengan Ktor network fetcher).
- **Database lokal → tidak dipakai.** Room 2.8.5 (KMP) dan SQLDelight 2.4.1 hanya diperlukan bila pemilik meminta cache atau mode offline (fitur baru, di luar acuan web).
- **Tailwind + `@pos/ui` → tema Compose (`MaterialTheme` dengan token Lavender OS) dan komponen Compose padanan** (`commonMain`).
- **`window.print()` → interface `ReceiptPrinter`** di `commonMain`, dengan Android Print Framework (`PrintManager`) di `androidMain` dan `UIPrintInteractionController` (AirPrint) di `iosMain`. Ini padanan paling dekat dengan dialog print browser.
- **Pairing Web Bluetooth → interface `PrinterPairing`** (platform-specific: Android Bluetooth, iOS CoreBluetooth), hanya bila pemilik ingin fitur pairing ikut dibawa (lihat bagian 9).
- **jsPDF / xlsx → platform-specific atau ditunda.** Tidak ada library KMP matang untuk Excel. Pilihannya: PDF lewat `PdfDocument` (Android) dan `UIGraphicsPDFRenderer` (iOS), plus CSV untuk Excel, atau fitur ekspor tidak dibawa (lihat bagian 9).
- **Gambar QR meja → dimuat dari API** (sama dengan web); tidak perlu generator QR di klien.

## 4. Arsitektur target

Repo terpisah `POS_apps_android` (git sendiri, dikecualikan dari repo POS lewat `.git/info/exclude`).

- `shared/` adalah modul KMP (`commonMain`, `androidMain`, `iosMain`), berisi:
  - `core/money` untuk perhitungan dan format Rupiah;
  - `core/model` untuk konstanta, label, peran, dan aturan dari `@pos/shared`;
  - `data/` untuk Ktor, DTO, repository, `TokenStore`, dan DataStore;
  - `ui/` untuk tema, komponen, layar, dan ViewModel;
  - `platform/` untuk interface perangkat beserta implementasi `actual`.
- `androidApp/` adalah modul aplikasi Android: `MainActivity`, manifest, dan applicationId.
- `iosApp/` adalah proyek Xcode tipis yang memanggil `MainViewController()` dari framework `shared`.

Pola layar: `Screen` (Compose) ← `ViewModel` (StateFlow) ← `Repository` ← `ApiClient` (Ktor). Ini meniru pembagian query/mutation React Query tanpa menambah fitur.

## 5. Perhitungan uang: tes dulu, baru port

Fungsi acuan ada di `packages/shared/src/utils/money.ts`: `roundTo`, `computeOrderTotals` (diskon, layanan, pajak, pembulatan), `sumLineTotals`, `formatIDR`, dan `toSafeInteger`. Selain itu ada aturan uang di halaman Kasir: subtotal baris + modifier, Komplimen (diskon 100%), dan refund sebagian lewat ubah item yang dihitung server.

Langkah:
1. Buat skrip Node di repo ini yang memanggil fungsi TS asli dan menghasilkan file fixture JSON berisi minimal 200 kasus. Kasusnya mencakup nilai `.5` positif dan negatif, diskon 0/100%, pajak dan layanan pecahan, pembulatan 0/100/500/1000, subtotal 0, dan angka besar.
2. Tulis unit test Kotlin (`commonTest`) yang membaca fixture itu, **sebelum** port dibuat. Tes harus gagal dulu.
3. Port ke Kotlin sampai semua kasus identik.

Jebakan yang sudah teridentifikasi:
- JavaScript `Math.round` membulatkan 0,5 ke atas, termasuk untuk negatif (-2,5 → -2). Kotlin `kotlin.math.round()` memakai pembulatan ke genap (half-even), jadi hasilnya bisa berbeda. Port wajib memakai `floor(x + 0.5)`.
- `toLocaleString('id-ID')` memakai titik sebagai pemisah ribuan, dan formatter Kotlin dites terhadap keluaran Node yang sama.
- Server tetap sumber kebenaran: total dihitung ulang di server saat order dibuat. Perhitungan klien hanya pratinjau, tapi tetap harus identik dengan web.

## 6. Urutan kerja (tiap tahap lolos build dan tes, lalu di-commit di branch `feat/kmp-app`)

1. **Setup:** Gradle wrapper, version catalog, modul `shared`/`androidApp`/`iosApp`, CI lokal (`./gradlew build allTests`), dan `.gitignore` (tanpa keystore atau secret).
2. **Model dan domain:** fixture uang dan tes, port `money`, konstanta, label, peran (`STAFF_ROLE_TABS`, `ROLE_PERMISSIONS`), dan aturan status pesanan. Semuanya dites terhadap nilai `@pos/shared`.
3. **Data:** Ktor client (base URL per tenant, bearer, refresh, pemetaan error `{code, message}`), DTO, repository per modul API, `TokenStore`, dan DataStore. Tes memakai Ktor MockEngine, ditambah satu tes kontrak opsional terhadap API lokal.
4. **ViewModel:** satu per layar, dengan polling dan invalidasi yang meniru `refetchInterval` dan `invalidateQueries` di web.
5. **UI:** tema Lavender OS, komponen dasar, lalu layar sesuai cakupan yang disetujui. Tampilan tablet dan ponsel mengikuti `UIreference`. Tes memakai Compose UI test untuk alur utama.
6. **Perangkat:** `ReceiptPrinter` (Android dan iOS), lalu pairing Bluetooth atau ekspor bila disetujui.

## 7. Risiko

- **iOS belum bisa di-build di mesin ini.** Hanya ada Command Line Tools, belum ada Xcode, jadi target iOS hanya bisa dikompilasi sebatas metadata Kotlin. Build dan tes iOS butuh Xcode terpasang.
- **Ukuran pekerjaan:** web staf berisi lebih dari 10.000 baris UI di 20+ layar. Port semua layar adalah pekerjaan besar, jadi disarankan bertahap mulai dari layar inti.
- **Kontrak API bisa bergeser:** DTO Kotlin disalin dari tipe TypeScript. Perubahan API di repo POS tidak otomatis terlihat, jadi perlu tes kontrak atau pembaruan manual.
- **Perbedaan pembulatan dan format angka** Kotlin vs JS (lihat bagian 5).
- **Login email pemilik** memakai cookie, handoff antar-subdomain, dan CAPTCHA saat daftar, sehingga tidak bisa ditiru tanpa penyesuaian. Login PIN staf langsung kompatibel.
- **Zona waktu:** laporan memakai batas hari WIB, jadi klien harus memakai `Asia/Jakarta`, bukan zona perangkat, di tempat yang sama dengan web.
- **Kompatibilitas toolchain:** AGP 9.x mengubah cara modul KMP Android dikonfigurasi. Kombinasi Kotlin 2.5.0, Compose MP 1.13.0, dan AGP harus dicocokkan saat setup; bila tidak cocok, versi diturunkan ke kombinasi stabil yang didukung resmi.
- **Polling di ponsel** menguras baterai bila layar dibiarkan terbuka. Perilakunya disamakan dengan web, dan polling dihentikan saat aplikasi di latar belakang (perilaku tab browser tersembunyi).
- **Rate limit login** (`AUTH_RATE_LIMIT_MAX`) dan kuncian PIN tetap berlaku untuk aplikasi.

## 8. Yang tidak berubah

- Tidak ada perubahan di repo POS (API, web, database). Aplikasi native adalah klien tambahan.
- Tidak ada fitur baru tanpa persetujuan.

## 9. Keputusan yang dibutuhkan sebelum Tahap 2

1. **Cakupan layar:** semua layar staf web, atau bertahap? Usulan tahap pertama:
   - login tenant dan PIN staf;
   - Beranda, Kasir (termasuk popup pembayaran), Pesanan, dan Dapur;
   - lalu Produk, Meja, Laporan, dan Pengaturan;
   - Finance, Inventory, Tagihan, dan Website terakhir.
2. **Peran:** semua peran (Pemilik, Manajer, Kasir, Dapur), atau hanya Kasir dan Dapur untuk perangkat toko? semua peran
3. **Login:** cukup "slug toko + pilih staf + PIN" seperti `/login` web, atau login email pemilik juga dibawa? Pendaftaran usaha baru (dengan CAPTCHA) diusulkan tetap di web. ya
4. **applicationId dan bundle ID:** usulan `com.ubykasir.pos` untuk keduanya, dengan nama aplikasi "UbyKasir". Mohon konfirmasi. com.ubykasir.pos
5. **Signing:** keystore Android baru dibuat oleh siapa dan disimpan di mana (di luar repo)? Untuk iOS: Apple Developer Team ID.
6. **Cetak struk:** cukup dialog print sistem (padanan `window.print()`), atau cetak langsung ESC/POS ke printer thermal Bluetooth? Yang kedua adalah fitur baru, karena web belum mengirim perintah cetak. cetak langsung ESC/POS ke printer thermal Bluetooth
7. **Pairing Bluetooth dan ekspor PDF/Excel laporan:** ikut dibawa (platform-specific) atau tetap di web? ya dibawa
8. **Pemesanan pelanggan** (`/order`, QR menu `/m/[token]`) dan panel admin: diusulkan **tidak** termasuk (tetap web).
9. **Server:** base URL produksi `https://<slug>.ubykasir.com/api/v1`. Perlukah pilihan server lokal untuk pengembangan (emulator ke `10.0.2.2:4000` dengan header `x-tenant-slug`)? tidak
10. **Xcode:** perlu dipasang di Mac ini agar target iOS bisa di-build dan dites. android dulu 
11. **Remote git:** repo baru ini perlu di-push ke mana (misalnya GitHub, repo baru)? https://github.com/irwan33/Point_of_sale_Mobile.git

## 10. Keputusan pemilik (2026-12-21)

Pemilik menyetujui rencana dan menjawab di bagian 9; poin yang tidak dijawab memakai usulan default.

1. Cakupan: bertahap sesuai usulan. Tahap pertama: login, Beranda, Kasir (termasuk popup pembayaran), Pesanan, dan Dapur.
2. Peran: semua peran (Pemilik, Manajer, Kasir, Dapur).
3. Login: PIN staf **dan** login email pemilik (jawaban "ya"). Pendaftaran usaha baru tetap di web.
4. applicationId dan bundle ID: `com.ubykasir.pos`, nama aplikasi "UbyKasir".
5. Signing (default): debug signing selama pengembangan. Keystore rilis dibuat terpisah dan disimpan di luar repo; tidak ada secret di repo.
6. Cetak struk: ESC/POS langsung ke printer thermal Bluetooth (fitur baru yang disetujui).
7. Pairing Bluetooth dan ekspor PDF/Excel laporan: dibawa (platform-specific).
8. Pemesanan pelanggan dan panel admin: tidak termasuk (default).
9. Server: hanya produksi (`https://<slug>.ubykasir.com/api/v1`), tanpa pilihan server lokal. Tes otomatis memakai Ktor MockEngine; uji manual ke produksi tidak boleh membuat transaksi sungguhan tanpa izin pemilik.
10. Platform: Android dulu. Target iOS tetap dideklarasikan di Gradle, tetapi baru di-build dan dites setelah Xcode terpasang.
11. Remote git: `https://github.com/irwan33/Point_of_sale_Mobile.git`. Pekerjaan di branch `feat/kmp-app`.

## 11. Keputusan pemilik tambahan (2026-12-21, saat Tahap 2)

12. Login PIN tanpa subdomain: layar awal meminta kode toko (slug) sekali, dicek ke `/public/store`, lalu disimpan; berikutnya langsung ke pilih staf dan PIN. Login email tetap tersedia.
13. Tab dan tautan ke layar yang belum diport (Produk, Inventory, Meja & QR, Laporan, Pengaturan, Tagihan, Finance, Website) tetap tampil sesuai peran dan membuka halaman web toko di browser; diganti layar native saat sudah diport.
