# DECISIONS — CampuSmart

Format:
```
## <YYYY-MM-DD> <ID task> <judul singkat>
Konteks: ...
Keputusan: ...
Alasan: ...
```

## 2026-12-11 KIT Android native + Laravel API
Konteks: app harus bisa alarm walau ditutup, login Google, hosting Docker/Laragon.
Keputusan: Android native Kotlin/Compose untuk app; Laravel 13 + MariaDB sebagai API.
Alasan: alarm paling andal di native; Laravel paling mudah di Laragon dan konvensinya kuat untuk model AI.

## 2026-12-11 KIT Tanpa Hilt
Keputusan: DI manual lewat AppContainer.
Alasan: mengurangi error konfigurasi KSP/Hilt saat dikerjakan model gratis.

## 2026-12-11 KIT Estimasi pakai median
Keputusan: median 5 data terakhir, akurat setelah 3 data, dibulatkan ke atas.
Alasan: median tahan terhadap satu pagi yang ekstrem; pembulatan ke atas lebih aman.

## 2026-12-11 A0-01 Versi Android
Konteks: mesin build terbatas (RAM 3.8 GB) dan harus stabil dengan JDK 21.
Keputusan: AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, Compose BOM 2024.12.01, Room 2.6.1, KSP 2.0.21-1.0.28, Retrofit 2.11.0, compileSdk/targetSdk 35, minSdk 26.
Alasan: kombinasi ini kompatibel dengan JDK 21 dan Android SDK 35 yang tersedia; tidak menambah toolchain baru.

## 2026-12-11 D0-02 Backend jalan dari volume mount
Konteks: agent harus mengubah kode backend tanpa rebuild image terus-menerus.
Keputusan: service `app` me-mount `./backend:/var/www/html` dan berjalan sebagai user `1000:1000`; entrypoint hanya menjalankan `config:cache`/`route:cache` bila `APP_ENV` bukan `local`/`testing`.
Alasan: perubahan langsung terlihat, image produksi tetap meng-cache konfigurasi; cache tidak mengotori repo saat development.

## 2026-12-11 A0-03 Plus Jakarta Sans variable font
Konteks: Google Fonts hanya menyediakan Plus Jakarta Sans sebagai variable font, sementara Compose butuh file per berat.
Keputusan: satu file variable TTF + alias XML `plus_jakarta_sans_{regular,medium,semibold,bold,extrabold}.ttf` memakai `fontVariationSettings`.
Alasan: tetap offline, nama resource sesuai DESIGN, dan tidak menambah dependency downloadable fonts.

## 2026-12-11 A2-01 Room versi 1 destruktif
Konteks: v1 belum punya riwayat migrasi dan cache bisa dibangun ulang dari `GET /api/bootstrap`.
Keputusan: `fallbackToDestructiveMigration()` pada Room; data sumber kebenaran tetap backend.
Alasan: menghindari migrasi manual yang belum dibutuhkan; antrean trial PENDING tetap dikirim sebelum bootstrap menimpa cache.

## 2026-12-11 A8-01 Keystore rilis di luar repo
Konteks: APK release harus bertanda tangan tetapi rahasia tidak boleh masuk git.
Keputusan: keystore di `/home/pikat/.campusmart/campusmart-release.jks`, path/password dibaca dari `android/keystore.properties` yang gitignored; build tetap jalan tanpa file itu (unsigned).
Alasan: memenuhi aturan "jangan commit rahasia" tanpa memblokir build di mesin lain.

