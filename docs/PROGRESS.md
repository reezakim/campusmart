# PROGRESS — CampuSmart

Centang task setelah AC terbukti. Tulis 1 baris catatan di bawahnya.

## Blocker

- Login Google end-to-end belum bisa diuji: `GOOGLE_WEB_CLIENT_ID` masih kosong dan belum ada Android Client (SHA-1) di Google Cloud. Backend diuji dengan `GoogleTokenVerifier` mock.
- Uji di HP fisik belum dilakukan (mesin build tidak punya emulator/HP). Semua verifikasi Android di bawah adalah build, unit test, dan lint.

## Task

### S0 — Fondasi
- [x] D0-01 Struktur repo
  - `.gitignore` memuat `.env`, `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, `google-services.json`, folder build.
- [x] B0-01 Proyek Laravel
  - Laravel 13.46 + Sanctum API; `lang/id/validation.php`; `GET /up` 200.
- [x] B0-02 Konfigurasi MariaDB
  - Dev MariaDB 11.4 di Docker; test PHPUnit memakai SQLite `:memory:`.
- [x] D0-02 Docker Compose backend
  - `docker compose up -d --build` jalan; nginx di `:8000`; migrasi sukses ke MariaDB.
- [x] B0-03 Skema database
  - Semua tabel sesuai ARCHITECTURE §2; `migrate:fresh` sukses di MariaDB dan SQLite.
- [x] B0-04 Model & relasi
  - 9 model + factory; `UserRelationsTest` lulus.
- [x] A0-01 Proyek Android
  - AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, Compose BOM 2024.12.01, minSdk 26/target 35; `assembleDebug` sukses.
- [x] A0-02 BuildConfig & network security
  - `API_BASE_URL`/`GOOGLE_WEB_CLIENT_ID` dari `local.properties`; release memakai `campusmart.releaseApiUrl`; cleartext hanya debug.
- [x] A0-03 Design system
  - `CsColors`, `CsType`, `CsShape`, `CsSpacing`, `CsTheme`; Plus Jakarta Sans 400–800 sebagai font resource.
- [x] A0-04 Komponen dasar
  - Semua komponen `Cs*` + Preview; tidak ada hex langsung di luar `Color.kt`.
- [x] A0-05 Kerangka app
  - `AppContainer`, `ApiResult`, `AuthInterceptor`, Room 9 entity, DataStore sesi, NavHost + 4 tab.

### S1 — Login Google
- [ ] D1-01 Google Cloud setup (manual oleh manusia, agent hanya menulis panduan)
  - Panduan ada di `docs/DEPLOY.md §4`. Nilai Web Client ID & Android SHA-1 belum diisi.
- [x] B1-01 GoogleTokenVerifier
  - `firebase/php-jwt` + JWKS cache; `GoogleTokenVerifierTest` lulus.
- [x] B1-02 `POST /api/auth/google`
  - User baru + data bawaan, login kedua tidak duplikat, domain ditolak 403, token invalid 401.
- [x] B1-03 `GET /api/me`, `POST /api/auth/logout`
  - `MeTest` lulus termasuk token lama 401 setelah logout.
- [x] A1-01 AuthRepository + Credential Manager
  - `GetSignInWithGoogleOption`, tangani cancel/no credential/network.
- [x] A1-02 LoginScreen
  - 3 Preview state; build lolos. Uji di HP belum.
- [x] A1-03 Start routing & logout
  - `MainActivity` memilih route dari token + onboarding step; tombol Keluar ada di tab Saya.

### S2 — Onboarding profil & alamat
- [x] B2-01 `PATCH /api/me` + `PATCH /api/me/onboarding`
  - Validasi Indonesia, timezone enum, aturan maju satu langkah, `done` butuh kelas.
- [x] B2-02 Places `GET` + `PUT /api/places/{kind}`
  - Upsert idempotent, kind salah 404, isolasi antar user.
- [x] B2-03 `GET /api/bootstrap`
  - Struktur JSON sesuai API.md; Feature test lulus.
- [x] A2-01 Room entities & BootstrapRepository
  - Bootstrap mengganti isi Room dalam satu transaksi; `MappersTest` lulus.
- [x] A2-02 Onboarding host + langkah 1 "Kenalan"
  - `CsStepProgress`, simpan profil + `PATCH onboarding`.
- [x] A2-03 Langkah 2 "Alamat"
  - Validasi minimal 5 karakter sebelum kirim.

### S3 — Jadwal kuliah
- [x] B3-01 CRUD class sessions + deteksi bentrok
  - SKS → jam selesai, bentrok menghasilkan `warnings`, akses user lain 404.
- [x] A3-01 ScheduleRepository + ScheduleScreen
  - Strip 7 hari, hari kosong redup, kelas pertama dibingkai.
- [x] A3-02 ClassEditSheet (tambah/edit/hapus)
  - Bottom sheet + konfirmasi hapus; data Room ikut berubah.
- [x] A3-03 Onboarding langkah 3
  - Memakai ulang daftar + sheet; lanjut butuh minimal 1 kelas.

### S4 — Rutinitas, perjalanan, mesin waktu
- [x] B4-01 Routine activities API
  - Mode/menit, maksimal 6 aktivitas, bawaan tidak bisa dihapus.
- [x] B4-02 Commute options API + settings API
  - Tepat 1 primary; batas settings divalidasi.
- [x] A4-01 Domain model + Estimator (TDD)
  - `EstimatorTest` lulus semua kasus tabel.
- [x] A4-02 PlanCalculator (TDD)
  - `PlanCalculatorTest` lulus termasuk lewat tengah malam dan skip date.
- [x] A4-03 RoutineScreen
  - Aktivitas, perjalanan, buffer; riwayat uji per subjek.
- [x] A4-04 Onboarding langkah 4 & 5
  - Memakai ulang komponen rutinitas dan perjalanan.
- [x] A4-05 `CsSkyPlan` + HomeScreen versi 1
  - 5 pita langit, penanda sekarang, preview hari normal/kosong.
- [x] A4-06 Onboarding langkah 6 "Rencana pagimu"
  - Rencana + insight + tombol "Aktifkan alarm".

### S5 — Mode Uji
- [x] B5-01 Trials API (batch idempotent)
  - Batch 3 → saved 3, ulang → duplicates, durasi 30 detik discarded, subjek asing rejected.
- [x] A5-01 Timer engine
  - `started_at` di Room; notifikasi chronometer + aksi Selesai.
- [x] A5-02 TrialSyncWorker
  - Unique work `trial-sync`, network constraint, tandai SYNCED/hapus rejected.
- [x] A5-03 MorningTrialScreen
  - Stopwatch 84sp, antrean mode Uji, konfirmasi > 2× estimasi.
- [x] A5-04 CommuteTrialScreen + tombol "Saya berangkat"
  - Uji moda utama; estimasi perjalanan ikut berubah.
- [x] A5-05 TrialHistorySheet
  - 20 uji terakhir, buang/hapus, estimasi dihitung ulang.

### S6 — Alarm
- [x] A6-01 Izin & channel
  - Channel `alarm`/`reminder`/`trial`; cek notifikasi, exact alarm, full-screen intent; banner di Beranda.
- [x] A6-02 AlarmScheduler
  - Hitung dari Room → `PlanCalculator` → `AlarmPlanner`; pasang maksimal satu per tipe; fallback `setAndAllowWhileIdle`.
- [x] A6-03 AlarmReceiver + AlarmActivity
  - Full-screen intent, suara alarm + getar, Matikan/Tunda 5 menit, auto-stop 5 menit. Tombol debug 1 menit ada.
- [x] A6-04 BootReceiver & perubahan waktu
  - BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED, izin exact alarm berubah.
- [x] A6-05 Skip date ("Lewati alarm besok")
  - Backend `SkipDateController` + toggle Beranda; reschedule dipanggil.
- [x] A6-06 AlarmHelpScreen
  - Panduan Xiaomi/Oppo-Realme-Vivo/Samsung/Huawei + buka pengaturan baterai.

### S7 — Insight, pengaturan, akun
- [x] A7-01 InsightEngine (TDD)
  - `InsightEngineTest` lulus: prioritas, urutan, maksimal 3.
- [x] A7-02 Home final
  - Banner izin/offline, chip akurasi, 2 tombol, insight, empty state.
- [x] A7-03 Saya / Pengaturan
  - Edit profil, alamat, zona waktu, buffer, toggle alarm, Keluar.
- [x] B7-01 + A7-04 Hapus akun
  - Backend: `confirm` salah 422, benar menghapus semua tabel; Android dialog ketik HAPUS.
- [x] B7-02 Halaman publik `/privacy` & `/delete-account`
  - Blade Bahasa Indonesia tanpa login.

### S8 — Rilis
- [x] D8-01 Hardening backend
  - Image `APP_ENV=production`/`APP_DEBUG=false`, entrypoint `config:cache` + `route:cache` untuk non-local, rate limit aktif, test log tidak memuat `id_token`.
- [x] D8-02 Backup DB
  - `scripts/backup.sh` (mariadb-dump via docker compose, gzip, simpan 7 hari).
- [x] A8-01 Signing & build release
  - `assembleRelease` menghasilkan `app-release.apk` bertanda tangan; R8 + shrinkResources aktif; SHA-1 release `538f9b5f10b4b18b6162ac157397955bff5666e4`. Login Google di APK release belum diuji karena Client ID kosong.
- [ ] D8-03 (opsional) GitHub Actions build APK
- [ ] A8-02 Uji akhir
  - Butuh ≥2 HP fisik (salah satunya Android 14+); belum tersedia di mesin ini.

### V2 — Katalog Universitas & Lokasi
- [x] V2-UNI-01 Audit dan siapkan katalog universitas resmi
  - Audit 2 XLSX resmi Kemdiktisaintek (`perguruan-tinggi.xlsx` 4.303 baris + `perguruan-tinggi-terakreditasi.xlsx` 3.568 baris); migrasi `universities` & `university_campuses`, model/factory, `SpreadsheetReader` (XLSX/CSV native PHP tanpa dependency baru), `UniversityCatalogImporter`, command `php artisan catalog:import-universities` (`--dry-run`, `--accreditation`), 10 Feature tests lulus, import live ke MariaDB idempotent (4.303 PT, 3.568 terakreditasi, 0 kampus fiktif).
- [x] V2-UNI-02 University search API
  - `GET /api/universities` (paginated SQL search, normalisasi sama dengan importer, ranking deterministik exact NPSN → exact/prefix/partial nama → wilayah, filter `province`/`type`, `per_page` 1..50), `GET /api/universities/{university}`, `GET /api/universities/{university}/campuses` di bawah `auth:sanctum` + `throttle:120,1`; `UniversitySearchApiTest` (10 test) lulus; MariaDB utuh (4.303 PT, 3.568 terakreditasi, 0 kampus).
- [x] V2-UNI-03 Link profile ke katalog & Android search picker
  - `profiles.university_id` FK reversible + nama kanonik server-side; `UniversityRepository` + `UniversityPickerField` (autocomplete nama/NPSN, debounce, pagination, loading/empty/error, fallback manual) di Onboarding & Settings.
- [x] V2-MAP-01 MapLibre & OpenFreeMap map surface
  - MapLibre Native Android 11.13.5, `LocationConfig.MAP_STYLE_URL` terpusat (`https://tiles.openfreemap.org/styles/liberty`), atribusi OSM/OpenFreeMap permanen, lifecycle-safe `MapLocationPickerDialog`, fallback manual bila peta gagal.
