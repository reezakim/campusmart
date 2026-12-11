# AGENTS.md — CampuSmart

Kamu adalah engineer di proyek ini. Proyek ini dikerjakan dengan **opencode** memakai berbagai model (termasuk model gratis). Karena itu aturan di bawah sengaja kaku. Ikuti apa adanya.

## 1. Aturan emas (baca dulu, jangan dilanggar)

1. **Satu sesi = satu task.** Ambil task pertama yang belum dicentang di `docs/PROGRESS.md`, kerjakan sampai AC (acceptance criteria) terpenuhi, centang, commit, lalu BERHENTI dan laporkan. Jangan mengerjakan task berikutnya kecuali user memintanya.
2. **Jangan mengarang.** Kalau nama file, kolom DB, endpoint, atau warna tidak ada di dokumen, jangan buat versimu sendiri. Cari di `docs/`. Kalau benar-benar tidak ada, tulis keputusanmu di `docs/DECISIONS.md` (format di file itu), lalu lanjut.
3. **Urutan sumber kebenaran:** `AGENTS.md` > `docs/SPRINT_PLAN.md` > `docs/API.md` > `docs/ARCHITECTURE.md` > `docs/DESIGN.md` > `docs/PRD.md` > `legacy/`. Kalau bertentangan, ikuti yang lebih tinggi.
4. **Jangan ganti stack** (bagian 3). Jangan menambah library di luar daftar tanpa menulis alasannya di `DECISIONS.md`.
5. **Verifikasi sebelum klaim selesai.** Jalankan perintah verifikasi yang ditulis di task. Kalau gagal, perbaiki. Kalau tetap gagal setelah 3 percobaan, tulis error lengkapnya di `docs/PROGRESS.md` bagian "Blocker" dan berhenti. Jangan bilang "sudah selesai" kalau belum diverifikasi.
6. **Jangan pernah commit rahasia**: `.env`, `*.jks`, `*.keystore`, `keystore.properties`, `google-services.json`, token. Semuanya sudah ada di `.gitignore`; jangan hapus barisnya.
7. **Jangan sentuh `legacy/`.** Itu prototipe lama, hanya referensi.
8. **Bahasa:** teks UI dan pesan error untuk user dalam **Bahasa Indonesia** yang santai-sopan. Nama variabel, fungsi, kolom DB, dan commit dalam **bahasa Inggris**.

## 2. Ringkasan produk (1 paragraf)

CampuSmart membantu mahasiswa **tidak telat kuliah**. Mahasiswa login dengan akun Google, mengisi profil, alamat rumah dan kampus, jadwal kuliah, durasi rutinitas pagi (mandi, sarapan, bersiap), dan lama perjalanan. Setiap durasi bisa diisi **manual** (menit) atau **diukur lewat mode Uji** (stopwatch, akurat setelah 3 kali). Dari data itu aplikasi menghitung jam bangun dan jam berangkat untuk **kelas pertama setiap hari**, lalu memasang **alarm Android** yang tetap bunyi walau aplikasi ditutup. Detail: `docs/PRD.md`.

## 3. Stack (sudah final)

| Bagian | Pilihan | Catatan |
|---|---|---|
| Aplikasi | **Android native, Kotlin, Jetpack Compose, Material 3** | minSdk 26, targetSdk = terbaru stabil |
| Arsitektur app | MVVM sederhana: `Screen` (Compose) → `ViewModel` (StateFlow `UiState`) → `Repository` → (`Api` + `Room`) | **Tanpa Hilt/Koin.** Pakai `AppContainer` manual (lihat ARCHITECTURE §3.2) |
| Jaringan | Retrofit + OkHttp + kotlinx.serialization | |
| Lokal | Room (cache + antrian sinkron), DataStore Preferences (token, pengaturan) | |
| Login | Credential Manager + Google ID (`androidx.credentials`, `googleid`) | Kirim `id_token` ke backend |
| Alarm | `AlarmManager.setAlarmClock()` + BroadcastReceiver + notifikasi full-screen | lihat skill `android-alarm` |
| Background | WorkManager (sinkron data uji) | |
| Backend | **Laravel 13 (PHP 8.4)**, API-only, **Sanctum** (token) | |
| Verifikasi Google | `firebase/php-jwt` + JWKS Google (di-cache) | tanpa `google/apiclient` (terlalu berat) |
| Database | **MariaDB 11.4 LTS** | Laravel driver `mariadb` |
| Test backend | PHPUnit (Feature test) + SQLite in-memory | |
| Test app | JUnit untuk logika murni (`domain/`), tanpa test UI dulu | |
| Deploy backend | Docker Compose (`nginx` + `php-fpm` + `mariadb`) **atau** Laragon | lihat `docs/DEPLOY.md` |
| Distribusi | APK release yang ditandatangani (sideload) | lihat `docs/DEPLOY.md` |