## 2026-12-13 V2-UNI-01 Reader XLSX/CSV native PHP, dataset mentah di luar git, dan SQLite force di PHPUnit
Konteks: V2-UNI-01 membutuhkan import dataset resmi Kemdiktisaintek (`perguruan-tinggi.xlsx` 4.303 baris, `perguruan-tinggi-terakreditasi.xlsx` 3.568 baris) tanpa menambah dependency berat serta menjaga MariaDB dev tidak tertimpa saat test dijalankan di Docker.
Keputusan: (1) Parser XLSX/CSV ditulis memakai ekstensi bawaan PHP (`ZipArchive` + `SimpleXML` + `fgetcsv`) tanpa package Composer baru; (2) file mentah `backend/database/seeders/data/*.xlsx` ditambahkan ke `.gitignore` agar tidak masuk git; (3) `DB_CONNECTION=sqlite` dan `DB_DATABASE=:memory:` (beserta `APP_ENV`, `CACHE_STORE`, `SESSION_DRIVER`) di `backend/phpunit.xml` diberi `<server ... force="true"/>` dan `<env ... force="true"/>` agar variabel `$_SERVER` dari container Docker tidak menimpa konfigurasi test SQLite.
Alasan: menjaga stack tetap ringan sesuai AGENTS.md §4, mematuhi kebijakan data `V2_DATA_SOURCES.md §3.10`, dan mencegah `RefreshDatabase` menghapus data katalog di MariaDB saat menjalankan PHPUnit di container.

## 2026-12-13 V2-MAP-01 MapLibre Native Android 11.13.5 + OpenFreeMap + Photon + LocationManager native
Konteks: V2 membutuhkan map picker interaktif, pencarian/reverse geocoding, dan "Gunakan lokasi saat ini" tanpa tagihan/billing Google Maps Platform.
Keputusan: menambahkan `org.maplibre.gl:android-sdk:11.13.5` (open-source), konfigurasi style terpusat `LocationConfig.MAP_STYLE_URL` (`https://tiles.openfreemap.org/styles/liberty`), abstraksi `GeocodingProvider` + `PhotonGeocodingProvider`, serta `DeviceLocationHelper` berbasis Android `LocationManager` (`ACCESS_COARSE_LOCATION` just-in-time) tanpa Play Services Location. Untuk unit test JVM ditambahkan `okhttp-mockwebserver`, `kotlinx-coroutines-test`, dan `sqlite-jdbc`.
Alasan: nol biaya billing, mudah mengganti provider tile/geocoder (self-host), tetap ramah privasi (tanpa background location & tanpa logging alamat), dan bisa diuji penuh di JVM tanpa panggilan jaringan live.

## 2026-12-13 V2-MAP-02 Room non-destructive MIGRATION_1_2 & fix 204 No Content di safeApiCall
Konteks: V2 menambah kolom koordinat/universitas di Room dan tabel cache habits; selain itu uji regresi menemukan `safeApiCall()` menolak response HTTP 204 karena `response.body() == null`.
Keputusan: menaikkan `CsDatabase` ke versi 2 (`exportSchema = true`), menghapus `fallbackToDestructiveMigration()`, menambahkan `MIGRATION_1_2` non-destruktif (diuji lewat `RoomMigrationTest`), dan memperbaiki `safeApiCall()` agar HTTP `204/205` mengembalikan `ApiResult.Success(Unit)`.
Alasan: data user yang sudah terpasang di HP tidak hilang saat update aplikasi, serta seluruh endpoint `204` (hapus kelas, skip alarm besok, check habit, hapus akun) kini benar-benar menyinkronkan Room dan menjadwalkan ulang alarm.

## 2026-12-13 V2-ROUTE-02/03/07 Valhalla self-hosted (motor_scooter), LocationManager quality gates, dan Room MIGRATION_2_3
Konteks: V2 Route membutuhkan routing motor/mobil/sepeda/jalan kaki gratis tanpa Google Directions API, GPS presisi dengan gerbang akurasi, navigasi turn-by-turn, dan cache estimasi rute untuk alarm pada VM berkapasitas `3,8 GiB` RAM + `2 GiB` swap.
Keputusan: memakai **Valhalla** (`ghcr.io/gis-ops/docker-valhalla/valhalla:3.5.1`) dengan profil `motor_scooter` untuk `motorcycle` (tanpa fallback diam-diam ke `auto`) di belakang gateway privat Laravel (`POST /api/routes/plan`), memakai ekstrak resmi **Jawa Barat** (`https://download.openstreetmap.fr/extracts/asia/indonesia/west_java-latest.osm.pbf`, ~331 MB, `build_admins: "False"`, dapat di-override via `VALHALLA_TILE_URLS`) pada `compose.valhalla.yaml`; memakai platform Android `LocationManager` dengan izin foreground `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` just-in-time dan gerbang kualitas `LocationQualityEvaluator`; serta menaikkan Room `CsDatabase` ke versi 3 lewat `MIGRATION_2_3` non-destruktif (`settings.routeHistoryOptIn` dan `route_estimates`), menjaga `route_trips` terpisah dari `duration_trials`.
Alasan: nol biaya billing pihak ketiga, privasi terjaga (tanpa background location & tanpa jejak GPS mentah), dan ekstrak Jawa Barat memungkinkan Valhalla berjalan live secara stabil di host `3,8 GiB` RAM (`73` tile, `1,51 juta` node, `3,66 juta` directed edge, sisa disk `13 GB`).

