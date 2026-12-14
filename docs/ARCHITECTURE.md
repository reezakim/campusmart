# ARCHITECTURE — CampuSmart

## 1. Gambaran sistem

```
┌──────────────── HP Android ────────────────┐        ┌────────── Server (Docker / Laragon) ──────────┐
│ Compose UI ─► ViewModel ─► Repository      │ HTTPS  │ nginx ─► php-fpm (Laravel 13 API + Sanctum)   │
│                   │            │           │ ─────► │                     │                         │
│            Room (cache,     Retrofit       │  JSON  │                MariaDB 11.4                   │
│            outbox uji)                     │        │                                               │
│ TimeEngine (Kotlin murni) ─► AlarmScheduler│        │ /privacy  /delete-account  /up (healthcheck) │
│ AlarmManager ─► AlarmReceiver ─► Notif/Act │        └───────────────────────────────────────────────┘
│ Credential Manager ─► Google id_token ─────┼──────► POST /api/auth/google
└────────────────────────────────────────────┘
```

**Prinsip:**
1. **Server = sumber kebenaran** untuk profil, alamat, jadwal, rutinitas, moda, uji.
2. **HP = penghitung dan pemasang alarm.** `TimeEngine` (Kotlin murni, tanpa Android) menghitung rencana dari data cache Room. Alarm tidak butuh internet.
3. **Hasil uji ditulis ke Room dulu** (tabel outbox), lalu WorkManager mengirim ke server. Uji tetap tercatat walau sinyal hilang di jalan.
4. Perubahan lain (profil, jadwal, dll.) = **online-first**: panggil API → sukses → simpan ke Room → hitung ulang alarm. Gagal → tampilkan error, Room tidak berubah.

## 2. Database (MariaDB) — skema final

Semua tabel: `id BIGINT UNSIGNED AUTO_INCREMENT`, `created_at`, `updated_at` (kecuali disebut lain). Semua FK ke `users` pakai `ON DELETE CASCADE`.

### `users`
| kolom | tipe | catatan |
|---|---|---|
| google_sub | VARCHAR(64) UNIQUE | `sub` dari token Google, identitas utama |
| email | VARCHAR(191) UNIQUE | lowercase |
| name | VARCHAR(80) | dari Google |
| nickname | VARCHAR(40) NULL | dari onboarding |
| avatar_url | VARCHAR(500) NULL | |
| timezone | VARCHAR(40) | default `Asia/Jakarta`; hanya `Asia/Jakarta`, `Asia/Makassar`, `Asia/Jayapura` |
| onboarding_step | ENUM('profile','address','schedule','routine','commute','summary','done') | default `profile` |
| last_login_at | DATETIME NULL | UTC |

### `profiles` (1:1 users)
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK UNIQUE | |
| university | VARCHAR(120) | |
| faculty | VARCHAR(120) NULL | |
| major | VARCHAR(120) NULL | |
| semester | TINYINT UNSIGNED NULL | 1–14 |

### `places`
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK | |
| kind | ENUM('home','campus') | UNIQUE(user_id, kind) |
| label | VARCHAR(40) | "Kos", "Kampus 2" |
| address | VARCHAR(255) | teks bebas |
| building | VARCHAR(80) NULL | gedung utama (kampus) |
| lat, lng | DECIMAL(10,7) NULL | **tidak dipakai di v1**, disiapkan untuk v2 |

### `class_sessions`
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK | INDEX(user_id, day_of_week, start_time) |
| course_name | VARCHAR(120) | |
| day_of_week | TINYINT UNSIGNED | ISO 1=Senin … 7=Minggu |
| start_time | TIME | `HH:MM:00` |
| end_time | TIME | > start_time |
| room | VARCHAR(80) NULL | |
| lecturer | VARCHAR(120) NULL | |
| sks | TINYINT UNSIGNED NULL | 1–6 |

### `routine_activities`
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK | |
| key | VARCHAR(32) | `shower`, `breakfast`, `dress`, atau `custom_<n>`; UNIQUE(user_id, key) |
| label | VARCHAR(40) | "Mandi" |
| icon | VARCHAR(32) | nama ikon Material Symbols: `shower`, `restaurant`, `checkroom`, `self_improvement`, `task_alt` |
| mode | ENUM('manual','trial') | default `manual` |
| manual_minutes | SMALLINT UNSIGNED | 0–180 |
| is_enabled | BOOLEAN | default true |
| sort_order | TINYINT UNSIGNED | |

