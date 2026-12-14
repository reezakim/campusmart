# SPRINT PLAN — CampuSmart (v1 & v2)

Cara pakai: kerjakan **satu task per sesi**, berurutan. Setiap task punya **File**, **Langkah**, **AC** (acceptance criteria) dan **Cek** (perintah verifikasi). Commit: `<type>(<scope>): <ID> <ringkasan>`.

Prefix: **B** = backend (Laravel), **A** = Android, **D** = DevOps.

| Sprint | Tujuan | Bisa dicoba |
|---|---|---|
| S0 | Fondasi repo, backend + DB jalan, app kosong ber-tema | `curl /up` OK; app terbuka dengan tema Langit Subuh |
| S1 | Login Google end-to-end | Login di HP, nama muncul, logout |
| S2 | Onboarding profil & alamat | Isi langkah 1–2, tutup app, lanjut lagi di langkah 3 |
| S3 | Jadwal kuliah | Tambah/edit/hapus kelas, peringatan bentrok |
| S4 | Rutinitas, perjalanan, mesin waktu | Rencana pagi muncul di onboarding langkah 6 & Beranda |
| S5 | Mode Uji | Ukur mandi 3×, estimasi jadi "Akurat" |
| S6 | Alarm | Alarm bunyi saat app ditutup & setelah restart |
| S7 | Insight, pengaturan, hapus akun | Beranda lengkap |
| S8 | Rilis | APK release bertanda tangan + backend di Docker/Laragon |
| V2 | Katalog Universitas, Peta Gratis & Habit Tracker | Autocomplete 4.303 PT, pin peta MapLibre/Photon, Material 3 TimePicker, Habit Tracker |
| V2 Route | Rute, Navigasi Visual & ETA Pribadi | Valhalla privat (`motor_scooter`), polyline6 MapLibre, turn-by-turn nav, ETA alarm |

---

## S0 — Fondasi

