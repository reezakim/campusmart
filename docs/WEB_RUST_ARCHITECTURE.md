# WEB-RUST-001 — CampusMart Web Architecture

**Status:** Proposed, explicitly approved by product owner for implementation  
**Tanggal:** 14 Desember 2026  
**Repository:** `https://github.com/reezakim/campusmart`

## 1. Tujuan

Menambahkan website CampusMart yang memiliki **kesetaraan fungsi (functional feature parity)** dengan aplikasi Android. Website bukan hanya landing page, portal responden, atau dashboard baca-saja. Pengguna harus dapat login, menyelesaikan onboarding, mengelola jadwal, alamat, rutinitas, histori uji, kebiasaan pagi, rute, dan pengaturan dari browser.

Website adalah platform kedua dari produk yang sama. Android tetap menjadi platform native utama untuk alarm persisten dan background location.

## 2. Baseline repository yang wajib dipertahankan

Repository saat spesifikasi ini dibuat memiliki:

- `android/`: Kotlin, Jetpack Compose, Room, DataStore, Android alarm/location services.
- `backend/`: Laravel 13 API, PHP 8.4, Sanctum, MariaDB 11.4.
- `docs/`: PRD, architecture, API contract, deployment, design, progress, decisions, serta dokumen V2.
- `docker/`, `compose.yaml`, `compose.valhalla.yaml`, `scripts/`, dan `AGENTS.md`.
- API untuk autentikasi Google, profil/onboarding, places, class sessions, routine activities, commute options, trials, skip dates, universities, habits, wake-up feedback, route planning, route-trip history, dan bootstrap.

**Jangan menganggap dokumentasi selalu lebih baru daripada source.** Audit `master`/branch aktif, `git status`, `git log`, route/controller/model aktual, dan API docs sebelum implementasi. Jika source terbaru berbeda dari baseline ini, catat perbedaan dan ikuti kontrak source yang benar-benar aktif.

## 3. Keputusan stack

### 3.1 Platform

| Layer | Teknologi | Tanggung jawab |
|---|---|---|
| Native mobile | Kotlin + Jetpack Compose | Android app existing; alarm native, Room, background navigation |
| Web server | Laravel Rust | Server web, Inertia responses, session BFF, proxy API ke PHP |
| Rust runtime | Tokio + Axum (melalui Laravel Rust) | Async runtime dan HTTP server framework |
| Web bridge | Inertia.js | Server-driven SPA navigation dan form flows |
| Frontend | Vue 3 + TypeScript | UI web interaktif |
| Styling | Tailwind CSS | Responsive UI |
| UI kit | shadcn-vue bila kompatibel dengan scaffold resmi | Komponen accessible, bukan kewajiban mengganti desain CampusMart |
| Asset build | Toolchain yang dihasilkan Laravel Rust CLI | Ikuti scaffold resmi dan lockfile; jangan mengasumsikan Vite/Vite Plus sebelum audit |
| Map web | MapLibre GL JS | Peta browser |
| Map tiles | OpenFreeMap | Vector tiles; tetap tampilkan atribusi yang diwajibkan |
| Geocoding | Photon | Pencarian alamat dan reverse geocoding dengan throttling/cache/fallback |
| Routing | Existing Laravel PHP route gateway → Valhalla | Routing, route alternatives, maneuvers, ETA baseline |
| Domain API | Existing Laravel 13 PHP API | Canonical business rules dan validasi |
| Database | Existing MariaDB 11.4 | Canonical domain records |

### 3.2 Status Laravel Rust

Dokumentasi resmi yang diperiksa 14 Desember 2026 menyatakan Laravel Rust masih beta, dokumentasi versi 0.x, dan membutuhkan Rust 1.99+. Framework dibangun di atas Axum dan Tokio serta menyediakan routing, middleware, sessions, Inertia, authentication, database abstractions, queue, dan testing utilities.

Laravel Rust mendukung Inertia untuk React, Vue, dan Svelte. Dokumentasi database menyebut MariaDB secara eksplisit; aktifkan feature driver yang tepat dan gunakan URL skema `mariadb://` bila aplikasi memang membutuhkan database.