Maks 6 aktivitas per user (3 bawaan + 3 custom). Aktivitas bawaan dibuat otomatis saat user baru dibuat.

### `commute_options`
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK | |
| transport | ENUM('motorcycle','car','ride_hailing','bus','train','walk','bicycle') | UNIQUE(user_id, transport) |
| mode | ENUM('manual','trial') | |
| manual_minutes | SMALLINT UNSIGNED | 1–240 |
| is_primary | BOOLEAN | tepat satu `true` per user (dijaga di service) |

### `duration_trials`
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK | INDEX(user_id, subject_type, subject_key, ended_at) |
| client_uuid | CHAR(36) UNIQUE | dibuat di HP, untuk idempotensi sinkron |
| subject_type | ENUM('activity','commute') | |
| subject_key | VARCHAR(32) | `routine_activities.key` atau `commute_options.transport` |
| started_at | DATETIME | UTC |
| ended_at | DATETIME | UTC, > started_at |
| duration_seconds | INT UNSIGNED | dihitung server = ended − started |
| status | ENUM('kept','discarded') | `discarded` tidak dipakai estimasi |

### `user_settings` (1:1 users)
| kolom | tipe | default |
|---|---|---|
| user_id | FK UNIQUE | |
| arrive_early_minutes | TINYINT UNSIGNED | 10 (0–60) |
| traffic_buffer_minutes | TINYINT UNSIGNED | 0 (0–60) |
| wake_grace_minutes | TINYINT UNSIGNED | 5 (0–30) |
| wake_alarm_enabled | BOOLEAN | true |
| depart_alarm_enabled | BOOLEAN | true |
| depart_reminder_enabled | BOOLEAN | true (notif 10 mnt sebelum berangkat) |

### `skip_dates`
| kolom | tipe | catatan |
|---|---|---|
| user_id | FK | |
| date | DATE | UNIQUE(user_id, date); alarm tanggal ini dilewati |

### `personal_access_tokens`
Bawaan Sanctum. Token diberi nama `android:<device_name>`.

## 3. Android

### 3.1 Struktur paket (`id.campusmart.app`)
```
app/src/main/java/id/campusmart/app/
├── CampuSmartApp.kt            # Application: buat AppContainer, channel notifikasi
├── MainActivity.kt             # setContent { CsTheme { CsNavHost() } }
├── AppContainer.kt             # DI manual (lihat 3.2)
├── core/
│   ├── designsystem/           # CsTheme, Color.kt, Type.kt, Spacing.kt, komponen Cs*
│   ├── network/                # ApiService.kt (Retrofit), dto/, AuthInterceptor.kt, ApiResult.kt
│   ├── database/               # CsDatabase.kt, entity/, dao/
│   └── datastore/              # SessionStore.kt (token, user id)
├── domain/                     # Kotlin MURNI, tanpa import android.*  → mudah di-unit-test
│   ├── model/                  # ClassSession, RoutineActivity, CommuteOption, Trial, Settings, DayPlan
│   ├── Estimator.kt            # aturan estimasi mode Uji
│   ├── PlanCalculator.kt       # rumus rencana pagi
│   └── InsightEngine.kt        # aturan rekomendasi
├── data/                       # Repository per fitur: AuthRepository, ProfileRepository, ScheduleRepository, RoutineRepository, CommuteRepository, TrialRepository, SettingsRepository
├── alarm/                      # AlarmScheduler.kt, AlarmReceiver.kt, BootReceiver.kt, AlarmActivity.kt, TrialNotification.kt
├── sync/                       # TrialSyncWorker.kt
└── feature/
    ├── auth/                   # LoginScreen, LoginViewModel
    ├── onboarding/             # OnboardingScreen (host 6 langkah), step/*.kt, OnboardingViewModel
    ├── home/                   # HomeScreen, HomeViewModel
    ├── schedule/               # ScheduleScreen, ClassEditSheet, ScheduleViewModel
    ├── routine/                # RoutineScreen, RoutineViewModel
    ├── trial/                  # MorningTrialScreen, CommuteTrialScreen, TrialViewModel, TrialHistorySheet
    └── settings/               # ProfileScreen, SettingsScreen, AlarmHelpScreen
```

