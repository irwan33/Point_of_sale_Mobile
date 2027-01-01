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

## Tahap 2.3: Data (API, sesi, preferensi)

- Library baru (versi persis, dirilis lebih dari 14 hari): Ktor 3.6.2 (core, content-negotiation, kotlinx-json, OkHttp untuk Android, Darwin untuk iOS, mock untuk tes), kotlinx.serialization 1.13.0, kotlinx-coroutines 1.11.0, DataStore Preferences 1.3.0.
- `ApiClient`: envelope `{ success, data, meta, error }` dan error disamakan dengan `apps/web/lib/api.ts`: kode, pesan, status, dan details dari server; "Permintaan gagal (status)." bila balasan bukan JSON atau `success` false; NETWORK_ERROR dengan pesan web bila tidak terhubung. Token dikirim sebagai `Authorization: Bearer` ke `https://<slug>.ubykasir.com/api/v1` (hanya produksi, keputusan no. 9); endpoint publik tanpa token.
- `PosApi`: 27 fungsi untuk 21 endpoint layar tahap pertama (login staf, shell, Beranda, Kasir, Pesanan, Dapur). Path, query (`buildQuery` meniru URLSearchParams), dan body sama dengan web, termasuk alasan bawaan "Dibatalkan staf" dan "Refund staf".
- DTO: semua field punya default (field hilang tidak menggagalkan layar, seperti undefined di web); uang Double karena kolom DB `Decimal(14,2)`.
- `Session`: token di `SecureStore` (Android: AES-GCM dengan kunci Android Keystore; iOS: Keychain), slug toko dan `pos.homeView` di DataStore. Keluar menghapus token, slug toko tetap. Tidak ada refresh token otomatis, sama seperti web: token 12 jam habis berarti login lagi. Ini menyimpang dari rencana awal ("bearer + refresh"), demi perilaku yang sama dengan web.
- `AccountAuth` (login email pemilik/manajer, keputusan no. 3) tanpa mengubah server: `/auth/login` atau `/auth/password/login`, kode verifikasi, `/auth/tenants`, `/auth/select-tenant`, lalu URL handoff dipanggil tanpa mengikuti redirect dan cookie `tenant_session` (JWT staf yang sama dengan login PIN) disimpan sebagai token. Cookie challenge dan pemilih usaha disimpan di memori. Keamanan: handoff hanya diikuti bila https, host `<slug>.ubykasir.com`, dan path `/api/v1/auth/handoff`; "Ganti usaha" hanya membuka `https://ubykasir.com`.
- Bug ditemukan tes: field `channel: "POS"` tidak terkirim saat membuat pesanan karena kotlinx.serialization tidak menulis nilai default; diperbaiki dengan `encodeDefaults = true` (field null tetap tidak dikirim).
- Keychain iOS awalnya memakai Map Kotlin yang dijembatani ke CFDictionary; ditulis ulang dengan `CFDictionaryCreateMutable` karena kunci `kSecClass` adalah pointer CF yang tidak aman dijembatani lewat Map.
- Tes DataTest (9): envelope dan header Bearer di host tenant, error (409 dengan details, 502 bukan JSON, success false, jaringan putus), body dan query (create order tanpa key undefined, cancel, status PATCH, daftar pesanan dengan meta, confirm tanpa body), endpoint publik tanpa token, sesi tersimpan dan keluar, alur login email lengkap sampai token handoff, penolakan handoff ke host asing, login username dan pesan 429, `buildQuery`.
- Total tes: MoneyTest 5, DomainTest 3, DataTest 9 = 17 lolos.
- Belum dites: `AndroidSecureStore` (butuh Android Keystore, jadi perlu tes di emulator; direncanakan di tahap UI) dan `KeychainSecureStore` (butuh Xcode).
- Tidak dibawa: tombol simulasi `/dev/simulate/*` di Beranda (alat pengembangan).

## Tahap 2.4a: Format, status query, uang tambahan

- Format tanggal dan jam (`apps/web/lib/format.ts`): web memakai zona waktu perangkat (Intl tanpa `timeZone`), jadi port juga memakai zona perangkat. Ini mengoreksi rencana yang menyebut `Asia/Jakarta`. Fixture dibuat dengan menjalankan `format.ts` asli di Node untuk tiga zona (Asia/Jakarta, Asia/Makassar, UTC): 36 kasus `formatDateTime`/`formatTime`/`formatDate` (mis. "17 Des, 22.53", "Kamis, 1 Januari") dan 7 kasus `initials`. Library baru: kotlinx-datetime 0.8.0 (0.9.0 baru 3 hari).
- `Query` meniru React Query dengan pengaturan web (`app/providers.tsx`): data segar 10 detik, gagal diulang sekali setelah 1 detik, tanpa muat ulang saat fokus; polling hanya selama layar diamati; saat gagal data lama tetap tampil dengan error. QueryTest 3.
- Uang tambahan, tes dulu: input "Diskon %" Kasir (`Math.max(0, Math.min(100, Number(input) || 0))` dan `String(next)`, 17 kasus termasuk "", "150", "-5", "1e1", "12.", ".5") dan refund ubah item (`total lama - total baru` bila lunas, 6 kasus termasuk 0,3 - 0,1 = 0,19999999999999998). Bukti gagal dulu: 3 "Unresolved reference" sebelum port.
- Library baru untuk tahap ViewModel: lifecycle-viewmodel JetBrains 2.11.0, Koin 4.2.2.
- Keputusan pemilik tambahan dicatat di MIGRATION_PLAN.md bagian 11 (kode toko diisi sekali; layar yang belum diport dibuka versi web).
- Total tes: MoneyTest 7, DomainTest 3, DataTest 9, FormatTest 5, QueryTest 3 = 27 lolos.

## Tahap 2.4b: ViewModel dan DI

- ViewModel (commonMain, satu per layar web yang diport): `AppViewModel` (auth-provider: Loading/NeedsStore/SignedOut/SignedIn; error apa pun di `/auth/me` menghapus token), `StoreEntryViewModel` (kode toko diisi sekali: pola slug dari `config/domain.ts`, dicek ke `/public/store`), `PinLoginViewModel` (3 kali gagal mengunci 15 detik), `AccountLoginViewModel` (validasi seperti zod, kode 6 digit, jeda kirim ulang 60 detik, pemilih usaha memilih otomatis bila hanya satu, 401 "kedaluwarsa" dan 403), `ShellViewModel` (tab terlihat, "Ganti usaha"), `HomeViewModel` (dashboard 15 detik, omzet dan usaha 60 detik, tampilan beranda, kartu langkah awal pemilik, 3 aksi), `PosViewModel` (keranjang, total, aturan buka pembayaran, gabung ke open order meja, konflik 409, idempotency key `pos_<uuid>`), `OrdersViewModel` + `OrderDetailViewModel` (filter, cari, bayar READY langsung COMPLETED, ubah item dengan pesan refund, aksi modal), `KdsViewModel` (kolom dapur, polling 10 detik).
- Invalidasi query: `Invalidations` meniru `invalidateQueries` web dengan kunci yang sama ("orders", "dashboard", "products", dst.).
- Uang baru, tes dulu: statistik omzet Beranda (perubahan dari kemarin, % hari terbaik, rata-rata) dengan 12 fixture dari rumus TS asli. Bukti gagal dulu: 1 "Unresolved reference 'revenueStats'" sebelum port.
- DI: `appModule(PlatformDeps)` Koin; mesin HTTP, SecureStore, dan lokasi preferensi disuplai per platform. AppModuleTest memastikan semua ViewModel bisa dibuat.
- Tes ViewModel (13) memakai MockEngine dan dispatcher tes; DataStore diganti versi memori di tes ViewModel (persistensi berkas tetap dites di DataTest). Nama tes: appStartResolvesStoreAndSession, logoutSendsTokenAndClearsSession, storeCodeIsValidatedThenSaved, pinLoginLocksAfterThreeFailures, accountLoginValidatesLikeZodAndCodeStep, kitchenBoardAndAdvance, ordersFiltersSearchAndSelection, payingReadyOrderAlsoCompletesIt, itemEditRefundMessageAndRules, posCartMergesLinesAndComputesTotals, posOpenPaymentRulesAndMergeIntoOpenOrder, posCreateOrderResetsAndHandlesTableConflict, homeVariantCountsOnboardingAndConfirm.
- Total tes: MoneyTest 8, DomainTest 3, DataTest 9, AppModuleTest 1, FormatTest 5, QueryTest 3, ViewModelTest 13 = 42 lolos. Gerbang: test host Android, assembleDebug, kompilasi iOS (arm64 dan simulator) dan tes iOS berhasil.
- Penyimpangan: pesan validasi panjang maksimal 200 karakter memakai teks bawaan zod versi lama ("String must contain at most 200 character(s)"); hanya muncul bila input lebih dari 200 karakter.

## Tahap 2.5: UI Compose Multiplatform (commit c02db62)

- Library baru (versi persis, dirilis lebih dari 14 hari): lifecycle-viewmodel-compose 2.11.0 (2026-07-13), compose components-resources 1.13.0 (2026-12-01; versi sama dengan Compose MP yang sudah dipakai), coil-compose dan coil-network-ktor3 3.6.3 (2026-09-18) untuk logo dan foto produk.
- Layar (commonMain, sama untuk Android dan iOS): kode toko, login PIN, login email dengan kode verifikasi dan pemilih usaha, shell staf (header, tab, bottom nav kasir di ponsel, pita status langganan, Ganti Usaha, Keluar), Beranda (4 tampilan), Kasir (ponsel: daftar dan sheet order; tablet: grid dan panel 380), popup tambahan, pembayaran, dan order dikonfirmasi, Pesanan (daftar, panel, popup detail, struk, ubah item, batal/refund), Dapur.
- Gaya disalin dari Lavender OS web: warna di `Lv`, `fs()` meniru plugin skala font web (text-[Npx] tampil N+2 px), breakpoint 640/768/1024, bayangan soft dan lift.
- Tab yang belum diport membuka `https://<slug>.ubykasir.com/app/...` di browser (keputusan no. 13).
- Startup: Android `UbyKasirApp` memanggil `startUbyKasir(context)`, manifest diberi izin INTERNET dan `adjustResize`; iOS `MainViewController()` memulai Koin dengan Keychain.
- Bukti di emulator Pixel_6_API_35 (APK debug, server produksi, hanya data publik): layar kode toko tampil; "kopisore" diperiksa lalu daftar staf muncul (Dimas Dapur, Pemilik, Rina Kasir, Sari Manajer); PIN pad Rina tampil dengan pesan "Kasir dan staf dapur masuk dengan PIN." Tidak login: PIN tidak ditebak dan tidak ada transaksi.
- Total tes: MoneyTest 8, DomainTest 3, DataTest 9, AppModuleTest 1, FormatTest 5, QueryTest 3, ViewModelTest 13 = 42 lolos (statistik omzet ditambah field `best`, fixture diperbarui). Gerbang: test host Android, assembleDebug, kompilasi iOS (arm64 dan simulator) dan tes iOS berhasil.
- Penyimpangan: font sistem (web juga jatuh ke Arial karena Inter tidak dimuat); tombol "+ Tambah usaha" di pemilih usaha tidak dibawa (bergantung flag env server); "‹ Kembali" di login PIN kembali ke kode toko; tautan login email juga ada di layar kode toko; tombol simulasi `/dev/simulate` tidak dibawa; tombol "Cetak" struk memakai `LocalPrintReceipt` yang baru diisi di tahap perangkat keras.
- Belum diuji: layar setelah login (Beranda, Kasir, Pesanan, Dapur, shell) belum dilihat di perangkat karena butuh PIN atau akun; tampilan tablet; iOS (Xcode belum ada); tes UI otomatis belum ada.
- Menunggu pemilik: PIN atau akun uji di toko demo (atau toko staging) untuk memeriksa layar setelah login tanpa transaksi produksi.

### Tahap 2.5b: Pencocokan visual setelah login