Namun, **jangan menghubungkan Laravel Rust ke tabel bisnis CampusMart secara langsung** pada implementasi ini. Dukungan driver MariaDB hanya berarti kompatibilitas teknis tersedia; bukan alasan untuk membuat domain logic kedua.

Karena framework masih beta:

- Pin versi `laravel-rust` dan seluruh dependency.
- Commit `Cargo.lock` dan frontend lockfile.
- Jangan memakai wildcard version yang membuat build berubah diam-diam.
- Catat versi Rust, Laravel Rust, Node, dan package frontend di dokumentasi.
- Baca dokumentasi resmi terbaru sebelum memakai API framework.
- Bila perubahan beta memerlukan migrasi kode, perbaiki dan jalankan seluruh test sebelum lanjut.

## 4. Arsitektur: Laravel Rust sebagai Web BFF

```text
                   CAMPUSMART USERS
                         |
              +----------+----------+
              |                     |
         ANDROID APP             WEB BROWSER
       Kotlin / Compose           Vue / Inertia
              |                     |
       Sanctum Bearer          HttpOnly Session Cookie
              |                     |
              |                LARAVEL RUST
              |                Web + BFF Layer
              |                     |
              |             Internal HTTP API Client
              |                     |
              +-----------> LARAVEL PHP API
                                  |
                        Domain Logic + Validation
                                  |
                               MariaDB
                                  |
                         Valhalla Routing Engine
```

### 4.1 Laravel PHP adalah canonical owner

Laravel PHP tetap menjadi satu-satunya pemilik:

- User identity dan profil.
- Universities dan university campuses.
- Places rumah/kos dan kampus.
- Class sessions.
- Routine activities.
- Commute options.
- Trials.
- Skip dates dan settings.
- Morning habits dan logs.
- Wake-up feedback.
- Route trips dan personal ETA samples.
- Validasi, authorization, ownership checks, dan business rules.

Seluruh perubahan data domain dari website harus diteruskan ke API Laravel PHP. Jangan menulis `INSERT`, `UPDATE`, atau `DELETE` langsung dari Rust ke tabel domain.

### 4.2 Laravel Rust bertanggung jawab

- Render halaman Inertia.
- Layout, navigation, routing UI, form validation presentation.
- Browser session dan proteksi CSRF.
- Google Identity Services browser integration.
- Menyimpan token Sanctum **hanya di server-side session**.
- Menjadi HTTP client ke PHP API.
- Memetakan response API menjadi props Inertia / response web.
- Mengatur timeout, error mapping, dan rate-limited API requests.
- MapLibre GL JS integration pada halaman web.

Rust BFF tidak boleh membuat peraturan jadwal/rutinitas yang berbeda dari backend/Android.

## 5. Struktur repository

Tambahkan folder baru di root:

```text
campusmart/
├── android/                       # tetap
├── backend/                       # Laravel PHP 13 API, tetap
├── web-rust/                      # Laravel Rust web app baru
│   ├── src/                       # mengikuti scaffold resmi Laravel Rust
│   ├── resources/                 # Inertia + Vue + TS, mengikuti scaffold
│   ├── public/
│   ├── tests/
│   ├── Cargo.toml
│   ├── Cargo.lock
│   ├── package.json
│   └── frontend lockfile
├── docker/
├── docs/
├── scripts/
├── compose.yaml
└── AGENTS.md
```

Nama/path internal `web-rust` hanya target yang disarankan. Jika official CLI menghasilkan struktur lain, pertahankan struktur scaffold dan dokumentasikan penyesuaian. Jangan membuat nested duplicate project atau memindahkan backend PHP.

## 6. API communication

### 6.1 Browser → Rust

Browser hanya berkomunikasi dengan origin web yang sama (`web-rust`), menggunakan Inertia navigation/forms atau route web Rust yang terproteksi CSRF.

Browser **tidak menerima** Sanctum personal access token PHP dan tidak memanggil API PHP dengan token tersebut.

### 6.2 Rust → PHP