### 3.2 DI manual (tanpa Hilt)
```kotlin
class AppContainer(context: Context) {
    val sessionStore = SessionStore(context)
    val db = CsDatabase.build(context)
    val api: ApiService = NetworkModule.createApi(BuildConfig.API_BASE_URL, sessionStore)
    val authRepository = AuthRepository(api, sessionStore, db)
    // ... repository lain
    val alarmScheduler = AlarmScheduler(context, db)
}
// Di ViewModel factory:
val app = (LocalContext.current.applicationContext as CampuSmartApp)
viewModel { HomeViewModel(app.container.scheduleRepository, ...) }
```
Alasan: Hilt menambah kode generasi (KSP) yang sering bikin model lemah salah konfigurasi build. DI manual cukup untuk app sebesar ini.

### 3.3 Konfigurasi build
- `BuildConfig.API_BASE_URL`: debug = `http://10.0.2.2:8000/` (emulator ke laptop) — bisa diganti lewat `local.properties` `api.baseUrl=http://192.168.1.10:8000/` untuk HP fisik di WiFi sama; release = `https://<domain>/`.
- `BuildConfig.GOOGLE_WEB_CLIENT_ID` dari `local.properties` (`google.webClientId=...`). **Jangan** hardcode di kode.
- Cleartext HTTP hanya diizinkan di build debug (`res/xml/network_security_config.xml` di source set `debug`).
- `android:allowBackup="false"` (token jangan ikut backup).

### 3.4 Navigasi
Route: `login`, `onboarding/{step}`, `home`, `schedule`, `routine`, `trial/morning`, `trial/commute`, `settings`, `alarm-help`. Bottom bar (4 tab): **Hari ini**, **Jadwal**, **Rutinitas**, **Saya**.
Saat start: belum ada token → `login`; ada token → `GET /api/me` (atau cache) → `onboarding_step != done` → `onboarding/{step}`; selain itu → `home`.

### 3.5 Room (cache)
Entity mencerminkan tabel server (tanpa `user_id`): `ClassSessionEntity`, `RoutineActivityEntity`, `CommuteOptionEntity`, `TrialEntity` (+ kolom `sync_state`: `PENDING`/`SYNCED`), `SettingsEntity`, `SkipDateEntity`, `ActiveTimerEntity` (maks 1 baris: subject_type, subject_key, started_at). Saat logout: hapus semua tabel.

## 4. Alarm (ringkas, detail di skill `cs-android-alarm`)

- Pasang **hanya alarm berikutnya** per jenis (bangun, berangkat, pengingat). Setelah alarm bunyi → hitung & pasang yang berikutnya.
- Dihitung ulang (`AlarmScheduler.rescheduleAll()`) saat: data berubah, app dibuka, `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, alarm selesai berbunyi.
- `setAlarmClock()` → tahan Doze, muncul ikon alarm di status bar.
- Izin: `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `WAKE_LOCK`.

## 5. Mode Uji (ringkas, detail di skill `cs-time-engine`)

- Mulai → simpan `ActiveTimerEntity(started_at = Instant.now())` + notifikasi ongoing dengan `setUsesChronometer(true)` dan `setWhen(started_at)`. **Tanpa foreground service**, tanpa hitung detik di memori.
- Selesai → buat `TrialEntity(client_uuid, started_at, ended_at, PENDING)` → enqueue `TrialSyncWorker` (constraint: network connected) → `POST /api/trials/batch`.
- Estimator membaca trial dari Room (yang `kept`).

## 6. Aturan Insight (InsightEngine)

Input: data user + rencana 7 hari. Output: maks 3 insight, urut prioritas (angka kecil = lebih penting). Teks persis seperti tabel (ganti `{…}`).

| P | Kondisi | Teks |
|---|---|---|
| 1 | Izin alarm tepat tidak ada | "Alarm bisa telat karena izin belum diberikan. Ketuk untuk mengizinkan." |
| 2 | Ada hari dengan `bangun` < 04:00 | "{Hari} kamu harus bangun {jam}. Cek lagi durasi rutinitas atau perjalananmu." |
| 3 | Ada aktivitas mode Uji, n ≥ 3, dan |estimasi − manual| ≥ 5 | "{Label} kamu rata-rata {est} menit, {selisih} menit {lebih lama/lebih cepat} dari perkiraan awal. Sudah kami pakai." |
| 4 | Moda utama mode Manual dan 0 uji | "Perjalanan belum pernah diuji. Tekan 'Saya berangkat' besok pagi supaya lebih akurat." |
| 5 | Ada aktivitas mode Uji dengan 1–2 data | "{Label}: {n} dari 3 uji. {3−n} lagi sampai akurat." |
| 6 | Selalu (kalau ada kelas) | "Hari terberat: {Hari}, bangun {jam} untuk kelas {matkul} {jam_kelas}." |
| 7 | Ada hari Senin–Jumat tanpa kelas | "{Hari-hari} tanpa kelas. Alarm tidak dipasang." |
| 8 | Total persiapan > 90 menit | "Persiapan pagimu {total} menit. Ada yang bisa disiapkan malam sebelumnya?" |