## 2026-12-14 WEB-RUST-001 / AND-PERF / AUTH-EMAIL — Laravel Rust Web BFF (Vue 3 + Inertia), Auth Email/Password, dan Optimasi Android
Konteks:
1. Pengguna menyetujui penambahan platform **Web** dengan *feature parity* penuh terhadap Android pada domain terpadu `https://campusmart.reezakim.my.id`, sekaligus menambahkan autentikasi **Email + Password** (register & login) berdampingan dengan Google Sign-In agar akses tidak bergantung pada satu penyedia login saja.
2. Pengguna melaporkan aplikasi Android terasa berat pada **Infinix Note 12 2023** (Helio G99, 60 Hz); audit statis menemukan `SessionStore.runBlocking` pada startup, `HomeViewModel` recompute berulang di Main, lifecycle MapLibre, dan idle ticker `TrialViewModel`.

Opsi yang dipertimbangkan:
- Menulis ulang API bisnis di Rust vs menjadikan Laravel Rust sebagai Web + BFF yang memanggil Laravel PHP 13 API canonical.
- Menyimpan token Sanctum di browser (`localStorage`) vs menyimpannya hanya di server-side session persisten Rust dengan cookie `HttpOnly`.

Keputusan:
1. **Laravel Rust (`laravel-rust` 0.3.0, Rust 1.99+/1.100.1) di `web-rust/`** sebagai Web Server + BFF dengan **Inertia + Vue 3 + TypeScript + Tailwind CSS + MapLibre GL JS**. Laravel PHP 13 + MariaDB 11.4 tetap satu-satunya **canonical owner** data bisnis; Rust dilarang melakukan CRUD langsung ke tabel domain atau menduplikasi tabel bisnis.
2. **Keamanan Session & Auth:** Sanctum bearer token disimpan hanya di server-side persistent session store terisolasi milik `web-rust` (`database-sqlite` khusus infra web, terpisah dari migrasi PHP MariaDB); browser hanya menerima opaque `HttpOnly` cookie + proteksi CSRF.
3. **Auth Email/Password:** menambahkan kolom nullable `users.password` (dan membuat `users.google_sub` nullable via migrasi reversible) serta endpoint `POST /api/auth/register` dan `POST /api/auth/login` (`throttle:10,1`) di Laravel PHP, dipakai bersama oleh Android dan Web Rust.
4. **Batas Kemampuan Browser:** website menyajikan Alarm Planner + notifikasi browser *best-effort* serta navigasi aktif selama tab terbuka; Android tetap satu-satunya platform untuk exact alarm (`AlarmManager.setAlarmClock`) dan foreground location service persisten.
5. **Optimasi Performa Android (`AND-PERF-01..07`):** menghilangkan `runBlocking` pada `SessionStore`, menggabung stream + kalkulasi off-main (`Dispatchers.Default`) di `HomeViewModel`, hardening lifecycle MapLibre, menghentikan idle ticker `TrialViewModel`, dan menambah stable list keys di Compose.

Konsekuensi & Rollback:
- Framework `laravel-rust` masih beta (`0.3.0`), sehingga `Cargo.lock` dan `package-lock.json` dikunci dan di-commit.
- Rollback aman: `web-rust/` terisolasi dalam folder & container Docker terpisah tanpa mengubah/menghapus `backend/`, `android/`, atau skema MariaDB existing; Nginx dapat langsung mengembalikan routing ke PHP-only kapan saja.