- Dengan PIN dari pemilik, aplikasi (Rina, Kasir) dan web di Chrome emulator yang sama (Pixel_6_API_35) dibandingkan berdampingan. Hanya melihat; tidak ada pesanan, pembayaran, atau perubahan status.
- Diperbaiki: jarak huruf. `LocalTextStyle` Material menambah 0,5sp, sedangkan web 0. Akibatnya teks lebih lebar dan "Americano" patah menjadi "American / o". Sekarang 0 di `LavenderTheme`.
- Diperbaiki: harga monospace. Chrome Android menampilkan font mono web dengan ketebalan normal, sedangkan Compose memakai versi tebal. Semua teks mono sekarang `FontWeight.Normal`. Mencoba `FontSynthesis.None` tidak berpengaruh (Android punya mono tebal asli), jadi dikembalikan.
- Sama dengan web setelah perbaikan: Kasir ponsel (kategori, cari, daftar produk, bar Order Detail, sheet order), Pesanan (daftar dan popup detail #POS-1026), Dapur, header kasir, dan bottom nav. Ikon lingkaran tab Laporan memang bawaan web (`tab-icons.tsx`).
- Penyimpangan: nama produk panjang seperti "Cappuccino" dipatah per huruf di aplikasi, sedangkan di web kata itu meluber keluar kolom dan kartu terpotong (bug tata letak web, tidak ditiru). Panah dropdown memakai "▾", sedangkan web memakai panah bawaan browser.
- Belum dilihat: tampilan tablet, peran Pemilik/Manajer/Dapur (Beranda), dan popup pembayaran dengan item di keranjang (perlu menambah item; tidak dikonfirmasi).
- Total tes tetap 42 lolos; gerbang berhasil.

## Tahap 2.6: Halaman Laporan native (commit c4b4300)

- Atas permintaan pemilik, tab Laporan ("rep") sekarang layar native, tidak lagi dibuka di web. Sumber: `apps/web/app/app/reports/page.tsx`, `closing-receipt.tsx`, `period-reports.tsx`.
- Uang, tes dulu: rumus laci (modal awal `Number(x) || 0`, tunai diharapkan, selisih, label "Sesuai (Rp 0)"/"Lebih"/"Kurang"), persen kartu metode, Total Closing dengan penyesuaian, angka dan selisih struk (kurang dalam kurung). Fixture dibuat `generate.mjs` dari rumus TS asli: 16 kasus laci, 11 persen, 6 total, 11 angka struk. Bukti gagal dulu: 9 "Unresolved reference" (cashDrawer, cashDifferenceLabel, methodSharePercent, closingTotalAmount, receiptNumber, receiptDifference, formatLongDate, formatStamp, IdCollator).
- Format baru dari Intl id-ID asli: tanggal closing "Senin, 21 Des 2026" (6 kasus) dan cap waktu struk "21 Des 2026, 13:24" (24 kasus, 2 zona). Urutan kategori dan item struk memakai `localeCompare(..., 'id')`; `IdCollator` dites terhadap 18 nama (aksen, huruf besar/kecil, angka, tanda baca).
- Data: 6 DTO (DailyClosing, ReportSummary, SalesByChannelRow, IngredientUsageRow, WasteRow, StockReconciliationRow) dan 9 endpoint (`/reports/daily-closing`, `PATCH /store/outlet`, `POST /cash-counts`, summary, sales-by-channel, top-products limit 8, waste, ingredient-usage, stock-reconciliation).
- `ReportsViewModel`: izin `manage_cash_counts` (Simpan Closing), `view_reports` (laporan periode), `toggle_outlet` (Tutup/Buka Outlet); catatan cash count sama persis dengan web dan dipotong 300 karakter. Tes `reportsClosingEntriesDrawerSaveAndOutlet`: entri per item x metode, urutan struk, simpan hanya bila hitung aktual diisi (isi body), tutup outlet dan toast, ganti tanggal memuat ulang.
- Keputusan desain: setelah tutup/buka outlet, kunci "store" diinvalidasi (web memakai setQueryData; hasilnya sama, ditambah satu GET). Laporan bahan hanya diamati bila paket punya fitur "inv", sama dengan `enabled` di web. Tombol "Cetak" memakai `LocalPrintClosing`, diisi di tahap perangkat keras (seperti struk pesanan).
- Perbaikan yang ditemukan saat membandingkan dengan web di emulator:
  - Padding `<main>` mode kasir (`px-4 pb-3 pt-2`) sebelumnya hanya dipakai Kasir. Sekarang terpusat di `mainPadding()` dan dipakai Beranda, Pesanan, Dapur, Kasir, dan Laporan.
  - Keyboard menutupi kolom input karena `enableEdgeToEdge` membuat `adjustResize` tidak berlaku. Sekarang ada `imePadding()` di root App, dan menu bawah kasir disembunyikan selama keyboard tampil (di Chrome Android menu itu tertutup keyboard).
  - Tunai diharapkan tidak ikut berubah saat modal awal diisi (recompose); laci sekarang dihitung dari state yang diamati.
- Bukti di emulator Pixel_6_API_35 (Rina, Kasir; hanya melihat, tanpa menyimpan atau tutup outlet): tanggal 21 Des tampil "0 transaksi" sama dengan web; 10 Des tampil Rp32.000, QRIS 100%, Spanish Latte 1 pcs; modal awal 100000 dan aktual 99500 menampilkan "Kurang Rp500"; struk menampilkan Modal Awal 100.000, Saldo Akhir 100.000, Selisih (500).
- Penyimpangan: tanggal ditampilkan dd/mm/yyyy, sedangkan input tanggal Chrome mengikuti lokal perangkat (emulator en-US: 12/21/2026). Pemilih tanggal Material mengikuti bahasa perangkat. "Coba lagi" di laporan periode memuat ulang query, sedangkan web memuat ulang halaman.
- Belum diuji di perangkat: laporan periode (butuh peran dengan `view_reports`), Simpan Closing dan Tutup/Buka Outlet (mengubah data produksi; hanya dites dengan MockEngine), tampilan tablet, iOS.
- Total tes: MoneyTest 10, FormatTest 7, ViewModelTest 14, DataTest 9, AppModuleTest 1, QueryTest 3, DomainTest 3 = 47 lolos. Gerbang: test host Android, assembleDebug, kompilasi iOS (arm64 dan simulator) dan tes iOS berhasil.

## Tahap 2.6b: Laporan versi ponsel sesuai desain pemilik (commit 425d635)
- Permintaan pemilik: tata letak ponsel mengikuti desain "Html → Body.png"; lebar ≥640dp tetap memakai tata letak web.
- Berkas baru `ui/reports/ReportsPhone.kt`: header (kembali, judul, tanggal · toko, tutup/buka outlet, cetak), kartu total gradien, kartu metode 3 kolom, daftar item berkartu dengan lencana metode, Rekonsiliasi Kas Tunai, tombol Simpan Closing menempel di bawah (hanya bila `manage_cash_counts`).
- Uang: `formatCompactIDR` ("Rp 785rb", "Rp 1,48jt") dengan tes `MoneyTest.compactIdrForMethodCards` (10 kasus); tes ditulis dulu dan gagal kompilasi (fungsi belum ada), lalu lulus.
- Tes: 48 lulus, 0 gagal (Format 7, ViewModel 14, AppModule 1, Query 3, Data 9, Money 11, Domain 3); build Android + kompilasi iOS lulus.
- Bukti emulator (Rina): 10 Des: Rp32.000, "1 item terjual · QRIS", QRIS 100% "Rp 32rb", Spanish Latte QRIS; modal 100000 + aktual 100000 → "Sesuai (Rp 0)"; pemilih tanggal terbuka dari subjudul.
- Penyimpangan dari desain: tanggal ditulis sebelum nama toko (agar tidak terpotong di 360dp); modal awal berupa isian angka mentah, bukan "Rp 300.000"; tombol tutup/buka outlet ditambahkan di header karena tidak ada di desain; semua metode toko ditampilkan (4 kartu → baris kedua); total memakai format web "Rp32.000" tanpa spasi.
- Belum diuji di perangkat: tombol Simpan (Rina tidak punya izin), laporan periode di ponsel.

## Tahap 3.1: Printer struk Bluetooth (ESC/POS) (commit 85b3531)
- Temuan: web tidak mengirim ESC/POS; tombol Cetak memakai `window.print()` (kertas 58mm, globals.css) dan kartu Printer Bluetooth hanya pairing BLE. Keputusan pemilik (2026-12-21): Android lewat Bluetooth Classic SPP, iOS lewat BLE dengan UUID layanan web; printer dipilih di popup Cetak.
- commonMain `print/`: `EscPos.kt` (struk 32 kolom dari receipt-view.tsx dan closing-receipt.tsx; ESC @, ESC E tebal, hanya ASCII), `PrintService` (pilihan printer disimpan di DataStore `printer.id`/`printer.name`; Cetak tanpa printer membuka pemilih lalu mencetak setelah dipilih), `PrintUi.kt` (baris "Printer Bluetooth · Pilih/Ganti" + modal Pilih printer).
- `LocalPrintReceipt`/`LocalPrintClosing` dan parameter `App(...)` dihapus; popup Struk dan Cetak Rekap memanggil PrintService.
- androidMain `AndroidPrinters`: perangkat yang sudah dipasangkan (bondedDevices), RFCOMM UUID 00001101; izin BLUETOOTH_CONNECT diminta MainActivity (Android 12+), BLUETOOTH maxSdk 30. iosMain `IosPrinters`: CoreBluetooth, pindai 4 detik, tulis ke karakteristik writable per potongan.
- DataStore kini satu `single` dipakai Session dan PrintService (satu berkas tidak boleh punya dua DataStore); berkas `ubykasir.preferences_pb` tetap sama.
- Tes: 53 lulus, 0 gagal (Format 7, ViewModel 14, AppModule 1, Query 3, Data 9, Money 11, Domain 3, EscPos 4, PrintService 1). EscPosTest ditulis dulu dan gagal kompilasi (PrintLine/receiptLines belum ada); PrintServiceTest juga (Printers belum ada).
- Bukti emulator: popup Cetak Rekap menampilkan "Printer Bluetooth · Belum dipilih · Pilih"; Pilih → dialog izin Nearby devices → Allow → "Pilih printer" dengan petunjuk pasangkan (emulator tidak punya perangkat terpasang). Kode toko tetap ada setelah `adb install -r` (berkas preferences 30 byte).
- Catatan: aplikasi di emulator ditemukan terpasang baru (firstInstallTime 19:29:00, tepat saat install saya), jadi sempat dicopot di luar sesi ini; setelah masuk ulang, data bertahan saat dipasang ulang.
- Penyimpangan: logo toko tidak dicetak (shortcut di EscPos.kt); karakter non-ASCII ditransliterasi (× → x, · dan − → -, é → e, lainnya ?); jeda tetap 500ms+ setelah kirim (Android) dan 30ms per potongan (iOS).
- Belum diuji: cetak ke printer fisik (Android dan iOS), seluruh kode iOS (hanya kompilasi, tanpa Xcode).
- Menunggu pemilik: uji dengan printer thermal 58mm sungguhan; proyek Xcode iOS perlu `NSBluetoothAlwaysUsageDescription` di Info.plist; printer 80mm (48 kolom) belum didukung.

## Tahap 3.2: Ikon aplikasi dan splash screen Android (commit 38dc3b1)
- Sumber: `apps/web/app/icon.svg` (kotak #211A15, huruf P #F6EFE3); tidak ada aset baru yang dirancang.
- Ikon adaptif `mipmap-anydpi-v26/ic_launcher(_round).xml`: latar #211A15, foreground huruf P (viewBox 64 dipetakan ke 72dp area terlihat), lapisan monochrome untuk ikon bertema Android 13+. minSdk 26, jadi tidak perlu PNG per densitas.
- Splash: Android 12+ memakai `windowSplashScreen*` (latar Lv.canvas #F3F1FB, ikon P di lingkaran #211A15); Android 8-11 memakai `windowBackground` layer-list (canvas + ikon web 96dp). Tanpa dependensi baru (tidak memakai core-splashscreen).
- Bukti emulator (API 35): tangkapan 0,3 detik setelah start menunjukkan splash; ikon tampil di dock launcher.
- Tes: tidak ada logika baru; build debug lulus.
- Belum: ikon/splash iOS (belum ada proyek Xcode); splash Android 8-11 belum dilihat di emulator.

## Tahap 3.2b: Ikon dan splash memakai logo Uby Kasir (commit ba5a3dc)
- Permintaan pemilik: pakai logo Uby Kasir (`apps/web/public/brand/uby-kasir-light-bg.png`, 1006x498, dipakai auth-shell.tsx di latar terang), bukan icon.svg. Keputusan pemilik: logo lengkap juga di ikon launcher (meski "kasir" kecil).
- PNG disalin apa adanya ke `drawable-nodpi/logo_uby_kasir.png`. Ikon adaptif: latar putih, foreground `inset` persentase (logo selebar 58/108, di dalam zona aman 66). Splash 12+: latar putih, `splash_icon` inset (140dp di kotak 240dp, di dalam lingkaran 160dp). Splash 8-11: layer-list putih + logo 200x99dp. Vektor icon.svg lama dihapus.
- Bukti emulator API 35: splash menampilkan "Uby kasir" di tengah latar putih; ikon dock menampilkan logo lengkap.
- Catatan: ikon bertema (monochrome) memakai bentuk alfa logo; belum dilihat. iOS menunggu proyek Xcode.

## Tahap 3.3: Alur login email -> outlet -> staf -> PIN (commit f0bdae7)
- Keputusan pemilik (2026-12-22): login email+password -> kode verifikasi email -> pilih outlet (dilewati bila hanya 1) -> pilih staf -> PIN. Langkah "pilih staf" = semua staf aktif outlet (bukan hanya peran akun email), agar kasir dan dapur yang tanpa email tetap bisa masuk. Outlet disimpan di perangkat; keluar kembali ke daftar staf, "‹ Ganti outlet" kembali ke login email.
- Layar "Masukkan kode toko" (StoreEntryViewModel/Screen) dan tautan "Pemilik atau manajer: masuk dengan email" di layar staf dihapus. `AccountLoginViewModel(setup = true)`: daftar usaha dari /auth/tenants dipakai sebagai daftar outlet; memilih outlet = `session.selectTenant(slug)` tanpa /auth/select-tenant. "Ganti usaha" dari dalam aplikasi tetap memakai alur web (usaha -> peran -> PIN akun).
- Bug lama diperbaiki: logo di layar login email (Compose resource) tidak ikut ke APK sehingga layar itu crash (`MissingResourceException ... uby_kasir_light_bg.png`, tercatat juga 2026-12-21 19:20). Perbaikan: `androidResources { enable = true }` di shared/build.gradle.kts; APK kini berisi `assets/composeResources/.../uby_kasir_light_bg.png`.
- Tes: 53 lulus, 0 gagal (Format 7, ViewModel 14, AppModule 1, Query 3, Data 9, Money 11, Domain 3, EscPos 4, PrintService 1). Tes baru `deviceSetupPicksOutletAfterEmailCodeThenStaffPinLogin` (2 outlet menunggu pilihan, 1 outlet otomatis, tanpa /auth/select-tenant) ditulis dulu dan gagal kompilasi; tes kode toko dihapus bersama fiturnya.
- Bukti emulator: daftar staf menampilkan "‹ Ganti outlet"; ketuk -> layar Masuk dengan langkah Akun › Outlet › Staf › PIN dan logo Uby Kasir (sebelumnya crash).
- Belum diuji di perangkat: email sungguhan, kode verifikasi, dan pilih outlet (butuh akun pemilik; tidak ada kredensial).

## Tahap 4.1: Inventori native (commit ccbb3f8)
- Permintaan pemilik (2026-12-22): migrasi Inventori, Produk & HPP, Meja & QR, Website, Tagihan, Finance, Pengaturan ke aplikasi (tablet dan HP). Dikerjakan per modul, satu commit per modul; Inventori pertama.
- Port apps/web/app/app/inventory/page.tsx: KPI (total, rendah, habis, reservasi), tab Bahan baku/Riwayat stok (filter jenis dan bahan), modal Stok masuk, Penyesuaian, Waste, Batas biaya, Bahan baru; body dan toast sama dengan web, invalidasi ingredients/stock-movements/products/dashboard.
- Tablet (>= 640dp): tabel seperti web (komponen baru `DataTable`). HP: kartu per bahan/mutasi (web memakai tabel gulir horizontal).
- Angka input mengikuti `Number()` JS: `jsNumber` (kosong = 0, bukan angka = NaN), `jsonNumber` (NaN dikirim null), `jsNumberOrZero` (`|| 0`). Body dibangun dengan buildJsonObject agar null eksplisit (batas biaya kosong) tetap terkirim.
- Tes: 55 lulus, 0 gagal (Format 7, ViewModel 15, AppModule 1, Query 3, Data 9, Money 12, Domain 3, EscPos 4, PrintService 1). Tes baru `numberInputsBehaveLikeJsNumber` dan `inventoryFormsSendWebBodiesAndInvalidate` ditulis dulu dan gagal kompilasi.
- Belum dilihat di emulator: aplikasi di emulator dicopot di luar sesi (14:37:30) sehingga butuh login email pemilik; tidak ada kredensial.

## Tahap 4.2: Produk & HPP native (commit 48ccaf2)
- Port apps/web/app/app/products/page.tsx: tabel/kartu produk aktif, kolom mengikuti paket (QTY dan HPP manual untuk paket tanpa Inventori; HPP bahan, margin, kapasitas, pembatas bila fitur hpp), sakelar publikasi POS/QR/Web (QR/Web hanya bila fiturnya ada), modal Kategori baru, Produk baru, Edit (HPP manual), Hapus, Resep (tidak dilacak stok, baris bahan + qty).
- FeatureNotice dipindah dari PosScreen ke komponen bersama dengan nama fitur dari FEATURE_CATALOG (Domain.FEATURE_LABELS); Form helper (NumberInput, TextInput, TwoColumns, ModalActions) dipakai Inventori dan Produk.
- ProductDto: recipe kini bertipe (ingredientId, quantity), ditambah hpp, marginPercent, limitingIngredient.
- Tes: 56 lulus, 0 gagal (Format 7, ViewModel 16, AppModule 1, Query 3, Data 9, Money 12, Domain 3, EscPos 4, PrintService 1). Tes baru `productFormsSendWebBodies` (kanal, kategori, produk baru berresep vs HPP manual, validQty, resep membuang baris kosong/qty 0, hapus, edit costPrice null) ditulis dulu dan gagal kompilasi.
- Belum dilihat di emulator (butuh login email pemilik).

## Tahap 4.3: Meja & QR native (commit 0e6ab18)
- Port apps/web/app/app/tables/page.tsx: filter area, ringkasan terisi/kosong/nonaktif, kartu meja (label status perhatian dari API, permintaan + Layani, Kelola QR, Pesanan atau tombol aktif/nonaktif), modal Meja baru, QR (gambar data URL lewat coil, Ganti QR, Pratinjau menu, aktif/nonaktif), Pesanan meja (Lunasi, Tutup sesi), lembar QR semua meja. Grid 1/2/3/4 kolom pada <640/640/1024/1180dp.
- Penyimpangan: "Buka" pada pesanan meja membuka tab Pesanan dengan pesanan terpilih (web: modal detail); "Cetak" di lembar QR membuka halaman Meja web di peramban karena aplikasi tidak punya window.print.
- Tes: 57 lulus, 0 gagal (Format 7, ViewModel 17, AppModule 1, Query 3, Data 9, Money 12, Domain 3, EscPos 4, PrintService 1). Tes baru `tablesActionsMatchWeb` (hitungan, label status, detail, filter area, tambah, toggle, ganti QR, layani dengan body {}, lunasi, tutup sesi) ditulis dulu dan gagal kompilasi.
- Belum dilihat di emulator (butuh login email pemilik).

## Tahap 4.4: Website dan Tagihan native (commit 8995bde)
- Website (apps/web/app/app/website/page.tsx): sakelar kanal QR/Website/jam operasional (PATCH /store/settings satu kunci), pratinjau pelanggan (buka /order di peramban, QR meja ke tab Meja), status sinkronisasi (OK -> simulasikan gagal, FAIL -> coba ulang), produk publik dengan status stok; 2 kolom pada >= 1024dp.
- Tagihan (apps/web/app/app/billing/page.tsx): langganan + PlanSwitch (hanya Pemilik, Basic <-> Expert, invalidasi semua query lewat kunci baru "*"), rekening transfer, tagihan langganan per usaha, notifikasi (tandai dibaca), riwayat tagihan, modal detail (rincian, alasan tolak, bukti, pembayaran terverifikasi).
- Penyimpangan: unggah bukti dan unduh bukti membuka halaman Tagihan web di peramban (aplikasi belum punya pemilih/penyimpan berkas Android/iOS); ditandai shortcut di BillingScreen.kt.
- Tes: 59 lulus, 0 gagal (Format 7, ViewModel 19, AppModule 1, Query 3, Data 9, Money 12, Domain 3, EscPos 4, PrintService 1). Tes baru `websiteTogglesAndSyncMatchWeb` dan `billingReadAndPlanSwitchMatchWeb` ditulis dulu dan gagal kompilasi.
- Menunggu pemilik: keputusan apakah unggah bukti transfer perlu native (pemilih berkas) atau cukup lewat peramban.

## Tahap 4.5: Pengaturan native (commit 93b41ee)
- Port apps/web/app/app/settings/page.tsx, 8 tab: Profil toko (+ pratinjau, status hari ini), Jam operasional (tabel 7 hari, Salin jam Senin, batasi pesanan, hari libur), Pesanan dan QR (sakelar langsung simpan, angka simpan saat kehilangan fokus seperti onBlur), Pembayaran dan pajak, Struk (nama/alamat ke /store lalu /store/receipt, pratinjau, hapus logo, printer Bluetooth aplikasi menggantikan kartu Web Bluetooth), Staf dan peran (hanya Pemilik; tambah staf PIN 4 digit, email hanya Manajer oleh Pemilik, ubah PIN, aktif/nonaktif), Data dan sistem (audit bila fitur audit), Akun saya.
- Body PATCH /store/settings hanya berisi kunci yang diubah, urutan dan konversi Number() sama dengan web; draf diisi sekali per toko seperti initializedStoreRef.
- Penyimpangan (dibuka di Pengaturan web): unggah logo (pemilih + resize 128px), ekspor JSON, impor CSV produk/resep, kartu Akun saya (email + password) dan tambah usaha. Jam diketik HH:MM dan tanggal libur YYYY-MM-DD (web: input time/date), ditandai shortcut.
- Tes: 60 lulus, 0 gagal (Format 7, ViewModel 20, AppModule 1, Query 3, Data 9, Money 12, Domain 3, EscPos 4, PrintService 1). Tes baru `settingsDraftsSendWebBodies` ditulis dulu dan gagal kompilasi.
- Menunggu pemilik: perlu tidaknya pemilih berkas native (logo, CSV, bukti transfer) dan pemilih jam/tanggal native.

## Tahap 4.6: Finance (laporan) native (commit 4d4a6c4)
- Port apps/web/app/app/finance/page.tsx: akses hanya Pemilik/Manajer dengan view_reports, tab Laba Rugi/Neraca (bila fitur bal)/Arus Kas, pilihan periode (bulan ini, bulan lalu, tahun ini, kustom), posisi neraca, peringatan (biaya bahan tidak konsisten, periode ditutup/berjalan, kas negatif, penyusutan lama, saldo awal), tabel laporan dan catatan data. asOf hanya dikirim bila paket punya Neraca.
- Format uang/persen laporan sama dengan web: `financeMoney` ("(Rp 2.500)" untuk negatif, Math.round), `financePercent` (1 desimal, koma), `financePeriodRange`, `formatDisplayDate` ("5 Des 2026").
- Penyimpangan: ekspor Excel/PDF membuka Finance web (generator berkas belum ada di aplikasi); tanggal diketik YYYY-MM-DD. Subhalaman Finance (Beban, Pembelian, Utang, Modal & Prive, Kas Fisik, Aset Tetap, Audit Biaya, Tutup Periode) masih dibuka di peramban lewat tombolnya.
- Tes: 63 lulus, 0 gagal (Format 8, ViewModel 21, AppModule 1, Query 3, Data 9, Money 13, Domain 3, EscPos 4, PrintService 1). Tes baru `financeStatementFormatsMatchWeb`, `financePeriodsAndDisplayDate` (gagal kompilasi lebih dulu) dan `financeQuerySendsAsOfOnlyWithBalanceFeature`.

## Tahap 4.7: Subhalaman Finance native (commit 6fbe00d..dab1a9f)
- 6fbe00d Beban Operasional: filter periode/kategori, kartu total per kategori, tambah beban (bilangan bulat > 0), void (Manajer hanya <= 7 hari), Belanja bahan hanya untuk paket tanpa Pembelian.
- f5cb396 Pencocokan Kas Fisik: catat, sesuaikan selisih (Pemilik), void penyesuaian, void pencocokan.
- 6bec9b2 Penutupan Periode: tutup bulan (alasan lewati CashCount/pesanan pending dikirim hanya bila diisi), buka kembali dengan alasan dan PIN OWNER 4 digit.
- ea93739 Audit Biaya Bahan: ringkasan anomali, bahan tanpa batas biaya, rekonsiliasi replay, movement per bahan, produk tanpa resep, pesanan HPP 0, dry-run backfill HPP (hanya baca).
- ef90afb Aset Tetap: aset baru (sumber dana kas/utang/setoran pemilik, pinjaman wajib bila utang), void; hanya Pemilik yang menulis.
- de45177 Modal & Prive: total setoran/prive, terapkan saldo awal persediaan (sekali), setoran/prive, void.
- 148e82a Utang Bank / Leasing: pinjaman baru, bayar (pinjaman atau per angsuran), ubah jadwal angsuran (total pokok harus sama dengan pokok), void.
- dab1a9f Pembelian Stok: filter, kartu ringkasan, pembelian multi-item dengan konfirmasi harga menyimpang (>3x atau <1/3 rata-rata), bayar, refund, void, supplier baru. Tautan `/app/finance/<sub>` dari layar lain (mis. langkah onboarding "Catat biaya operasional") kini membuka subhalaman native.
- Keputusan desain: `CashGuard` meniru confirmNegativeCash web (cek kas hari ini lewat /reports/financial; gagal muat atau paket tanpa Neraca = lanjut) dan juga dipakai untuk konfirmasi harga menyimpang; dialog "Konfirmasi" menggantikan window.confirm. Subhalaman dibuka di dalam tab Finance (`FinanceHost`), tombol "Kembali ke Laporan" kembali ke laporan.
- Penyimpangan: tanggal diketik YYYY-MM-DD (belum ada pemilih tanggal native); toFixed(2) rasio harga memakai pembulatan setengah ke atas (beda hanya di tepi x.xx5, ditandai `shortcut:`).
- Tes: 72 lulus, 0 gagal (ViewModel 30, Format 8, Money 13, Data 9, Query 3, Domain 3, EscPos 4, PrintService 1, AppModule 1). Tes baru per subhalaman: `expensesCreateConfirmsNegativeCashAndVoids`, `cashCountsActionsFollowRolesAndSendWebBodies`, `periodCloseSendsOptionalSkipsAndReopenNeedsPin`, `costAuditSelectsFirstIngredientAndFormatsLikeWeb`, `fixedAssetsValidateFundingAndSendWebBodies`, `equityTotalsOpeningBalanceAndPriveCashGuard`, `loansCreatePayScheduleAndVoidMatchWeb`, `purchasesValidateConfirmDeviationAndSendWebBodies` (masing-masing gagal kompilasi lebih dulu); `financeSubpageLinksOpenNativeFinanceTab` ditulis setelah kode.
- Dua ekspektasi tes saya yang salah dikoreksi agar sesuai web, bukan dilonggarkan: Tutup Periode web mempertahankan bulan setelah simpan; Math.round(-512.5) = -512 di JS.
- Menunggu pemilik: uji tampilan di emulator butuh login email pemilik; pemilih tanggal/berkas native.

## Tahap 4.8: Pemilih tanggal dan jam bawaan sistem (commit 45832ac)
- Keputusan pemilik: kolom tanggal/jam memakai pemilih bawaan Android/iOS, bukan diketik.
- `DateInput`/`TimeInput` (commonMain) dengan `expect fun rememberNativePicker()`: Android memakai android.app.DatePickerDialog dan TimePickerDialog (24 jam); iOS memakai UIDatePicker (kalender inline untuk tanggal, roda untuk jam, locale id_ID) di lembar dengan tombol Batal/Pilih. Tanpa paket baru.
- Diganti: 19 kolom tanggal (Finance: laporan, Beban, Kas Fisik, Aset Tetap, Modal & Prive, Utang, Pembelian; Pengaturan: hari libur) dan 2 kolom jam (jam buka/tutup di Pengaturan). Batas tanggal maksimal hari ini hanya di kolom yang di web memakai max={today}.
- Tidak diganti: "Bulan (YYYY-MM)" di Tutup Periode, karena di web juga diketik.
- Tes: 73 lulus, 0 gagal (Format 9, ViewModel 30, Money 13, Data 9, Query 3, Domain 3, EscPos 4, PrintService 1, AppModule 1). Tes baru `pickerValuesRoundTrip` (gagal kompilasi lebih dulu). iOS: kompilasi lulus; satu perbaikan nama API (navigationItem, warna latar).
- Belum diverifikasi: tampilan dialog di emulator (layar Finance/Pengaturan butuh login pemilik) dan di perangkat iOS (belum ada proyek Xcode). UIDatePicker inline dan UIBarButtonItem(primaryAction:) butuh iOS 14+.

## Tahap 4.9: Uji di emulator dengan akun demo pemilik (commit 6f0ff95)
- Login akun demo di server produksi (ubykasir.com), outlet Kopi Sore, peran Pemilik (PIN dari pemilik). Tidak ada data yang disimpan; semua dialog ditutup dengan Batal/Cancel.
- Terlihat berfungsi: laporan Finance dengan data asli; kalender Android di filter Kustom (pilih 5 Des, rentang berubah jadi "5 Des 2026 s/d 22 Des 2026"); batas hari ini di Tambah beban (23 Des dst. abu-abu); jam Android 24 jam di Jam operasional; ke-8 subhalaman Finance terbuka tanpa crash dengan data asli (mis. Audit: 10 bahan tanpa batas biaya; Modal & Prive: setoran Rp 317.950).
- Perbaikan dari uji: label sakelar (PosSwitch) tampil sebagai teks sempit di baris jam operasional HP ("Buka Senin" satu huruf per baris); di web label itu hanya aria-label, kini hanya untuk pembaca layar (4 pemakai, semuanya sudah punya teks sendiri). Kolom tanggal menampilkan "1 Des 2026", nilai tetap YYYY-MM-DD.
- Tes: 73 lulus, 0 gagal (tanpa tes baru; perubahan tampilan saja).
- Belum terjelaskan: pada percobaan login pertama, setelah PIN Pemilik aplikasi kembali ke langkah Akun tanpa pesan; tidak terulang pada percobaan berikutnya dan log tidak mencatat galat. Kemungkinan dari ketukan otomatis lewat adb; perlu diamati bila terjadi pada pengguna.
- Bahasa kalender/jam Android mengikuti bahasa perangkat (emulator berbahasa Inggris).
- Saran keamanan untuk pemilik: ganti password akun demo karena sempat ditulis di percakapan.

## Tahap 4.10: Rapikan tampilan HP dan tablet (commit 05ac3e4, c29aaf8)
- Dicek di emulator HP (Pixel 6, 360x800dp) dan tablet (Pixel Tablet, 1280x800dp lanskap) dengan akun demo Pemilik di Kopi Sore. Tidak ada data yang disimpan; semua modal ditutup dengan Batal/Cancel.
- Halaman yang dicek di kedua ukuran: login (Masuk, Pilih usaha/outlet, PIN), Beranda (4 mode di tablet), Kasir (+add-on, detail order), Pesanan (+panel, Detail & riwayat), Dapur, Inventory (+Riwayat stok, modal stok), Produk & HPP (+Resep), Meja & QR (+Kelola QR), Website, Laporan (Closing Harian + Laporan periode), Tagihan, Finance (Laba Rugi, Neraca, Arus Kas, 8 subhalaman dan 7 modalnya), Pengaturan (8 tab).
- Perbaikan HP (05ac3e4): tombol header Beranda dan aksi PageHeader membungkus seperti flex-wrap web; harga produk Kasir pindah ke bawah nama; meta pesanan 2 baris; garis riwayat mengikuti tinggi isi; kolom qty resep 72dp; Staf dan peran jadi daftar bertumpuk di bawah 480dp; kartu metode Laporan memisahkan label dan persen; tabel Laporan bergulir horizontal bila sempit; tombol + supplier sejajar dengan select.
- Koreksi Tahap 4.9: web menampilkan `label` sakelar (packages/ui switch.tsx), hanya `aria-label` yang tersembunyi. PosSwitch kini menampilkan `label` dan punya `ariaLabel` terpisah untuk 4 pemakai aria-label web (jam operasional, metode bayar, publikasi kanal produk, tidak dilacak stok). Ini memperbaiki sakelar "Kanal pemesanan" yang tadinya tanpa label.
- Perbaikan tablet (c29aaf8): filter Pesanan selebar isi seperti `<select>` web (sebelumnya merentang penuh); kolom Status tabel Produk diperlebar sehingga "Setup belum lengkap" tidak terpotong; label "0 transaksi" di kartu Total Penjualan pindah baris, tidak terpecah dua baris; pemilih tanggal Laporan (Closing Harian dan Dari/Sampai periode) memakai pemilih bawaan sistem seperti kolom tanggal lain (Tahap 4.8), menggantikan dialog Material3.
- Tes: 73 lulus, 0 gagal (AppModule 1, Data 9, Domain 3, EscPos 4, Format 9, Money 13, PrintService 1, Query 3, ViewModel 30); kompilasi iOS lulus. Tanpa tes baru; perubahan tampilan saja.
- Bukti: tangkapan layar tiap halaman di kedua emulator; kalender Android terbuka dari tanggal Closing Harian di tablet dan HP (tanggal setelah hari ini abu-abu), CANCEL menutup tanpa perubahan.
- Temuan terbuka: Produk & HPP kadang tampil "Belum ada produk" (kosong, bukan galat) walau server mengirim 13 produk dan parsing JSON yang sama lulus; Muat ulang tidak memulihkan, mulai ulang aplikasi memulihkan. Muncul dua kali bersamaan dengan server lambat; belum bisa direproduksi dengan sengaja.
- Temuan terbuka: saat server lambat (curl 5,3 detik) Inventory sempat menampilkan "Tidak dapat terhubung ke server"; Coba lagi berhasil. Klien Ktor/OkHttp memakai batas waktu bawaan (10 detik) tanpa HttpTimeout; tidak diubah.
- Menunggu keputusan pemilik: dialog add-on Kasir menampilkan nama add-on dua kali (teks baris dan label sakelar), sama seperti web (apps/web/app/app/pos/page.tsx `label={modifier.name}`); dibiarkan demi kesamaan dengan web.

## Tahap 4.11: Cetak otomatis dan printer dapur (commit 4e0e19a)
- Permintaan pemilik: saat Konfirmasi Order di Kasir, cetak otomatis dan bisa ke beberapa printer (mis. dapur makanan, dapur minuman).
- Keputusan pemilik: struk ke printer kasir plus tiket ke printer dapur; pembagian menurut kategori produk; pengaturan disimpan di perangkat; hanya dari Kasir (bukan konfirmasi QR/website di Pesanan).
- Pengaturan > Struk: panel "Printer struk (kasir)" (printer yang sudah ada) dan "Printer dapur" (nama, printer Bluetooth, kategori; tambah dan hapus). Disimpan di DataStore `printer.kitchens` sebagai JSON.
- Tiket dapur 32 kolom: nama printer, No, Waktu, Layanan, lalu item ("2x Latte" tebal), add-on, catatan item, dan catatan pesanan; tanpa harga. Item yang kategorinya tidak dipilih printer mana pun hanya tampil di struk.
- Pencetakan berurutan per printer; satu printer gagal tidak menghentikan yang lain (toast per printer). Gagal menyiapkan cetakan tidak memengaruhi order yang sudah dibuat. Tanpa printer yang diatur, tidak ada yang dicetak.
- Tes: 77 lulus, 0 gagal (AppModule 1, Data 9, Domain 3, EscPos 4, Format 9, KitchenPrint 3, Money 13, PrintService 1, Query 3, ViewModel 31). Tes baru: `KitchenPrintTest` (3) dan `posConfirmPrintsReceiptAndKitchenTicketsByCategory`, yang menemukan bahwa galat cetak sempat tampil sebagai galat order; sudah diperbaiki.
- Bukti: di emulator HP panel Printer dapur tampil, kartu berisi nama, "Pilih" printer, dan chip kategori Coffee/Non-coffee/Drinks/Desserts; pemilih printer terbuka. Entri uji sudah dihapus.
- Belum diuji: printer fisik (emulator tanpa Bluetooth), termasuk beberapa printer sekaligus. iOS: kompilasi lulus.
- Temuan lain: tombol Komplimen di Kasir tidak muncul karena dimatikan di Pengaturan > Pembayaran dan pajak untuk Kopi Sore; perilakunya sama dengan web, jadi tidak diubah.
- Temuan lain: menu tidak muncul saat QR meja dipindai karena URL QR tanpa subdomain toko; diperbaiki di server (repo web, commit 8061fdb, belum di-deploy).

## Tahap 4.12: Bunyi dan banner panggilan pelayan (commit 7035c58)
- Permintaan pemilik: bunyi dan notifikasi saat pelanggan menekan "Panggil pelayan" atau "Minta bill" di menu QR meja. Sebelumnya tidak ada bunyi di web maupun aplikasi; panggilan hanya terlihat di Beranda (diperbarui tiap 15 detik) dan Meja & QR (tidak diperbarui otomatis).
- Keputusan pemilik: banner dan bunyi di dalam aplikasi (tanpa notifikasi sistem Android); untuk semua peran kecuali Dapur.
- Cara kerja: shell memuat `GET /service-requests?status=PENDING` tiap 10 detik bila peran bukan KITCHEN dan toko punya fitur `qr`. Panggilan yang belum pernah terlihat di perangkat memicu bunyi sekali (Android: nada notifikasi bawaan, ikut volume dan mode senyap; iOS: suara sistem 1007). Banner merah muda di atas semua halaman: "Meja 01 · Panggil pelayan", "Sejak 19.17", tombol "Selesai dilayani" (`POST /service-requests/:id/serve`); lebih dari 3 panggilan ditampilkan "+N permintaan lain di Meja & QR".
- Tanpa perubahan server dan tanpa paket baru.
- Tes: 78 lulus, 0 gagal (AppModule 1, Data 9, Domain 3, EscPos 4, Format 9, KitchenPrint 3, Money 13, PrintService 1, Query 3, ViewModel 32). Tes baru `serviceCallsSoundOnlyForNewCallsAndServe`: Dapur dan toko tanpa QR tidak dipantau, bunyi hanya untuk panggilan baru, Selesai dilayani memuat ulang daftar, panggilan berikutnya terlihat setelah 10 detik. iOS: kompilasi lulus.
- Bukti: terpasang di emulator HP dan tablet, berjalan tanpa crash; tanpa panggilan, banner tidak tampil.
- Belum diuji: panggilan sungguhan. Membuat panggilan berarti menulis data di produksi, dan toko sedang Tutup (server menolak panggilan saat toko tutup). Perlu dicoba pemilik saat toko buka.
- Batasan: hanya saat aplikasi terbuka di layar; aplikasi tertutup atau di latar belakang tidak berbunyi (butuh push notification dari server). Web staf tetap tanpa bunyi.

## Tahap 4.13: Push notification dari server (BERHENTI, menunggu pemilik)
- Permintaan pemilik: push notification dari server untuk panggilan pelayan, agar tetap berbunyi saat aplikasi ditutup atau di latar belakang.
- Berhenti sesuai AGENTS.md: push Android membutuhkan Firebase Cloud Messaging (proyek Firebase/Google Cloud, `google-services.json` untuk aplikasi, dan kunci service account untuk server). iOS membutuhkan kunci APNs dari akun Apple Developer, yang dikirim lewat FCM atau langsung ke APNs. Belum ada kode yang diubah.
- Yang dibutuhkan dari pemilik bila memilih FCM: (1) proyek Firebase dengan aplikasi Android `com.ubykasir.pos`, (2) `google-services.json` (boleh masuk repo aplikasi; isinya pengenal, bukan rahasia), (3) kunci service account JSON untuk server, disimpan hanya di `.env` produksi, tidak di repo, (4) untuk iOS: kunci APNs (.p8), Key ID, dan Team ID.
- Perkiraan pekerjaan bila disetujui: migrasi baru tabel token perangkat per staf/tenant; endpoint daftar dan hapus token; server mengirim push saat `POST /public/service-requests` ke perangkat Pemilik/Manajer/Kasir tenant itu; aplikasi meminta izin notifikasi (Android 13+), mendaftarkan token saat login, menghapusnya saat logout, dan menampilkan notifikasi berbunyi. Paket baru wajib versi persis dan dirilis lebih dari 14 hari.
- Alternatif tanpa Google: foreground service Android yang terus memeriksa `/service-requests` dengan notifikasi tetap "UbyKasir memantau panggilan" di status bar. Berbunyi walau aplikasi di latar belakang, tetapi tidak setelah aplikasi dihentikan paksa, memakai baterai lebih banyak, dan tidak berlaku di iOS.
- Menunggu pemilik: pilih FCM (siapkan kredensial di atas) atau alternatif foreground service.

## Tahap 4.13 (lanjutan): Push notification FCM (commit b3670f4)
- Pemilik memilih FCM dan membuat proyek Firebase `ubykasir` (tanpa Analytics); `google-services.json` diberikan. Server: repo web branch `feat/push-service-calls` (2df0b8c, 0fa85cd, docs d97f887).
- Paket baru: `com.google.firebase:firebase-messaging:26.0.2` (Google Maven, last-modified 2026-11-11; 26.0.3 rilis 2026-12-09, baru 13 hari). Plugin google-services tidak dipakai: empat nilai dari `google-services.json` (app id, sender id, API key, project id) ditulis di `androidApp/src/main/res/values/firebase.xml`. Itu pengenal publik Firebase, bukan rahasia; sebaiknya API key dibatasi ke aplikasi Android di Google Cloud Console.
- Aplikasi: `devicePushToken()` expect/actual (Android: minta izin POST_NOTIFICATIONS di Android 13+ lewat peminta izin MainActivity, lalu `FirebaseMessaging.token`; iOS: null). Shell memanggil `syncPush(watch)` setelah entitlements termuat: peran yang dipantau mendaftarkan token, peran lain (Dapur, toko tanpa QR) melepasnya agar perangkat bersama tidak ikut berbunyi. Tombol Keluar melepas token dulu (batas 3 detik) lalu keluar.
- Notifikasi saat aplikasi di latar belakang atau tertutup ditampilkan sistem dari payload `notification` di channel `service_calls` ("Panggilan pelayan", IMPORTANCE_HIGH, suara default) yang dibuat di `UbyKasirApp`. Saat aplikasi terbuka, banner dan bunyi Tahap 4.12 yang berlaku.
- Tes: 79 lulus, 0 gagal (AppModule 1, Data 9, Domain 3, EscPos 4, Format 9, KitchenPrint 3, Money 13, PrintService 1, Query 3, ViewModel 33). Tes baru `pushTokenRegisteredForWatchersAndRemovedForKitchenAndLogout`. iOS: kompilasi lulus.
- Bukti emulator HP (Google APIs): logcat "FirebaseInitProvider: FirebaseApp initialization successful"; dialog "Allow UbyKasir to send you notifications?" muncul dan diizinkan; `dumpsys notification` menunjukkan channel `service_calls` mImportance=4 dengan suara notifikasi.
- Batasan: token yang diperbarui FCM saat aplikasi tertutup baru terdaftar saat aplikasi dibuka lagi (tanpa `onNewToken`). Sesi yang kedaluwarsa tanpa Keluar meninggalkan token sampai staf lain login di perangkat itu atau staf dinonaktifkan. iOS belum.
- Menunggu pemilik: kunci service account di server dan deploy (lihat docs repo web); uji ujung ke ujung dengan QR asli saat toko buka; untuk iOS: kunci APNs (.p8), Key ID, Team ID.

## Merge ke main (c7f64ef)
- Atas permintaan pemilik: `feat/kmp-app` (57 commit) di-merge `--no-ff` ke main 59610ea dan di-push. Tanpa konflik; tree hasil merge identik dengan `feat/kmp-app` yang lulus gerbang terakhir (79 tes, 0 gagal; iOS kompilasi lulus).
- Masih menunggu pemilik: tes printer sungguhan, pemilih file native, proyek Xcode iOS dan push iOS (APNs), keystore rilis, ganti kata sandi demo.

## Tahap 4.14: Upload gambar produk (commit 0ae651f)
- Permintaan pemilik: ganti URL gambar dengan upload, di mobile dan web (server: repo web branch `feat/product-image-upload`).
- Android: `rememberImagePicker` expect/actual memakai pemilih foto bawaan (`PickVisualMedia`, tanpa izin penyimpanan), `ImageDecoder` (ikut orientasi EXIF) mengecilkan ke 1024 px, JPEG 85% berlatar putih. `activity-compose` (sudah dipakai androidApp, versi sama) ditambahkan ke shared androidMain; tanpa paket baru.
- `ApiClient.request` menerima body `jpeg`; `PosApi.uploadProductImage`; `ProductsViewModel.uploadImage` mengisi form yang terbuka dan menahan tombol simpan selama unggah. Image loader coil memetakan path relatif `/api/v1/media/...` ke `https://ubykasir.com`.
- Tes: 80 lulus, 0 gagal (ViewModel 34). Tes baru `productImageUploadFillsOpenFormAndShowsErrors`. iOS: kompilasi lulus.
- Bukti emulator HP: form "Produk baru" menampilkan "Gambar (opsional)" dengan tombol "Pilih gambar"; mengetuknya membuka PhotoPickerActivity Android; ditutup dengan Back lalu Batal, tidak ada data tersimpan.
- Belum diuji: unggah sungguhan (endpoint belum di produksi). iOS: tombol belum berfungsi (shortcut, menunggu proyek Xcode). Android 8.x: orientasi EXIF diabaikan.

## Tahap 4.15: Mode offline Kasir (commit fc77471)
- Permintaan pemilik: HP/tablet tetap jalan saat internet lemah/putus dan sinkron di latar belakang saat online. Keputusan pemilik: Kasir saja (halaman lain memakai data yang sudah termuat); server tetap menerima pesanan offline walau stok kurang; struk dengan nomor sementara. Server: repo web branch `feat/offline-orders`.
- `OfflineStore` (single Koin): `cached(name)` menyimpan respons terakhir per tenant di DataStore dan memakainya saat `ApiException.status == 0`; antrean `PendingOrder` per tenant (persisten); `syncOnce` berurutan dari yang terlama: sukses dihapus, jaringan putus/401/5xx berhenti, 4xx lain ditandai gagal dengan pesan server; loop tiap 15 detik dan langsung saat koneksi kembali.
- Kasir: store, entitlements, products, tables lewat cache. Kunci pesanan `OFF-XXXX-<uuid>`; bila Konfirmasi Order gagal karena jaringan (termasuk timeout koneksi lemah), body yang sama + `offlineAt` masuk antrean, keranjang direset, modal konfirmasi menampilkan nomor sementara, struk (data toko dan pengaturan struk dari cache, total dari `computeOrderTotals`) dan tiket dapur dicetak lokal. Bila server ternyata sudah menerima percobaan pertama, sinkron menjawab duplicate tanpa pesanan ganda.
- Sesi: `AppViewModel` tidak lagi menghapus token bila `/auth/me` gagal karena jaringan (sebelumnya koneksi lemah membuat staf keluar); data staf disimpan saat login PIN dan saat `/auth/me` berhasil. Penyimpangan dari web (auth-provider.tsx menghapus token pada galat apa pun) karena web tidak punya mode offline; galat selain jaringan tetap menghapus token.
- Banner shell: "Offline · memakai data terakhir · N pesanan menunggu sinkron · M gagal"; "Lihat" membuka daftar pesanan gagal dengan Coba lagi dan Hapus.
- Tes: 82 lulus, 0 gagal (ViewModel 36). Tes baru `posOfflineQueuesOrderPrintsLocallyAndSyncsWithSameKey` dan `appStartOfflineKeepsSessionAndUsesLastStaff`; `posCreateOrderResetsAndHandlesTableConflict` disesuaikan ke format kunci baru. iOS: kompilasi lulus.
- Bukti emulator HP: login PIN Pemilik, buka Kasir online, mode pesawat, aplikasi dihentikan dan dibuka lagi: langsung masuk Kasir, 13 menu dan gambar tampil, banner "Offline · memakai data terakhir". Tidak ada pesanan dibuat (sinkron akan menulis transaksi nyata di produksi).
- Batasan: sinkron hanya selama proses aplikasi hidup (termasuk latar belakang), tidak setelah dihentikan paksa sampai dibuka lagi; tambah item ke open order, ubah status, dan halaman selain Kasir tetap butuh koneksi; menu tab saat offline hanya yang tidak butuh data paket; Hapus pada pesanan gagal menghilangkan catatan penjualan itu dari perangkat.
- Menunggu pemilik: deploy server sebelum APK ini dipakai (server lama menolak field `offlineAt`? tidak: Zod membuang field tak dikenal, tetapi cek stok/meja tetap berlaku sehingga pesanan offline bisa gagal sinkron); uji pesanan offline sungguhan.

## Tahap 4.15 (lanjutan): Verifikasi tablet (commit 88b8926)
- Atas izin pemilik, APK dipasang di emulator tablet (sedang di usaha anf; jendela QR Meja 01 ikut tertutup). Dialog izin notifikasi muncul dan diizinkan.
- Form "Produk baru" di tablet: "Gambar (opsional)" + "Pilih gambar" rapi di modal 384 dp; mengetuknya membuka PhotoPickerActivity; ditutup dengan Back dan Batal.
- Temuan: saat offline header shell menampilkan fallback "Kopi Sore" (sama dengan web `store?.name ?? 'Kopi Sore'`) dan semua tab termasuk Inventory, karena query store/entitlements di ShellViewModel belum lewat cache. Diperbaiki memakai `OfflineStore.cached` dengan kunci yang sama dengan Kasir. Tes baru `shellOfflineKeepsStoreNameAndPlanTabs`.
- Bukti tablet setelah perbaikan (mode pesawat, aplikasi dibuka ulang): header "anf · Tutup · Basic · Trial 7 hari", tanpa tab Inventory, banner "Offline · memakai data terakhir", katalog "Packet nasi Ayam" dan panel Order detail berdampingan. Mode pesawat dimatikan lagi. Tidak ada data yang dibuat.
- Tes: 83 lulus, 0 gagal (ViewModel 37). APK yang sama dipasang juga di emulator HP.

## Tahap 4.15 (lanjutan): Gambar pertama dari tablet dan perbaikan refresh katalog (commit 646225e)
- Atas permintaan pemilik: gambar dari dcostseafood.id (JPEG 760x760, 207 KB) diunduh, didorong ke galeri emulator tablet, lalu diunggah lewat Produk & HPP > Edit "Packet nasi Ayam" (usaha anf) > Pilih gambar > Simpan. Field lain tidak diubah.
- Bukti: /api/v1/public/menu anf memuat imageUrl /api/v1/media/products/eb2ef0fc-.../48521c7f-....jpg; GET di ubykasir.com dan anf.ubykasir.com 200 image/jpeg 127706 byte (dikecilkan di perangkat), cache-control immutable. Kasir tablet menampilkan foto.
- Temuan: setelah Simpan, katalog Kasir tetap tanpa gambar sampai aplikasi dibuka ulang. Penyebab: CategoryChips, PhoneLayout, dan Catalog membaca produk lewat vm (StateFlow.value) tanpa berlangganan, sehingga Compose tidak menggambar ulang saat query produk diperbarui. Diperbaiki dengan berlangganan state produk di ketiganya. Perbaikan belum diulang di emulator (perlu mengubah produk produksi lagi).
- Tes: 83 lulus, 0 gagal. APK dipasang di emulator tablet dan HP.

## Tahap 4.16: Refresh daftar produk dan service fee online food (commit 952d758, ff7d742)
- Laporan pemilik: setelah Simpan di Edit produk, nama, harga, QTY, dan HPP di daftar Produk & HPP tidak berubah. Penyebab: `ProductsScreen` menghitung daftar (vm.visibleProducts, hppEnabled, manualHpp) di luar `BoxWithConstraints`, sedangkan state query hanya dibaca di dalamnya, sehingga hanya subkomposisi yang digambar ulang dengan daftar lama. Diperbaiki dengan membaca state di tingkat layar. Tes `productEditRefreshesListAfterSave` (memastikan ViewModel memuat ulang). Layar lain dengan pola sama sudah membaca state di tingkat atas (Tables, Finance, Orders, Shell).
- Service fee online food (server: repo web branch `feat/online-service-fee`): `computeOrderTotals` + `ServiceFee`; `PosState.serviceFeeType/serviceFeeInput`; `serviceFee()` null selain ONLINE atau komplimen; dikirim di `CreateOrderBody.serviceFee` (juga antrean offline); popup pembayaran isian "Service fee" + tombol Rp/%; ringkasan, struk ESC/POS, dan detail pesanan berlabel "Service fee" untuk online food.
- Tes: 86 lulus, 0 gagal (Money 14, ViewModel 39). Baru: `onlineServiceFeeReplacesStoreServiceAndIsUntaxed`, `posOnlineServiceFeeReplacesStoreServiceAndIsSent`. iOS: kompilasi lulus.
- Belum dicek di emulator: menyimpan produk dan membuat pesanan menulis data produksi.
- Menunggu pemilik: deploy server dengan migrasi sebelum APK ini dipakai untuk online food (server lama membuang serviceFee dan memakai service toko).
- Lanjutan (commit 1fa3327): uji tampilan di emulator tablet (anf, tanpa konfirmasi order) menemukan total popup tidak ikut berubah saat fee diisi (label sudah "Service fee (10%)" tetapi Rp0); penyebab sama: `PaymentModal` memanggil `vm.totals()` di luar lambda yang membaca state. `totals(s)` kini menerima state yang di-collect (PaymentModal, PhoneLayout, CheckoutButton, localOrder). Bukti setelah perbaikan: 10% -> "Service fee (10%) Rp2.000, Total Rp22.000"; Rp 3000 -> "Service fee Rp3.000, Total Rp23.000" (anf tanpa pajak). Keranjang dikosongkan, tidak ada pesanan dibuat. Tes 86/0.

## Tahap 4.17: Hapus teks versi di Data dan sistem (commit a59e9f5)
- Sama dengan web: baris "Versi MVP · PostgreSQL + Prisma + Fastify + Next.js" dihapus. Tes 86 lulus, 0 gagal.

## Tahap 4.18: Tombol Edit produk di semua paket (commit 39d0c88)
- Sama dengan web (repo web branch feat/product-edit-all-plans): Edit tampil di semua paket; paket Inventory tanpa HPP manual/QTY di form maupun PATCH; canEdit hanya memvalidasi HPP/QTY untuk HPP manual. Tes `productEditOnInventoryPlanSendsOnlyBasicFields`. Tes 87 lulus, 0 gagal.
- Lanjutan (commit aec177c): uji di emulator tablet (Kopi Sore, Expert) menemukan tombol Hapus terpotong menjadi ".." karena kolom aksi (bobot 1.6) tidak muat 3 tombol; bobot kini 2.4 bila tombol Resep tampil. Bukti setelah perbaikan: setiap baris menampilkan Resep, Edit, Hapus utuh; form Edit menampilkan "HPP dihitung dari resep; ubah lewat tombol Resep." tanpa HPP per porsi dan QTY; ditutup dengan Batal tanpa menyimpan. Tes 87/0.

## Tahap 4.19: Keystore rilis (commit ebd9271) — BERHENTI: lint rilis crash
- Permintaan pemilik: buat keystore. Dibuat di luar repo: `~/.ubykasir/ubykasir-release.jks` (PKCS12, RSA 4096, alias `ubykasir`, berlaku 10.000 hari, DN "CN=UbyKasir, O=UbyKasir, C=ID") dan `~/.ubykasir/keystore.properties` (storeFile, storePassword, keyAlias, keyPassword). Kata sandi acak 32 karakter dari `openssl rand`, tidak pernah ditampilkan; folder 700, berkas 600. Repo tidak memuat keduanya (`.gitignore` menolak *.jks dan keystore.properties; `git ls-files` 0).
- `androidApp/build.gradle.kts`: signingConfig release dari berkas itu (atau `-Pubykasir.signing=<berkas>`); tanpa berkas, rilis tanpa tanda tangan seperti sebelumnya. Debug tidak berubah. Tes 87/0.
- Bukti tanda tangan: build diagnosis dengan lint dilewati (`-x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease`, tanpa mengubah konfigurasi) menghasilkan `apk/release/ubykasir.apk` 14.448.756 byte; `apksigner verify` valid, DN CN=UbyKasir, SHA-256 sertifikat fc998235e4f3cc8f455f77e47bbd3ccf05a5f28effec44af427ef98096210eea.
- Masalah: `assembleRelease` gagal di `lintVitalAnalyzeRelease` (pertama kali build rilis dijalankan): "Unexpected failure during lint analysis of AndroidManifest.xml", stack `NoClassDefFoundError: PlatformGraphicsInfo.createToolkit` (lint/Kotlin analysis membuka AWT). Perbaikan 1: `-Djava.awt.headless=true` di org.gradle.jvmargs — gagal (lint di worker terpisah). Perbaikan 2: + `android.experimental.runLintInProcess=true` — gagal. Keduanya dikembalikan. Berhenti sesuai aturan (2 perbaikan).
- Menunggu pemilik: pilih (a) menonaktifkan lint vital khusus rilis (`lint { checkReleaseBuilds = false }`; melonggarkan pemeriksaan, jadi butuh keputusan pemilik), atau (b) penyelidikan lanjutan (versi lint/JDK). Pemilik wajib mencadangkan `~/.ubykasir/` (keystore + kata sandi) di tempat aman di luar laptop: tanpa keduanya aplikasi di Play Store tidak bisa diperbarui.
- Lanjutan (commit a1605bd): keputusan pemilik (a) `lint { checkReleaseBuilds = false }` dengan komentar shortcut untuk diaktifkan lagi setelah AGP/lint tidak crash. `assembleRelease` normal berhasil: `apk/release/ubykasir.apk` 14.448.756 byte, `apksigner verify` valid, DN CN=UbyKasir, SHA-256 fc998235…096210eea, package com.ubykasir.pos versionCode 1 versionName 0.1.0, tidak debuggable. Tes 87/0. Belum dipasang di perangkat (pindah dari APK debug ke rilis wajib uninstall sekali karena tanda tangan berbeda).
- Lanjutan: atas permintaan pemilik digabung ke main (8c249fa, tree sama dengan branch). APK rilis dari main (tanda tangan valid) dipasang di emulator tablet: sebelum uninstall dicek tidak ada pesanan offline menunggu sinkron; uninstall versi debug, install rilis (versionCode 1, pkgFlags tanpa DEBUGGABLE). Aplikasi terbuka di layar Masuk langkah 1 (email dan password pemilik); login dilakukan pemilik karena kredensial akun tidak disimpan di repo/memori.

## Tahap 4.20: Kasir di Galaxy Tab A9 (commit c9b3c63)
- Laporan pemilik (tangkapan layar Tab A9, Ayam Geprek Sambel Cenghar): layar Kasir hancur, katalog tinggal satu baris terpotong di antara header dan Order detail.
- Akar masalah: layout berdampingan hanya untuk lebar >= 1024dp; Tab A9 landscape (1340x800 px, ±893-1005 x 533-600 dp) jatuh ke layout atas-bawah yang butuh tinggi.
- Perbaikan: `lg = maxWidth >= 1024.dp || maxWidth > maxHeight` di PosScreen. Tablet besar landscape tidak berubah; tablet potret tetap atas-bawah; HP (< 768dp) tetap PhoneLayout.
- Bukti di emulator (emulator HP diubah sementara ke wm size 1340x800, kemudian dikembalikan ke 720x1600/320; Kopi Sore, Sari Manajer PIN): sebelum, katalog terpotong sama seperti tangkapan pemilik; sesudah, density 213: katalog 2 kolom + Order detail di kanan; density 240: tetap berdampingan, 2 item di keranjang Rp52.000, daftar item bisa digulir, tombol Lanjut ke pembayaran terlihat. Keranjang dikosongkan, tidak ada pesanan dibuat.
- Tidak ada tes otomatis untuk kondisi layout (tidak ada tes UI Compose di proyek). Tes 87/0, kompilasi iOS lulus.
- Belum diperbaiki (terlihat di tangkapan yang sama): banner langganan menampilkan tanggal mentah "2027-01-01T09:33:18.059Z"; menunggu keputusan pemilik.
- Lanjutan (commit 7d2899b): permintaan pemilik "pertahankan layout tablet besar, cek tablet mini 7 inci 1024x600, semua halaman". Emulator HP sementara wm size 1024x600 density 160 (1024x600dp), login Pemilik Kopi Sore (PIN), hanya melihat. Beranda, Kasir (berdampingan), Pesanan, Dapur, Inventory, Meja & QR, Website, Laporan, Tagihan, Finance, Pengaturan rapi. Produk & HPP: tombol Hapus terpotong "Ha..." dan judul "HPP bah...". Perbaikan: `DataTable(widths = ...)` opsional (null = weight, 11 pemakai lain tidak berubah); kolom aksi Produk tetap 232dp (dengan Resep) / 156dp; Status 1.8 -> 1.2, HPP 1.3. Bukti: 1024x600 Resep/Edit/Hapus dan "HPP bahan" utuh; 2560x1600 density 320 (sama dengan tablet besar pemilik) Kasir tetap sama dengan tangkapan pemilik dan Produk rapi. Emulator dikembalikan ke 720x1600/320. Tes 87/0, kompilasi iOS lulus.
- Lanjutan (commit 6e4a958): emulator baru `Mini_Tablet_7in_1024x600` (profil "7in WSVGA (Tablet)", 1024x600 density 160, API 35, landscape); pemilik login sendiri. Dicek (hanya melihat): Beranda, Kasir, popup pembayaran (Takeaway 1 item Rp26.000, digulir sampai Konfirmasi order, ditutup Kembali, keranjang dikosongkan), Pesanan, Dapur, Inventory + Riwayat stok, Produk & HPP, Meja & QR, Website, Laporan, Tagihan, Finance + 8 sub-halaman, Pengaturan + 8 tab. Temuan: badge "Setup belum lengkap" terpotong "Setup b..."; perbaikan `Badge(maxLines)` opsional (bawaan 1, 53 pemakai lain tidak berubah), status Produk 2 baris, bobot status 1.5. Penyimpangan: pemasangan ulang APK saat perbaikan menutup aplikasi sehingga keranjang pemilik (1 Butter Croissant, Meja 03, belum dikirim) hilang; tidak ada data server berubah. Tes 87/0, kompilasi iOS lulus.
- Lanjutan (commit 3782d3d): permintaan pemilik "pertahankan layout tablet besar, perkecil card menu dan Order detail untuk tablet kecil". `small = lg && maxWidth < 1200.dp`: katalog 3 kolom, card padding 8, nama 13sp, meta 11, harga 12, tombol + 32dp, gambar 16:10; Order detail 300dp, padding 14, judul 16sp, baris item gambar 36dp, teks 12/11, qty 24dp, tombol bayar 13sp. Bukti di emulator HP (sementara 1024x600/160, 1340x800/213, 2560x1600/320, lalu dikembalikan 720x1600/320): 1024x600 tiga card per baris + baris kedua terlihat, Order detail 2 item Rp50.000; ukuran Tab A9 sama ringkasnya; 2560x1600 tetap sama dengan tangkapan pemilik. Emulator 7 inci pemilik tidak disentuh. Tes 87/0, kompilasi iOS lulus.
- Temuan, belum diperbaiki (menunggu pemilik): keranjang Kasir hilang saat layar diputar (1 item -> 0 item setelah rotasi). Penyebab: `ViewModelScope` memakai `remember` sehingga ViewModel dibuang saat Activity dibuat ulang. Usulan: `android:configChanges` di MainActivity.
- Lanjutan (commit 97e07f5): atas izin pemilik, `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|density|keyboard|keyboardHidden|navigation|uiMode"` di MainActivity. Bukti emulator (1024x600/160, Kopi Sore Pemilik): 1 item di keranjang -> rotasi 90 derajat 1 item (layout potret, Order Detail 1 item Rp22.000) -> rotasi balik 1 item -> density 213 1 item. Keranjang dikosongkan, emulator dikembalikan. Tidak ada tes otomatis (perilaku Activity Android). Tes 87/0.
- Rilis (main 973004f, merge --no-ff, tree sama dengan branch): versi 0.1.1 versionCode 2. `assembleRelease` 14.448.776 byte, `apksigner verify` valid, sertifikat SHA-256 fc998235…096210eea (sama dengan 0.1.0, jadi menimpa APK rilis 0.1.0 tanpa uninstall). Salinan untuk dipasang di perangkat: `~/Downloads/ubykasir-0.1.1.apk`. Perangkat yang masih memakai APK debug wajib uninstall sekali (tanda tangan berbeda). Tes 87/0.

## Diskon Kasir langsung berlaku (2026-12-28, branch fix/pos-diskon)
- Sama dengan web (fix/pos-diskon repo web): `setDiscountInput` langsung mengisi `discountPercent` lewat `applyDiscountInput` (0-100, kosong/negatif/teks = 0); tombol "Diskon %" dihapus dari popup pembayaran; `normalizeDiscountInput` saat kolom kehilangan fokus. Tablet dan HP memakai PosScreen yang sama.
- Tes: `ViewModelTest.posDiscountAppliesWhileTypingAndIsSent` (10 -> potongan Rp2.000 total Rp18.000; 150 -> 100; -5 dan kosong -> 0; 12.5 terkirim di POST /orders lalu reset ke 0).
- Gate: tes 88/0, assembleDebug, kompilasi iOS (simulator, test, arm64) lulus. Belum dicoba di emulator/perangkat (emulator tertutup).
- Menunggu pemilik: merge, rilis APK.

## P-009 Catatan per item di Kasir (2026-12-29, branch feat/catatan-item)
- Spesifikasi `produk/spesifikasi/P-009-catatan-per-item.md` (repo web), disetujui pemilik: produk tanpa modifier tetap satu ketukan; catatan lewat tombol di baris keranjang; struk pelanggan mencetak catatan.
- `PosViewModel.kt`: `cartLineKey()` (produk + modifier + catatan), `setLineNote` (pangkas, maks 120, spasi saja = kosong, gabung bila kunci sama dengan jumlah dijumlah), dialog `openLineNote/saveLineNote/closeLineNote`; ketikan ke-121 ditolak, juga di catatan dialog modifier. Antrean offline sudah membawa `note`.
- `PosScreen.kt`: tombol "+ Catatan"/"Ubah catatan" di tiap baris keranjang (bottom sheet HP dan panel tablet), dialog `LineNoteEditor`. `EscPos.kt`: struk pelanggan mencetak "  Catatan: ..." lewat `printable()` (emoji jadi "?"). KDS tidak diubah: ringkasan item dari server kini memuat catatan.
- Tes: `ViewModelTest.posCartLineNoteEditsClearsAndMerges` (baru), `posOfflineQueuesOrderPrintsLocallyAndSyncsWithSameKey` (+asersi catatan di antrean, body sinkron, struk lokal), `EscPosTest.orderReceiptPrintsItemNoteOnlyUnderNotedItem` (baru).
- Gate: `:shared:testAndroidHostTest` 90/0 (sebelumnya 88), `:androidApp:assembleDebug`, kompilasi iOS simulator/test/arm64 lulus.
- Belum dicek: tampilan dialog catatan di atas bottom sheet di emulator/perangkat. Menunggu pemilik: commit, merge, rilis APK.

## P-012 Detail menu di APK (2026-12-29, branch feat/detail-menu, belum di-commit)
- Cermin halaman web `apps/web/components/staff/menu-detail.tsx` (P-012, keputusan lead 1-5 dipakai). Produk & HPP: hanya sel Produk (nama + kategori, min 48dp) membuka Detail menu, hanya bila Expert (fitur mod) + izin manage_products (koreksi pemilik: bukan seluruh baris); harga, HPP, sakelar kanal, dan tombol Resep/Edit/Hapus tidak membuka.
- Berkas: `ui/products/MenuDetailViewModel.kt` dan `MenuDetailScreen.kt` (baru), `ProductsScreen.kt`/`ProductsViewModel.kt` (detailId, canOpenDetail), `data/PosApi.kt` (endpoint P-012a + yang ada, fetchAllPages), `data/Dtos.kt` (ModifierGroupFull), `core/money/Money.kt` (parseRupiah sama dengan web), `ui/pos/PosScreen.kt` (ChoiceSection/ChoiceMark internal untuk pratinjau), `ui/components/BackHandler.kt` + actual Android/iOS (tombol kembali dengan penjaga isian), `di/AppModule.kt`.
- Keputusan desain: tablet landscape (lebar > tinggi dan >= 840dp) dua kolom dengan pratinjau 360dp; selain itu satu kolom dengan tombol "Lihat tampilan di kasir" (bottom sheet). Teks aturan memakai `groupCaption` yang sudah ada (sama dengan describeModifierGroupRule). 404 dibedakan lewat `ProductLoad(null)`.
- Tes dulu: run pertama gagal kompilasi (248 galat, `Unresolved reference 'MenuDetailViewModel'`). Tes baru di `ViewModelTest`: menuDetailShowsGroupsExtrasUsersAndRuleText, menuDetailGroupCreateSendsWebBodyOnce, menuDetailGroupValidationMatchesSharedSchema, menuDetailServerErrorKeepsFormInput, menuDetailOptionAndAttachBodiesMatchWeb, menuDetailDetachAndReorderRefetchBeforePut, menuDetailGroupMenuActionsAndGroupOrder, menuDetailGatingNotFoundAndLeaveGuard, productCellOpensDetailOnlyForExpertManager. Uji mutasi: detach tanpa refetch membuat tes refetch gagal.
- Gate: `:shared:testAndroidHostTest` 115/0 (ViewModelTest 53), `:androidApp:assembleDebug`, kompilasi iOS simulator/test/arm64 lulus.
- Penyimpangan: minimal > 20 memakai pesan "Minimal tidak boleh lebih besar dari maksimal" (zod web memberi pesan bawaan Inggris). Ketukan sel Produk hanya diuji lewat gating ViewModel (tidak ada tes UI Compose).
- Belum dicek: tampilan di emulator/perangkat (tata letak, pilih-semua harga saat fokus, tombol kembali); API sungguhan. Menunggu pemilik: commit, merge, rilis APK.
- Lanjutan (uji manual Pixel C + tinjauan security, belum di-commit): (1) dua kolom kini halaman tidak digulir, kolom kiri dan "Tampilan di kasir" masing-masing punya gulir sendiri; satu kolom tidak berubah. (2) done() hanya menutup panel yang sama dengan saat simpan dimulai. (3) Lepas dari menu ini memakai anggota grup terbaru dari /modifier-groups di dalam simpan. (4) Grup terbaru tidak ada: berhenti dengan "Grup sudah tidak ada. Muat ulang." tanpa PUT (urut pilihan dan lepas). (5) Harga lama berdesimal di form Ubah: "Harga lama berdesimal; bulatkan ke Rupiah, contoh 1.500" (web tidak punya pesan ini; tambahan APK). Tes baru: menuDetailSaveKeepsPanelOpenedDuringSave, menuDetailDetachUsesLatestMembersAndStopsWhenGroupGone, menuDetailLegacyDecimalPriceShowsClearMessage; ketiganya gagal pada perilaku lama (uji mutasi), lulus sesudah. Gate 118/0 (ViewModelTest 56), assembleDebug dan kompilasi iOS lulus. Gulir terpisah belum dicek ulang di Pixel C.

## Rilis 0.1.2 (versionCode 3), 2026-12-29
- Isi sejak 0.1.1: tipe pesanan Delivery dan ongkir (P-011), tampilan pilihan di kasir, halaman Detail menu (sel Produk membuka Detail menu) dengan perbaikan security rendah.
- `assembleRelease` 14.563.464 byte, sertifikat SHA-256 fc998235…096210eea (sama dengan 0.1.1, jadi memperbarui tanpa uninstall), package com.ubykasir.pos, tidak debuggable. Tes 118/0.
- Salinan untuk dipasang: `~/Downloads/ubykasir-0.1.2.apk`. Server produksi sudah memuat migrasi grup pilihan dan ongkir (deploy web 22.49 WIB).
- Belum diuji: APK rilis ini di perangkat terhadap produksi (login oleh pemilik).

## Rilis 0.1.3 (versionCode 4), 2026-12-31
- Isi sejak 0.1.2: buka ulang aplikasi selalu ke pilih peran saat online (offline tetap seperti dulu); daftar produk, kategori, bahan, meja, staf membaca semua halaman (lebih dari 100 data).
- Belum ada di APK (ada di web): nomor meja manual, layanan yang bisa diubah saat bayar, foto QRIS, impor CSV ganti seluruh menu, login email untuk kasir dan dapur.
- `assembleRelease` 14563464 byte, sertifikat SHA-256 fc998235…096210eea (sama dengan 0.1.2, memperbarui tanpa uninstall), package com.ubykasir.pos, tidak debuggable. Tes 120/0. Berkas: ~/Downloads/ubykasir-0.1.3.apk.

## Produk: filter Aktif/Nonaktif dan hapus permanen (2026-12-31, belum dirilis)
- Mengikuti web: filter Aktif/Nonaktif, tombol Aktifkan, Nonaktifkan (dulu "Hapus"), dan Hapus permanen (popup konfirmasi) lewat `DELETE /products/:id/permanent` (butuh web/API terbaru di production).
- Tes 121/0; dicoba di emulator tablet. Masuk rilis 0.1.4 bersama perubahan lain (belum ada versi baru).

## Rilis 0.1.4 (versionCode 5), 2026-12-31
- Isi sejak 0.1.3: Produk & HPP punya filter Aktif/Nonaktif, tombol Aktifkan, Nonaktifkan (dulu "Hapus"), dan Hapus permanen dengan popup konfirmasi. Hapus permanen butuh API production terbaru (sudah di-deploy 13:35 WIB, main web d8a561f).
- Belum ada di APK (ada di web): nomor meja manual, layanan yang bisa diubah saat bayar, foto QRIS, impor CSV ganti seluruh menu, login email untuk kasir dan dapur.
- `assembleRelease` 14563464 byte, sertifikat SHA-256 fc998235…096210eea (sama dengan 0.1.3, memperbarui tanpa uninstall), package com.ubykasir.pos, tidak debuggable, dex memuat teks fitur baru. Tes 121/0. Berkas: ~/Downloads/ubykasir-0.1.4.apk.

## Rilis 0.1.5 (versionCode 6), 2026-12-31 (branch feat/apk-meja-layanan-qris, belum di-commit)
- Mengikuti web: (1) nomor meja diketik bebas (maks 16, hanya dine-in) menggantikan pilihan meja, order terbuka per nomor meja dicari lewat `GET /orders?tableLabel=`; (2) kolom "Layanan (%)" di dialog bayar (0-100, kosong = tarif toko, hanya POS non-online) dikirim sebagai `serviceRate`; (3) kartu "Foto QRIS" di Pengaturan > Pembayaran dan pajak (pilih/ganti/hapus) dan foto tampil di dialog bayar saat QRIS dipilih.
- Tes baru: posDineInSendsTypedTableLabelAndRejectsBlank, posServiceRateCanBeOverriddenPerOrder, posLoadsQrisPhotoOnlyWhenQrisIsChosen, settingsQrisPhotoUploadDeleteAndSizeLimit; satu tes lama diubah karena perilaku memang berubah (pilih meja jadi ketik nomor). Total 125/0; assembleDebug dan kompilasi iOS lulus.
- Bukti emulator tablet (build lokal ke API lokal): order POS-1039 tersimpan dine-in dengan table_label A12 dan tanpa table_id; layanan 10% dari Rp23.000 tampil Rp2.300, total Rp25.300; foto QRIS tampil di dialog bayar dan di kartu Pengaturan. Temuan: dialog bayar tidak menggambar ulang saat foto tiba (state tidak dikoleksi), diperbaiki dan dicek ulang.
- `assembleRelease` 14579848 byte, sertifikat SHA-256 fc998235…096210eea (sama, memperbarui tanpa uninstall), package com.ubykasir.pos, tidak debuggable, dex memuat teks fitur baru. Berkas: ~/Downloads/ubykasir-0.1.5.apk.
- Penyimpangan: foto QRIS dari APK dikirim JPEG (maks sisi 1024, kualitas 85), web memakai PNG; batas 700.000 karakter dicek sebelum kirim.
- Belum diuji: unggah foto lewat pemilih foto asli di emulator, penggabungan ke order terbuka satu meja (hanya lewat tes), APK rilis terhadap produksi. Menunggu pemilik: commit, merge, pasang APK. Di luar APK: impor CSV ganti seluruh menu dan login email staf tetap di web.

## Rilis 0.1.6 (versionCode 7), 2027-01-01 (branch feat/apk-kelola-kategori, belum di-commit)
- Mengikuti web P-013 tahap B: Produk & HPP punya tombol "Kelola kategori" (izin manage_products) dengan daftar kategori (naik/turun satu panggilan `PUT /categories/order`, ganti nama, hapus kategori kosong dengan konfirmasi; kategori berisi menu memunculkan dialog rincian aktif/nonaktif tanpa panggilan DELETE, "Lihat menunya"; 409 server menampilkan dialog yang sama), baris chip kategori bersama filter Aktif/Nonaktif (chip kosong disembunyikan kecuali terpilih), kolom "Urutan tampil" dihapus, dan chip kasir yang hilang kembali ke All.
- Tes baru 6 di `ViewModelTest` (urutan + gagal + coba lagi, validasi ganti nama, hapus kosong/berisi, 409 server, filter kategori, chip kasir hilang); satu asersi lama diubah (body kategori baru kini hanya `name`, keputusan pemilik). Total 131/0; assembleDebug dan kompilasi iOS lulus.
- Bukti emulator tablet (build lokal ke API lokal yang sudah punya Tahap A): tombol dan modal Kelola kategori tampil, Coffee turun satu tempat dan daftar dinomori ulang, hapus "MENU MIE" (2 menu) memunculkan "Masih ada 2 menu di kategori ini, semuanya aktif." dengan Mengerti / Lihat menunya, chip "Semua 86" + per kategori tampil di daftar produk.
- Penyimpangan: rincian aktif/nonaktif dihitung dari daftar produk yang sudah dimuat; tombol naik/turun memakai panah teks; modal kategori menggulir bersama tombol Selesai di ujung daftar. Layar ponsel (chip satu baris geser) belum dicoba, hanya tablet.
- Butuh API production terbaru (Tahap A P-013 ter-deploy) agar urutan/hapus/ganti nama berfungsi; tanpa itu `PUT /categories/order` akan gagal. Menunggu pemilik: commit/merge, deploy web+API dulu, baru pasang APK.
- Uji emulator tablet (Pixel Tablet) dan hp (Pixel 6, 720x1600) terhadap API lokal (build uji sementara, tidak di-commit): tablet: Kelola kategori, urutan (`PUT /categories/order` tercatat di log API), dialog "belum bisa dihapus" + "Lihat menunya", filter chip; hp: chip satu baris geser, pilih MINUMAN (menu MINUMAN tampil, chip menyala), modal Kelola kategori, dialog hapus kategori kosong (Batal). Tidak dijalankan: hapus sungguhan, ganti nama, kasir di hp.
- Bug ditemukan saat uji: sorotan chip kategori tidak pindah dari "Semua" walau daftar terfilter (`CategoryChips` tidak mengamati state; Compose melewatinya). Diperbaiki dengan membaca state di dalam `CategoryChips`; terbukti di tablet dan hp. Tes ViewModel tidak bisa menangkapnya (hanya memeriksa state). Gate: 131 tes 0 gagal, assembleDebug lulus.

## Logo di struk cetak (2027-01-01, branch feat/struk-logo, belum di-merge)
- Laporan pemilik: struk dari printer thermal tidak memuat logo. Penyebab: cetak ESC/POS APK hanya teks; logo sengaja belum dicetak (penyimpangan di tahap cetak: "logo toko tidak dicetak, shortcut di EscPos.kt"). Toggle "Tampilkan logo" hanya memengaruhi pratinjau dan struk web.
- Perubahan: `print/Logo.kt` mengubah gambar toko menjadi raster `GS v 0` (rata tengah, muat 384 titik x 160 titik, transparan = putih, dithering Floyd-Steinberg), dicetak tepat setelah reset bila `Tampilkan logo` aktif dan toko punya logo. Dipakai di cetak otomatis kasir dan tombol Cetak di modal Struk Pesanan. Unduh atau decode gagal: struk tetap tercetak tanpa logo. Tanpa paket baru, tanpa perubahan API.
- Tes: LogoEscPosTest 7 (bit hitam/putih, transparan = putih, kecilkan ke lebar kertas, batas tinggi, input salah, logo tepat setelah reset, hanya diunduh bila aktif dan ada, gagal unduh tidak mematikan struk). Total 140, 0 gagal; assembleDebug dan kompilasi iOS lulus.
- Bukti emulator (Pixel 6): logo bawaan aplikasi (PNG 21219 byte) diproses di Android menjadi raster 6575 byte (328x160 titik, 41 byte/baris); gambar hasil render ulang terbaca jelas. Hook uji sementara sudah dihapus.
- Belum dicoba: printer thermal sungguhan (kepadatan bitmap, kecepatan, apakah printer menerima `GS v 0`), dan logo toko asli dari server. Untuk kertas 80 mm lebar tetap 384 titik (tengah), seperti teks yang tetap 32 kolom.
- Menunggu pemilik: coba cetak di printer, lalu merge dan rilis APK berikutnya.
- Perbaikan (laporan pemilik): di modal Kelola kategori, kategori yang ditambah/dihapus baru tampil setelah modal dibuka ulang. Penyebab: daftar baris dihitung di badan luar komposabel tanpa membaca state yang diamati, jadi tidak digambar ulang saat daftar kategori dari server berubah (server dan data sudah benar; terbukti lewat log API dan DB). Diperbaiki dengan `remember(categoriesState.data, state.order)`. Bukti emulator tablet: tambah "UjiBaru" dan hapus tampil langsung; tambah "UjiDua" tampil langsung; hapus kembali langsung hilang. Belum dicoba di hp; kodenya sama.
- Chip Kasir mengikuti urutan Kelola kategori (`sortOrder` dari API, utama dan tambahan; sama rata: urutan kemunculan). Tes `posChipForExtraCategory...` diperluas (Favorite -1, Steak 2, Kopi 5 menjadi All, Favorite, Steak, Kopi). Gate: 140 tes 0 gagal, assembleDebug dan iOS lulus. Butuh API dengan `sortOrder` di data menu; API lama: semua 0, jadi urutan kemunculan seperti sebelumnya. Belum dilihat di layar.

## Rilis 0.1.6 (main abcfaee, 2027-01-01)
- Isi: kelola kategori (urut, ganti nama, hapus), kategori tambahan per menu (Favorite), logo di struk cetak, chip Kasir/Produk menyorot dan berurutan mengikuti Kelola kategori, daftar modal langsung berubah setelah tambah/hapus.
- `assembleRelease` 14.596.232 byte, `apksigner verify` valid, sertifikat SHA-256 fc998235…096210eea (sama dengan 0.1.5, memperbarui tanpa uninstall), package com.ubykasir.pos, versionCode 7, tidak debuggable. Tes 140/0.
- Pemeriksaan isi: dex memuat teks fitur baru ("Masuk juga ke kategori"); patch uji lokal (`http://10.0.2.2:4000`) tidak ada; `X-Forwarded-Host` hanya konstanta Ktor. Berkas: ~/Downloads/ubykasir-0.1.6.apk.
- API produksi sudah memuat migrasi `product_categories` dan `sortOrder` pada data menu (deploy 2027-01-01 fd847c9 dan ac09502).
- Belum teruji: cetak logo di printer termal sungguhan; APK rilis ini belum dipasang di perangkat.
- Menunggu pemilik: pasang dan bagikan APK (tidak saya unggah ke mana pun), uji cetak logo.