## 7. Keamanan

- Backend memverifikasi `id_token` Google: signature (JWKS `https://www.googleapis.com/oauth2/v3/certs`, cache 1 jam), `iss` ∈ {`accounts.google.com`, `https://accounts.google.com`}, `aud` == `GOOGLE_WEB_CLIENT_ID`, `exp` belum lewat, `email_verified` == true.
- Sanctum token disimpan di DataStore (sandbox app) dan dikirim `Authorization: Bearer`. Token kedaluwarsa 90 hari (`sanctum.expiration`).
- Rate limit: `/api/auth/google` 10/menit per IP; API lain 120/menit per user.
- Semua query lewat relasi user (anti IDOR). Feature test wajib membuktikan user B tidak bisa membaca/mengubah data user A (404).
- `APP_DEBUG=false` di produksi. Log tidak boleh berisi `id_token` atau Bearer token.

---

## 8. Ekstensi Arsitektur V2

- **Katalog Universitas & Profil**: `universities` (master Kemdiktisaintek/PDDikti) dan `university_campuses` (hanya kampus fisik terverifikasi). `profiles.university_id` nullable FK (`nullOnDelete`) berdampingan dengan `profiles.university` sebagai snapshot kanonik/fallback manual.
- **Lokasi & Peta Open-Source (Tanpa Google Billing)**:
  - Render peta: MapLibre Native Android (`org.maplibre.gl:android-sdk:11.13.5`) dengan style terpusat di `LocationConfig.MAP_STYLE_URL` (`https://tiles.openfreemap.org/styles/liberty`) dan atribusi permanen OpenFreeMap/OpenMapTiles/OpenStreetMap.
  - Geocoding opsional: interface `GeocodingProvider` + adapter `PhotonGeocodingProvider` (`https://photon.komoot.io`), dipicu eksplisit oleh user, dengan cache memori, throttle ≥1,1 dtk, tanpa logging alamat/koordinat, dan fallback manual penuh.
  - Lokasi perangkat: `DeviceLocationHelper` memakai `LocationManager` bawaan Android dengan izin foreground `ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION` just-in-time (tanpa `ACCESS_BACKGROUND_LOCATION` / Play Services), dilengkapi `LocationFix` bertipe dan gerbang kualitas/usia/akurasi (`LocationQualityEvaluator`) serta aliran update navigasi (`observeNavigationFixes`).
  - Tabel `places` diperluas kolom nullable `coordinate_source`, `university_id`, `university_campus_id` (lokasi personal kampus terhubung ke universitas tanpa memalsukan `university_campuses`).