### D0-01 Struktur repo
- **File:** `.gitignore`, `README.md`, `docs/PROGRESS.md`, `docs/DECISIONS.md`
- **Langkah:** buat folder `backend/`, `android/`, `docker/`. `.gitignore` berisi minimal: `.env`, `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, `google-services.json`, `/backend/vendor/`, `/backend/node_modules/`, `/android/.gradle/`, `/android/build/`, `/android/app/build/`, `.idea/`.
- **AC:** `git status` tidak menampilkan file rahasia. `docs/PROGRESS.md` dan `docs/DECISIONS.md` sudah disediakan kit: jangan ditulis ulang, cukup dicentang/ditambah.
- **Cek:** `cat .gitignore | grep -c keystore` ≥ 1.

### B0-01 Proyek Laravel
- **File:** `backend/*`
- **Langkah:** `composer create-project laravel/laravel backend` (versi 13). `php artisan install:api` (memasang Sanctum + `routes/api.php`). Set `APP_LOCALE=id`, `APP_TIMEZONE=UTC`. Buat `lang/id/validation.php` (salin dari paket `laravel-lang` atau tulis manual untuk aturan yang dipakai: required, string, max, min, integer, between, in, date_format, after, unique, uuid, boolean).
- **AC:** `php artisan test` lulus (test bawaan). `GET /up` 200.
- **Cek:** `cd backend && php artisan test`

### B0-02 Konfigurasi MariaDB
- **File:** `backend/.env.example`, `backend/config/database.php` (jangan ubah kecuali perlu)
- **Langkah:** `.env.example`: `DB_CONNECTION=mariadb`, `DB_HOST=127.0.0.1`, `DB_PORT=3306`, `DB_DATABASE=campusmart`, `DB_USERNAME=campusmart`, `DB_PASSWORD=`; tambah `GOOGLE_WEB_CLIENT_ID=`, `ALLOWED_EMAIL_DOMAINS=`. `phpunit.xml`: `DB_CONNECTION=sqlite`, `DB_DATABASE=:memory:`.
- **AC:** test memakai SQLite memori; dev memakai MariaDB.
- **Cek:** `php artisan test`

### D0-02 Docker Compose backend
- **File:** `docker/php/Dockerfile`, `docker/nginx/default.conf`, `compose.yaml`
- **Langkah:** ikuti `docs/DEPLOY.md §2` persis.
- **AC:** `docker compose up -d --build` → `curl http://localhost:8000/up` 200; `docker compose exec app php artisan migrate --force` sukses ke MariaDB.
- **Cek:** perintah di AC.

### B0-03 Skema database
- **File:** `backend/database/migrations/*` (satu migrasi per tabel, urutan: users (ubah bawaan), profiles, places, class_sessions, routine_activities, commute_options, duration_trials, user_settings, skip_dates)
- **Langkah:** ikuti ARCHITECTURE §2 **persis** (nama kolom, tipe, unique, index, cascade). Hapus kolom `password`, `remember_token`, `email_verified_at` dari users bawaan; hapus tabel `password_reset_tokens` & `sessions` bawaan jika tidak dipakai (API stateless).
- **AC:** `php artisan migrate:fresh` sukses di MariaDB dan SQLite.
- **Cek:** `php artisan migrate:fresh && php artisan test`

### B0-04 Model & relasi
- **File:** `app/Models/{User,Profile,Place,ClassSession,RoutineActivity,CommuteOption,DurationTrial,UserSetting,SkipDate}.php`
- **Langkah:** `$fillable`, `$casts` (boolean, integer, `datetime` untuk UTC), relasi `User hasOne profile/settings`, `hasMany` sisanya. Factory untuk setiap model.
- **AC:** test unit `UserRelationsTest` membuat user + 1 data di tiap relasi dan membacanya kembali.
- **Cek:** `php artisan test --filter=UserRelationsTest`

### A0-01 Proyek Android
- **File:** `android/*`
- **Langkah:** Android Studio → New Project → Empty Activity (Compose), package `id.campusmart.app`, minSdk 26, Kotlin DSL, version catalog (`gradle/libs.versions.toml`). Tambah dependency: navigation-compose, lifecycle-viewmodel-compose, retrofit, okhttp logging, kotlinx-serialization-json + converter retrofit, room (runtime, ktx, compiler via KSP), datastore-preferences, work-runtime-ktx, credentials, credentials-play-services-auth, googleid, material-icons-extended. Pakai versi stabil terbaru; catat versinya di `DECISIONS.md`.
- **AC:** `./gradlew assembleDebug` sukses; app terbuka menampilkan "CampuSmart".
- **Cek:** `cd android && ./gradlew assembleDebug`

### A0-02 BuildConfig & network security
- **File:** `android/app/build.gradle.kts`, `app/src/debug/res/xml/network_security_config.xml`, `AndroidManifest.xml` (debug & main)
- **Langkah:** `buildFeatures.buildConfig = true`. Baca `local.properties`: `api.baseUrl` (default debug `http://10.0.2.2:8000/`), `google.webClientId`. Release `API_BASE_URL` dari `gradle.properties` `campusmart.releaseApiUrl`. Cleartext hanya di debug. `android:allowBackup="false"`.
- **AC:** `BuildConfig.API_BASE_URL` dan `BuildConfig.GOOGLE_WEB_CLIENT_ID` tersedia; build release tidak mengizinkan HTTP.
- **Cek:** `./gradlew assembleDebug`

### A0-03 Design system
- **File:** `core/designsystem/{Color.kt,Type.kt,Shape.kt,Spacing.kt,Theme.kt}`, `res/font/plus_jakarta_sans_*.ttf`
- **Langkah:** ikuti DESIGN §2–4 persis. `CsTheme { }` membungkus MaterialTheme; `dynamicColor = false`.
- **AC:** Preview `ThemePreview` menampilkan semua warna & gaya teks.
- **Cek:** `./gradlew assembleDebug`

### A0-04 Komponen dasar
- **File:** `core/designsystem/components/*.kt`
- **Langkah:** buat `CsPrimaryButton`, `CsSecondaryButton`, `CsMinuteStepper`, `CsModeToggle`, `CsStepProgress`, `CsAccuracyChip`, `CsTrialDots`, `CsInsightCard`, `CsBanner`, `CsEmptyState` sesuai DESIGN §5, masing-masing dengan `@Preview`. `CsSkyPlan` dibuat nanti (A4-05).
- **AC:** semua Preview render; tidak ada hex langsung di luar `Color.kt`.
- **Cek:** `./gradlew assembleDebug` + `grep -rn "Color(0x" app/src/main/java | grep -v designsystem/Color.kt` → kosong.

### A0-05 Kerangka app
- **File:** `CampuSmartApp.kt`, `AppContainer.kt`, `MainActivity.kt`, `core/network/*`, `core/datastore/SessionStore.kt`, `core/database/CsDatabase.kt`, `navigation/CsNavHost.kt`
- **Langkah:** ARCHITECTURE §3.2–3.4. `ApiService` kosong dulu + `AuthInterceptor` menambah header Bearer dari `SessionStore`. `ApiResult<T>` sealed (`Success`, `HttpError(code, message, fieldErrors)`, `NetworkError`). Parser error 422 Laravel → `fieldErrors: Map<String, String>`. NavHost dengan route placeholder & bottom bar 4 tab.
- **AC:** app jalan, 4 tab bisa dipindah, tiap tab menampilkan judul.
- **Cek:** `./gradlew assembleDebug testDebugUnitTest`

---

## S1 — Login Google

### D1-01 Google Cloud setup (manual oleh manusia, agent hanya menulis panduan)
- **File:** `docs/DEPLOY.md §4` sudah ada; agent cukup memastikan `PROGRESS.md` mencatat: "Butuh Web Client ID & Android Client (SHA-1)". Jika belum ada nilainya, lanjutkan task lain dengan test mock.

### B1-01 GoogleTokenVerifier
- **File:** `app/Services/Auth/GoogleTokenVerifier.php` (interface `verify(string $idToken): GoogleIdentity`), `FirebaseJwtGoogleTokenVerifier.php` (implementasi), `GoogleIdentity.php` (DTO: sub, email, name, picture, emailVerified), `app/Exceptions/InvalidGoogleToken.php`
- **Langkah:** `composer require firebase/php-jwt`. JWKS dari `https://www.googleapis.com/oauth2/v3/certs`, cache `Cache::remember('google_jwks', 3600, ...)`. Cek ARCHITECTURE §7. Bind interface di `AppServiceProvider`.
- **AC:** unit test dengan kunci RSA buatan sendiri (generate di test, JWKS di-fake lewat `Http::fake`): token valid lolos; `aud` salah, `iss` salah, kedaluwarsa, `email_verified=false` → `InvalidGoogleToken`.
- **Cek:** `php artisan test --filter=GoogleTokenVerifierTest`

### B1-02 `POST /api/auth/google`
- **File:** `AuthController@google`, `GoogleLoginRequest`, `UserResource`, `app/Actions/CreateNewUser.php` (buat profile, settings, 3 aktivitas bawaan, commute motor), `routes/api.php`
- **Langkah:** API.md bagian Auth. Rate limit `throttle:10,1`. `ALLOWED_EMAIL_DOMAINS` dipisah koma, cocokkan akhiran `@domain`.
- **AC:** Feature test (verifier di-mock): user baru → 200, `is_new_user=true`, data bawaan terbuat; login kedua → `is_new_user=false`, tidak duplikat; domain ditolak → 403; token tidak valid → 401.
- **Cek:** `php artisan test --filter=GoogleLoginTest`

### B1-03 `GET /api/me`, `POST /api/auth/logout`
- **AC:** Feature test: tanpa token → 401; dengan token → data sesuai API.md; logout → token lama 401.
- **Cek:** `php artisan test --filter=MeTest`

### A1-01 AuthRepository + Credential Manager
- **File:** `data/AuthRepository.kt`, `feature/auth/GoogleSignInHelper.kt`
- **Langkah:** `GetSignInWithGoogleOption(serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID)` → `CredentialManager.getCredential()` → `GoogleIdTokenCredential.createFrom(cred.data).idToken` → `POST /api/auth/google` → simpan token + user id di `SessionStore`. Tangani: `GetCredentialCancellationException` (diam), `NoCredentialException` ("Belum ada akun Google di HP ini"), jaringan ("Tidak ada koneksi").
- **AC:** fungsi mengembalikan `ApiResult`; tidak ada crash saat dibatalkan.
- **Cek:** `./gradlew assembleDebug`

### A1-02 LoginScreen
- **File:** `feature/auth/{LoginScreen.kt,LoginViewModel.kt}`
- **Langkah:** DESIGN §6 Login. State: `Idle | Loading | Error(message)`. Sukses → navigasi sesuai `onboarding_step`.
- **AC:** Preview 3 state; di HP: login → layar onboarding (user baru) atau Beranda (lama).
- **Cek:** `./gradlew assembleDebug` + uji manual (tulis hasilnya di PROGRESS).

### A1-03 Start routing & logout
- **Langkah:** `MainActivity` membaca token → `GET /api/me` (gagal jaringan: pakai cache user di DataStore) → route. 401 di mana pun → hapus sesi → `login`. Tombol "Keluar" sementara di tab Saya.
- **AC:** tutup-buka app tetap login; token dicabut server → kembali ke login.

---

## S2 — Onboarding profil & alamat

### B2-01 `PATCH /api/me` + `PATCH /api/me/onboarding`
- **AC:** Feature test validasi (nickname pendek → 422 pesan Indonesia), timezone di luar enum → 422, aturan langkah onboarding (lompat 2 langkah → 422, `done` tanpa kelas → 422).

### B2-02 Places `GET` + `PUT /api/places/{kind}`
- **AC:** upsert (PUT 2× tetap 1 baris); kind salah → 404; user lain tidak terpengaruh.

### B2-03 `GET /api/bootstrap`
- **AC:** Feature test struktur JSON sama dengan API.md.

### A2-01 Room entities & BootstrapRepository
- **File:** `core/database/entity/*`, `dao/*`, `data/BootstrapRepository.kt`
- **Langkah:** `refresh()` = panggil bootstrap → ganti isi tabel Room dalam satu transaksi.
- **AC:** unit test mapper DTO → Entity.

### A2-02 Onboarding host + langkah 1 "Kenalan"
- **File:** `feature/onboarding/{OnboardingScreen.kt,OnboardingViewModel.kt,step/ProfileStep.kt}`
- **Langkah:** host menampilkan `CsStepProgress`, judul pertanyaan, konten langkah, tombol Kembali/Lanjut. Lanjut = simpan via API → `PATCH onboarding` → langkah berikut. Error 422 tampil di bawah field.
- **AC:** isi & lanjut; tutup app; buka lagi → mulai di langkah 2.

### A2-03 Langkah 2 "Alamat"
- **AC:** dua field alamat + label; validasi minimal 5 karakter tampil sebelum kirim.

---

## S3 — Jadwal kuliah

### B3-01 CRUD class sessions + deteksi bentrok
- **File:** `ClassSessionController`, `StoreClassSessionRequest`, `UpdateClassSessionRequest`, `ClassSessionResource`, `app/Services/ScheduleOverlap.php`
- **Langkah:** API.md. `end_time` dari `sks` jika kosong. Bentrok = hari sama dan `a.start < b.end && b.start < a.end`.
- **AC:** Feature test: CRUD; end ≤ start → 422; SKS 3 dari 07:00 → end 09:30; bentrok → 201 + `warnings`; user B akses kelas user A → 404.

### A3-01 ScheduleRepository + ScheduleScreen
- **Langkah:** DESIGN §6 Jadwal. Strip 7 hari (ISO), hari tanpa kelas redup, kelas pertama diberi bingkai.
- **AC:** daftar dari Room, refresh dari API saat layar dibuka.

### A3-02 ClassEditSheet (tambah/edit/hapus)
- **Langkah:** bottom sheet: nama, hari (chip 7), jam mulai (TimePicker M3), pilih "Jam selesai" atau "SKS". Tampilkan `warnings` bentrok sebagai `CsBanner` setelah simpan.
- **AC:** tambah, edit, hapus (konfirmasi) bekerja; data Room ikut berubah.

### A3-03 Onboarding langkah 3
- **Langkah:** pakai ulang daftar + sheet dari A3-01/02. Lanjut dinonaktifkan sampai ada ≥1 kelas.

---

## S4 — Rutinitas, perjalanan, mesin waktu

### B4-01 Routine activities API
- **AC:** Feature test: PATCH mode/menit; tambah custom ke-4..6 OK, ke-7 → 422; hapus bawaan → 422; hapus custom menghapus trial terkait.

### B4-02 Commute options API + settings API
- **AC:** set primary memindahkan flag (tepat 1 primary); hapus primary → 422; `PATCH /api/me/settings` validasi batas.

### A4-01 Domain model + Estimator (TDD)
- **File:** `domain/model/*.kt`, `domain/Estimator.kt`, `test/.../EstimatorTest.kt`
- **Langkah:** baca skill `cs-time-engine` §2. **Tulis test dulu** dari tabel kasus di skill, lalu implementasi.
- **AC:** semua kasus tabel lulus.
- **Cek:** `./gradlew testDebugUnitTest --tests "*EstimatorTest"`

### A4-02 PlanCalculator (TDD)
- **File:** `domain/PlanCalculator.kt`, `PlanCalculatorTest.kt`
- **Langkah:** skill `cs-time-engine` §3. Fungsi `planFor(date)`, `nextPlans(from: ZonedDateTime, days = 7)`.
- **AC:** semua kasus tabel di skill lulus (termasuk hari tanpa kelas, lewat tengah malam, skip date).

### A4-03 RoutineScreen
- **Langkah:** daftar aktivitas (stepper, mode, dots, chip akurasi), tambah custom (maks 6), seksi Perjalanan (pilih moda utama + menit + mode), seksi Buffer (3 stepper).
- **AC:** ubah nilai → API → Room → chip & angka ter-update.

### A4-04 Onboarding langkah 4 & 5
- **AC:** pakai ulang komponen RoutineScreen; "Lewati" memakai default.

### A4-05 `CsSkyPlan` + HomeScreen versi 1
- **Langkah:** DESIGN §5–6. `HomeViewModel` membaca Room → `PlanCalculator` → UiState. Penanda "sekarang" diperbarui tiap 30 detik (`LaunchedEffect` + `delay`), bukan tiap detik.
- **AC:** Preview: hari normal, hari tanpa kelas, `now` di tengah, font scale 1.3.

### A4-06 Onboarding langkah 6 "Rencana pagimu"
- **AC:** menampilkan rencana hari kuliah paling pagi + tombol "Aktifkan alarm" (untuk sementara hanya set `onboarding_step=done` dan ke Beranda; izin dipasang di S6).

---

## S5 — Mode Uji

### B5-01 Trials API (batch idempotent)
- **AC:** Feature test: batch 3 item → `saved` 3; kirim ulang → `duplicates` 3, DB tetap 3; durasi 30 detik → tersimpan `discarded`; `subject_key` bukan milik user → `rejected`; PATCH status; DELETE.

### A5-01 Timer engine
- **File:** `data/TrialRepository.kt`, `alarm/TrialNotification.kt`, `ActiveTimerEntity`
- **Langkah:** skill `cs-time-engine` §4. Notifikasi ongoing dengan chronometer + aksi "Selesai" (BroadcastReceiver `TrialActionReceiver`).
- **AC:** mulai timer, matikan app, buka lagi → waktu tetap benar; "Selesai" dari notifikasi menyimpan trial.

### A5-02 TrialSyncWorker
- **Langkah:** WorkManager unique work `trial-sync`, constraint network, kirim semua `PENDING` → tandai `SYNCED`/hapus yang `rejected` (log).
- **AC:** unit test logika mapping respons batch (saved/duplicates → SYNCED).

### A5-03 MorningTrialScreen
- **Langkah:** DESIGN Uji pagi. Antrean = aktivitas `mode=trial` & aktif, urut `sort_order`. Selesai → konfirmasi jika > 2× estimasi.
- **AC:** jalankan uji 3×: chip berubah `Belum diuji → Uji 1/3 → Uji 2/3 → Akurat, 3 data`.

### A5-04 CommuteTrialScreen + tombol "Saya berangkat"
- **AC:** trial tersimpan untuk moda utama; estimasi perjalanan ikut berubah.

### A5-05 TrialHistorySheet
- **AC:** daftar 20 terakhir (tanggal, durasi), tandai buang/hapus; estimasi langsung dihitung ulang.

---

## S6 — Alarm

### A6-01 Izin & channel
- **Langkah:** skill `cs-android-alarm` §1–2. Layar langkah 6 onboarding & Saya: tombol "Aktifkan alarm" meminta `POST_NOTIFICATIONS`, lalu cek `canScheduleExactAlarms()` → kalau false buka `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`; Android 14+ cek `canUseFullScreenIntent()`.
- **AC:** status izin tampil sebagai `CsBanner` di Beranda kalau ada yang kurang.

### A6-02 AlarmScheduler
- **Langkah:** skill `cs-android-alarm` §3. `rescheduleAll()` dipanggil di titik yang disebut ARCHITECTURE §4.
- **AC:** unit test bagian murni (`AlarmPlanner`: dari daftar `DayPlan` + settings → daftar `AlarmSpec(type, triggerAt, requestCode)`).

### A6-03 AlarmReceiver + AlarmActivity
- **Langkah:** skill `cs-android-alarm` §4–5.
- **AC:** set alarm 1 menit ke depan (tombol debug "Uji alarm 1 menit" hanya di build debug), kunci layar → alarm muncul, berbunyi, Matikan/Tunda bekerja.

### A6-04 BootReceiver & perubahan waktu
- **AC:** restart HP → `adb shell dumpsys alarm | grep campusmart` menunjukkan alarm terpasang.

### A6-05 Skip date ("Lewati alarm besok")
- **File:** backend `SkipDateController` + test; Android toggle di Beranda.
- **AC:** toggle → alarm besok hilang dari `dumpsys alarm`, pindah ke hari kuliah berikutnya.

### A6-06 AlarmHelpScreen
- **Langkah:** panduan per merek (Xiaomi: Autostart + Battery saver "No restrictions"; Oppo/Realme/Vivo: izinkan aktivitas latar & auto-launch; Samsung: keluarkan dari "Sleeping apps"). Tombol buka `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`.

---

## S7 — Insight, pengaturan, akun

### A7-01 InsightEngine (TDD)
- **Langkah:** ARCHITECTURE §6, test per aturan + urutan prioritas + maks 3.
- **Cek:** `./gradlew testDebugUnitTest --tests "*InsightEngineTest"`

### A7-02 Home final
- **AC:** banner izin, chip akurasi, 2 tombol, insight, empty state hari bebas.

### A7-03 Saya / Pengaturan
- **AC:** edit profil, alamat, zona waktu (alarm dihitung ulang), buffer, toggle alarm, Keluar.

### B7-01 + A7-04 Hapus akun
- **AC:** backend Feature test: confirm salah → 422; benar → semua data user hilang (cek setiap tabel). Android: dialog ketik "HAPUS" → logout → login.

### B7-02 Halaman publik `/privacy` & `/delete-account`
- **AC:** Blade sederhana, Bahasa Indonesia, tanpa login.

---

## S8 — Rilis

### D8-01 Hardening backend
- **AC:** `APP_DEBUG=false`, `php artisan config:cache route:cache` di image, rate limit aktif, log tidak memuat token (test: `Log::spy` di GoogleLoginTest).

### D8-02 Backup DB
- **File:** `scripts/backup.sh` (mysqldump via `docker compose exec db mariadb-dump`, gzip, simpan 7 hari).

### A8-01 Signing & build release
- **Langkah:** `docs/DEPLOY.md §5`. `keystore.properties` di luar git. R8 aktif (`isMinifyEnabled = true`) + aturan keep untuk kotlinx.serialization & Retrofit.
- **AC:** `./gradlew assembleRelease` menghasilkan `app-release.apk` bertanda tangan; login Google berhasil di APK release (SHA-1 release terdaftar).

### D8-03 (opsional) GitHub Actions build APK
- **AC:** push tag `v*` → artefak APK release di GitHub Release.

### A8-02 Uji akhir
- **AC:** checklist `docs/DEPLOY.md §7` dijalankan di ≥2 HP (salah satunya Android 14+), hasil ditulis di PROGRESS.

---

## V2 — Katalog Universitas & Lokasi (Open-Source, Tanpa Google Billing)

Rujukan spesifikasi dan backlog lengkap:
- `docs/V2_LOCATION_AND_UNIVERSITY_SPEC.md`
- `docs/V2_DATA_SOURCES.md`
- `docs/V2_PROVIDER_DECISION.md`
- `docs/V2_EXECUTION_BACKLOG.md`

Urutan eksekusi:
- `V2-UNI-01` — Audit dan siapkan katalog universitas resmi (schema `universities` & `university_campuses`, importer XLSX/CSV idempotent + `--dry-run`, Feature tests)
- `V2-UNI-02` — University search API (`GET /api/universities`, `GET /api/universities/{university}/campuses`)
- `V2-UNI-03` — Link profile ke katalog (`profiles.university_id`) & Android search picker + fallback manual
- `V2-MAP-01` — Permukaan peta MapLibre Native Android + OpenFreeMap public style
- `V2-MAP-02` — Persistensi koordinat `places` end-to-end (backend + Room non-destructive migration + picker)
- `V2-GEO-01` — Adapter geocoding opsional Photon (explicit trigger, cache, throttle, fallback manual)
- `V2-TIME-01` — Perbaikan Skip Alarm Besok (timezone user), konfirmasi hapus kelas server-first + fix HTTP 204, format jam 24/12/sistem terpusat + Material 3 Time Picker
- `V2-HABIT-01` — Morning Habit Tracker (terpisah dari kalkulasi alarm), histori/streak/statistik mingguan, dan Wake-up Feedback
- `V2-QA-01` — Integration QA dan pembaruan dokumentasi V2

---

## V2 Route — Rute, Navigasi Visual & ETA Pribadi (Valhalla Self-Hosted + MapLibre)

Rujukan spesifikasi dan backlog lengkap:
- `docs/V2_ROUTE_NAVIGATION_SPEC.md`
- `docs/V2_ROUTING_PROVIDER_DECISION.md`
- `docs/V2_ROUTE_EXECUTION_BACKLOG.md`

Urutan eksekusi:
- `V2-ROUTE-01` — Peningkatan kualitas GPS Android (`ACCESS_FINE_LOCATION` + `LocationFix` + gerbang kualitas/usia/akurasi)
- `V2-ROUTE-02` — Manifest Docker Valhalla self-hosted (`compose.valhalla.yaml`, ekstrak OSM regional, healthcheck script, guardrail resource)
- `V2-ROUTE-03` — Gateway routing Laravel terautentikasi (`POST /api/routes/plan`, `ValhallaClient`, mapping 4 moda tanpa fallback motor→mobil, zero coordinate logging)
- `V2-ROUTE-04` — Menu **Rute** Android & preview rute di MapLibre (`GeoJsonSource`/`LineLayer` polyline6, alternatif, kecepatan rata-rata estimasi, label jujur)
- `V2-ROUTE-05` — Sesi navigasi visual turn-by-turn (`NavigationForegroundService`, progres manuver, histeresis off-route ≥3 fix akurat, reroute terkelola)
- `V2-ROUTE-06` — Riwayat perjalanan opt-in (`route_trips`) & estimator ETA pribadi (median + P80, minimal 5 sampel, hapus satu/semua)
- `V2-ROUTE-07` — Integrasi estimasi rute ke `PlanCalculator`/`AlarmScheduler` (`RouteCommuteResolver`, TTL expiry, fallback manual/uji tanpa double buffer)
- `V2-ROUTE-08` — Verifikasi end-to-end (PHPUnit, Pint, Docker Compose, Android unit test + Room v3 migration + build + lint) & pembaruan dokumentasi

---

## Web Platform (Laravel Rust + Vue 3 + Inertia) & Android Performance

Rujukan spesifikasi lengkap:
- `docs/WEB_RUST_ARCHITECTURE.md`, `docs/WEB_FEATURE_PARITY.md`, `docs/WEB_AUTH_API_BRIDGE.md`, `docs/WEB_EXECUTION_BACKLOG.md`
- `docs/ANDROID_PERFORMANCE_AUDIT.md`, `docs/ANDROID_PERFORMANCE_EXECUTION.md`

Workstream:
- `AUTH-EMAIL` — Autentikasi Email/Password (`POST /api/auth/register`, `POST /api/auth/login`) berdampingan dengan Google Sign-In di PHP API, Android, dan Web Rust
- `AND-PERF-00..07` — Optimasi performa Android (hilangkan `SessionStore.runBlocking`, `HomeViewModel` `combine`+`Dispatchers.Default`, hardening lifecycle MapLibre, ticker kondisional `TrialViewModel`, Compose list keys, build Release R8 & checklist benchmark fisik Infinix Note 12 2023)
- `WEB-RUST-001..005` — Aplikasi web `web-rust/` (Laravel Rust 0.3.0 + Inertia + Vue 3 + TypeScript + Tailwind + MapLibre GL JS), BFF session terenkripsi tanpa ekspos token Sanctum, feature parity penuh + golden fixtures planner, unified Nginx gateway (`campusmart.reezakim.my.id`), dan script 1-klik deploy produksi (`scripts/deploy-prod.sh`)