Buat satu service typed seperti `CampusMartApiClient` (nama final mengikuti konvensi scaffold) dengan base URL dari environment:

- `CAMPUSMART_API_BASE_URL` — URL internal PHP API yang hanya dapat dijangkau dari network server/container.
- `CAMPUSMART_API_TIMEOUT_MS` — timeout yang masuk akal dan configurable.

Service wajib:

- Menambahkan `Accept: application/json`.
- Mengirim `Authorization: Bearer <token>` dari server-side session untuk endpoint authenticated.
- Menggunakan allowlist path/method; jangan menerima URL target dari input user (hindari SSRF).
- Menggunakan timeout dan cancellation.
- Tidak retry POST/PATCH/PUT/DELETE otomatis kecuali endpoint benar-benar idempotent dan idempotency key digunakan.
- Tidak mencatat token, Google ID token, alamat lengkap, koordinat, atau payload sensitif di log.
- Memetakan status 401/403/404/422/429/5xx secara konsisten.
- Meneruskan request ID/correlation ID bila tersedia.

## 7. Kalkulasi rencana pagi

Audit `android/.../domain/PlanCalculator.kt` dan `Estimator.kt` sebagai referensi perilaku saat ini. API PHP sekarang menyediakan bootstrap data, tetapi jika belum tersedia endpoint kalkulasi, jangan mengarang endpoint yang dianggap sudah ada.

Implementasi web harus mereproduksi aturan algoritma yang sama dan membuat golden test fixtures bersama. Rumus yang terverifikasi dari source Android saat ini:

1. Tanggal yang di-skip tidak memiliki plan.
2. Pilih kelas paling awal pada hari ISO 1–7.
3. `arriveAt = classAt - arriveEarlyMinutes`.
4. `departAt = arriveAt - commuteMinutes - trafficBufferMinutes`.
5. `prepMinutes = sum(duration dari routine activities yang enabled)`.
6. `prepStartAt = departAt - prepMinutes`.
7. `wakeAt = prepStartAt - wakeGraceMinutes`.
8. `tooEarly` true bila bangun sebelum 04:00 atau jatuh pada tanggal sebelumnya.
9. Next plans hanya mengambil `departAt > now`, mengurutkan `departAt`, dan melewati hari tanpa kelas/skip.
10. Estimator mode manual menggunakan manual minutes. Mode trial menggunakan median maksimum lima trial `kept` terbaru, pembulatan menit ke atas; tanpa trial kembali ke manual fallback. Pertahankan penentuan source sesuai source Android.

Jangan port rumus dari ingatan. Salin perilaku dari source aktif, tambahkan fixture dengan kasus tepi: lintas tengah malam, tidak ada kelas, skip date, multiple classes, trial count, median genap/ganjil, timezone, dan daylight-saving bila zona mendukung.

Android tetap mempertahankan kalkulasi lokal untuk offline. Hasil Rust dan Kotlin harus sama pada fixture yang sama.

## 8. Waktu, tanggal, dan locale

- Default timezone `Asia/Jakarta`, tetapi selalu gunakan timezone profil user dari `/api/me`.
- Simpan dan kirim jam sebagai string `HH:mm`.
- Gunakan tanggal `YYYY-MM-DD` sebagai local date, bukan UTC midnight yang digeser browser.
- Hari dalam minggu memakai ISO: Senin=1 sampai Minggu=7. Jangan memakai `Date.getDay()` tanpa konversi yang dites.
- Timestamp event/trial gunakan ISO-8601 UTC.
- Teks UI Bahasa Indonesia; nama identifier dan kode Inggris.
- Format 12/24 jam harus mengikuti setting profil/sistem bila setting itu tersedia; penyimpanan API tetap `HH:mm`.

## 9. Browser capability boundaries

Website boleh memiliki UI dan alur setara, tetapi jangan menjanjikan kemampuan OS Android yang browser tidak dapat jamin:

- Alarm web tidak dijamin bunyi tepat waktu ketika tab/browser ditutup, browser dihentikan, atau perangkat sleep. Web menyediakan **Alarm Planner** dan notifikasi best-effort ketika diizinkan/browser aktif. Android tetap menyediakan exact native alarm.
- Geolocation browser hanya digunakan setelah tindakan/izin eksplisit. Tracking aktif hanya ketika halaman navigasi berjalan; jangan menjanjikan tracking ketika tab ditutup.
- Browser route navigation dapat menampilkan peta, posisi, route line, maneuvers, dan re-route saat halaman aktif. Ini bukan pengganti background navigation Android.
- Jelaskan perbedaan platform secara transparan di UI dan dokumentasi.

## 10. Docker dan deployment

- Tambahkan service `web-rust` tanpa menghapus/mengganti service `app`, `web`, `db`, atau Valhalla existing.
- Expose port development terpisah (default 8080) untuk verifikasi lokal.
- Rust container mengakses PHP API lewat Docker internal network dan `CAMPUSMART_API_BASE_URL`; jangan expose API token atau internal service URL ke browser.
- Buat Dockerfile multi-stage: build assets dan compile Rust; final runtime sesedikit mungkin. Ikuti kebutuhan resmi Laravel Rust.
- Healthcheck web-rust harus memverifikasi service benar-benar siap.
- Jangan ubah reverse proxy produksi sampai konfigurasi current `compose.prod.yaml`, Nginx, domain, TLS dan deploy host diperiksa. Buat konfigurasi routing tambahan yang backward compatible.
- Jangan menambah Redis hanya karena kebiasaan. Pilih session store persistent sesuai dukungan resmi Laravel Rust dan kebutuhan deployment; jika DB store digunakan, isolasikan tabel/migration infra web agar tidak bentrok dengan migration Laravel PHP.

## 11. Beta risk dan performance

Laravel Rust masih beta. Benchmark vendor tidak boleh dijadikan janji bahwa keseluruhan CampusMart menjadi 18x lebih cepat. Dalam arsitektur BFF, latency API PHP, database, Valhalla, jaringan, dan rendering browser tetap berpengaruh.

Prioritas:
1. correctness dan feature parity;
2. security dan compatibility;
3. maintainability dan tests;
4. performance measurement dengan workload CampusMart nyata.

Jangan mengoptimasi dengan direct DB access dari Rust ke tabel bisnis.

## 12. Security baseline

- Sanctum token PHP tidak pernah masuk HTML props, JS state, browser storage, URL, logs, analytics, atau source maps.
- Gunakan secure server-side session, cookie `HttpOnly`, `Secure` pada HTTPS, `SameSite=Lax` (atau stricter jika flow mengizinkan), rotasi session saat login, logout yang benar, idle/absolute expiry.
- CSRF protection untuk mutasi web session.
- Validasi payload di PHP tetap menjadi sumber final; validasi web hanya UX tambahan.
- Semua data pribadi harus berasal dari session user dan authorization PHP; jangan percaya user ID dari browser.
- Rate limit login dan mutasi. Jangan melemahkan `throttle:10,1` auth atau `throttle:120,1` API.
- Trusted proxy headers hanya dipercaya dari reverse proxy/container yang known; jangan menerima arbitrary `X-Forwarded-For` sebagai kebenaran.
- Lindungi Google ID token, bearer token, alamat, koordinat, dan data perjalanan dari log.
- Jangan mengizinkan arbitrary API URL di BFF.

## 13. Definition of done arsitektur

- Android dan PHP existing tidak rusak.
- Laravel Rust web berjalan terpisah melalui Docker/dev command.
- Vue + TypeScript + Inertia berhasil render.
- Browser login bekerja tanpa mengekspose Sanctum token.
- Seluruh fitur pada `WEB_FEATURE_PARITY.md` berjalan melalui API PHP.
- Mutasi web langsung terlihat di Android setelah refresh/bootstrap, dan perubahan Android terlihat di web setelah fetch ulang.
- Kalkulasi rencana pagi identik terhadap fixture Android.
- Test, lint, typecheck, frontend build, backend PHPUnit/Pint, dan Docker smoke test dijalankan serta hasil nyata dilaporkan.