- **Route, Turn-by-Turn Visual Navigation & Personal ETA (V2 Route)**:
  - **Self-Hosted Routing Gateway**: `compose.valhalla.yaml` menyiapkan layanan privat **Valhalla** (`ghcr.io/gis-ops/docker-valhalla/valhalla:3.5.1`) dengan ekstrak OSM regional (`java-latest.osm.pbf`) dan tanpa port publik. Laravel mengekspos `POST /api/routes/plan` (`RoutePlanningService` + `ValhallaClient`) yang memetakan `motorcycle → motor_scooter`, `car → auto`, `bicycle → bicycle`, `walking → pedestrian` tanpa fallback diam-diam motor→mobil serta tanpa logging koordinat.
  - **Peta Rute & Navigasi Android**: Tab khusus **Rute** (`RouteScreen` + `RouteViewModel`) merender polyline6 asli dari Valhalla via MapLibre `GeoJsonSource` + `LineLayer` (rute utama & alternatif) dan `CircleLayer` (asal, tujuan, GPS live) dengan atribusi OpenStreetMap/OpenFreeMap permanen. Sesi navigasi aktif berjalan dengan `NavigationForegroundService` (`foregroundServiceType="location"`), `NavigationEngine` (progres manuver via shape index, kecepatan GPS hanya tampil bila akurat, histeresis off-route ≥3 fix GPS akurat sebelum reroute).
  - **Riwayat Perjalanan & ETA Pribadi**: tabel terpisah `route_trips` (tidak mencampur `duration_trials`), hanya menyimpan ringkasan durasi/jarak tanpa jejak GPS mentah, opt-in eksplisit (`user_settings.route_history_opt_in` + `route_trips.consent_for_eta`). `PersonalRouteEtaEstimator` memakai median & P80 setelah ≥5 sampel valid per user/route/mode/bucket.
  - **Integrasi Alarm & PlanCalculator**: `RouteCommuteResolver` memilih estimasi rute segar dari Room (`route_estimates`, `ROUTE_HISTORICAL` P80 atau `ROUTE_BASELINE`) saat cocok dengan koordinat rumah/kampus & moda utama tanpa menggandakan `trafficBuffer`, dan otomatis fallback identik ke `Estimator` manual/uji bila koordinat belum ada atau TTL habis.
- **Room Non-Destructive Migration**: `CsDatabase` naik ke versi 3 (`exportSchema = true`) dengan `MIGRATION_1_2` dan `MIGRATION_2_3` tanpa `fallbackToDestructiveMigration()`, menambahkan `user_settings.route_history_opt_in` (`settings.routeHistoryOptIn`) dan tabel cache `route_estimates`.
- **Web Platform (`web-rust/`, Laravel Rust 0.3.0 + Inertia + Vue 3 + TypeScript)**:
  - **Canonical Owner:** Laravel PHP 13 + MariaDB 11.4 tetap satu-satunya pemilik data domain & validasi. `web-rust/` bertindak murni sebagai **Web + Backend for Frontend (BFF)** (tanpa tabel bisnis duplikat atau direct SQL ke MariaDB).
  - **Keamanan Session & Auth:** Browser berkomunikasi ke `web-rust` memakai cookie session terenkripsi `HttpOnly`/`SameSite=Lax` (`SESSION_DRIVER=file`, `SESSION_ENCRYPT=true`) + CSRF. Sanctum bearer token disimpan strictly server-side dan tidak pernah masuk Inertia props, HTML, `localStorage`, atau log. Mendukung Email/Password + Google Identity Services (GIS).
  - **Planner Parity & MapLibre GL JS:** Algoritma `PlanCalculator`/`Estimator`/`InsightEngine` di Rust (`src/domain/planner.rs`) diuji terhadap golden fixture bersama `docs/performance/planner_golden_fixtures.json` yang identik dengan Kotlin Android. Peta browser memakai MapLibre GL JS + OpenFreeMap + Photon proxy server-side (cache + throttle ≥1,1 dtk) + routing lewat PHP `/api/routes/plan`.
  - **Unified Gateway (`docker/nginx/prod.conf`):** Nginx meneruskan `/api/*`, `/privacy`, `/delete-account`, `/up` ke Laravel PHP dan `/` ke Laravel Rust pada satu domain (`https://campusmart.reezakim.my.id`).
- **Optimasi Performa Android (`AND-PERF-01`..`07`):** `SessionStore` menghilangkan `runBlocking` pada startup (async `ensureLoaded()` + splash readiness gate), `HomeViewModel` menggabung Flow & menjalankan kalkulasi planner di `Dispatchers.Default` (`mapLatest`), lifecycle MapLibre dijaga dari double-destroy/leak, dan ticker `TrialViewModel` kondisional (`flatMapLatest`) tanpa idle wakeup.
- **Format Jam Terpusat**: `ClockFormatter` + `TimeFormatMode` (`SYSTEM`, `H24`, `H12`) di `SessionStore` DataStore & `LocalUse24HourFormat` CompositionLocal; input jam memakai Material 3 `TimePicker` dan selalu menyimpan/mengirim format 24 jam (`HH:mm`).
- **Pemisahan Rutinitas Alarm vs Habit Tracker**: `routine_activities` tetap khusus untuk `PlanCalculator` & `AlarmScheduler`; `morning_habits`, `morning_habit_logs`, dan `wakeup_feedbacks` berdiri terpisah untuk checklist harian, streak, statistik mingguan, dan catatan selisih bangun.