- [x] V2-MAP-02 Persist koordinat places end-to-end
  - Backend `places` + `coordinate_source`/`university_id`/`university_campus_id` (validasi pasangan lat/lng, anti koordinat palsu); Room v2 non-destructive `MIGRATION_1_2` + `RoomMigrationTest`; picker lokasi dipakai ulang di Onboarding & Settings + `ACCESS_COARSE_LOCATION` just-in-time.
- [x] V2-GEO-01 Adapter geocoding opsional Photon
  - Interface `GeocodingProvider` + `PhotonGeocodingProvider` (explicit search & reverse, cache memori, throttle ≥1,1 dtk, tanpa log alamat, fallback manual); diuji dengan `MockWebServer` (`PhotonGeocodingProviderTest`).
- [x] V2-TIME-01 Perbaikan Alarm Skip Besok, Hapus Kelas & Format Jam M3 TimePicker
  - Fix `HomeViewModel.toggleSkipTomorrow()` (`plusDays(1)` sesuai timezone user) & timezone backend `SkipDateController`/`BootstrapController`; fix bug `safeApiCall()` 204 No Content; dialog hapus kelas menunggu konfirmasi server; `ClockFormatter` 24h/12h/sistem + Material 3 `TimePicker`.
- [x] V2-HABIT-01 Morning Habit Tracker & Wake-up Feedback
  - Tabel `morning_habits`, `morning_habit_logs`, `wakeup_feedbacks` & API terpisah dari `routine_activities`/`PlanCalculator`; UI checklist, streak, statistik 7 hari, dan Wake-up Feedback di `RoutineScreen` & ringkasan `HomeScreen`.
- [x] V2-QA-01 Integration QA & dokumentasi
  - Backend: 82 passed (502 assertions) + Pint 118 files PASS + MariaDB utuh (4.303 PT, 3.568 terakreditasi, 0 kampus fiktif); Android: 47 unit tests passed (0 failures) + `assembleDebug` + `lintDebug` lulus; dokumentasi diperbarui.

## Verifikasi terakhir

- Backend: `php artisan test` → 82 passed (502 assertions, SQLite `:memory:`); `pint --test` → 118 files PASS; MariaDB `universities` = 4.303 (3.568 berakreditasi, 0 `university_campuses` fiktif).
- Android: `testDebugUnitTest` → 47 passed (0 failures: Room migration, Photon mock, UniversityRepository, TimeFormat/Wakeup, ScheduleDeletion 204 regression, AlarmPlanner, Mappers, Estimator, InsightEngine, PlanCalculator); `assembleDebug` sukses (`app-debug.apk`); `lintDebug` sukses (0 error).