## 4. Struktur repo

```
campusmart/
├── AGENTS.md
├── .opencode/skills/          # skill opencode (baca yang relevan sebelum task)
├── docs/                      # PRD, ARCHITECTURE, API, DESIGN, SPRINT_PLAN, DEPLOY, PROGRESS, DECISIONS, REVIEW_LEGACY
├── legacy/                    # prototipe web lama (read-only)
├── backend/                   # proyek Laravel
├── android/                   # proyek Android Studio (Gradle, Kotlin DSL)
├── docker/                    # nginx.conf, php.ini, Dockerfile php
├── compose.yaml               # stack produksi/dev backend
└── .gitignore
```

## 5. Perintah standar

| Perintah | Dijalankan dari | Fungsi |
|---|---|---|
| `php artisan test` | `backend/` | semua test backend |
| `php artisan test --filter=NamaTest` | `backend/` | satu test |
| `./vendor/bin/pint --test` | `backend/` | cek format PHP |
| `php artisan migrate:fresh --seed` | `backend/` | reset DB dev |
| `docker compose up -d --build` | root | backend + DB di Docker |
| `docker compose exec app php artisan migrate --force` | root | migrasi di Docker |
| `./gradlew testDebugUnitTest` | `android/` | test logika app |
| `./gradlew assembleDebug` | `android/` | build APK debug |
| `./gradlew lintDebug` | `android/` | lint Android |

Kalau mesin tidak punya Android SDK, tulis di laporan: "build Android tidak bisa diverifikasi di mesin ini", jangan pura-pura sukses.

## 6. Definition of Done (per task)

- [ ] Semua AC task terpenuhi.
- [ ] Perintah verifikasi task dijalankan dan lulus (tempel ringkasan output di laporan).
- [ ] Tidak ada warna/ukuran hardcode di Compose (pakai token `CsTheme`), tidak ada string UI hardcode (pakai `strings.xml`).
- [ ] Endpoint baru punya Feature test (sukses, validasi gagal, user lain tidak bisa akses).
- [ ] `docs/PROGRESS.md` dicentang + catatan singkat.
- [ ] Satu commit, format Conventional Commits dengan ID task: `feat(auth): S1-03 verify google id token`.

## 7. Skill yang tersedia

Baca skill yang cocok **sebelum** menulis kode:

| Skill | Kapan dipakai |
|---|---|
| `cs-task-loop` | Setiap task (cara kerja langkah demi langkah) |
| `cs-laravel-endpoint` | Menambah migrasi/model/endpoint Laravel |
| `cs-compose-screen` | Membuat atau mengubah layar Compose |
| `cs-design-system` | Semua pekerjaan UI (warna, font, komponen, larangan "AI slop") |
| `cs-time-engine` | Hitung rencana pagi, estimator mode Uji, timer |
| `cs-android-alarm` | AlarmManager, notifikasi, izin, boot receiver |

## 8. Hal yang sering salah (baca!)

- Waktu: semua jam disimpan sebagai `TIME` lokal (`HH:MM`) + `users.timezone` (default `Asia/Jakarta`). Timestamp uji disimpan **UTC** (`DATETIME`/`Instant`). Jangan tulis "WIB" hardcode: tampilkan singkatan zona dari `users.timezone` (WIB/WITA/WIT).
- Hari: pakai **ISO** 1 = Senin … 7 = Minggu, di DB dan di app. Jangan pakai `getDay()` gaya JavaScript.
- Timer uji **tidak** menghitung detik di memori. Simpan `started_at`; durasi = `ended_at - started_at`.
- Alarm dihitung dari **kelas pertama hari itu**, bukan dari satu jam global. Hari tanpa kelas = tanpa alarm.
- Backend: setiap query data milik user **wajib** lewat relasi user (`$request->user()->classSessions()`), jangan `ClassSession::find($id)`.
