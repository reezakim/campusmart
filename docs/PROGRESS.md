# PROGRESS — CampuSmart

Centang task setelah AC terbukti. Tulis 1 baris catatan di bawahnya.

## Blocker
_(kosong)_

## Task

### S0 — Fondasi
- [ ] D0-01 Struktur repo
- [ ] B0-01 Proyek Laravel
- [ ] B0-02 Konfigurasi MariaDB
- [ ] D0-02 Docker Compose backend
- [ ] B0-03 Skema database
- [ ] B0-04 Model & relasi
- [ ] A0-01 Proyek Android
- [ ] A0-02 BuildConfig & network security
- [ ] A0-03 Design system
- [ ] A0-04 Komponen dasar
- [ ] A0-05 Kerangka app

### S1 — Login Google
- [ ] D1-01 Google Cloud setup (manual oleh manusia, agent hanya menulis panduan)
- [ ] B1-01 GoogleTokenVerifier
- [ ] B1-02 `POST /api/auth/google`
- [ ] B1-03 `GET /api/me`, `POST /api/auth/logout`
- [ ] A1-01 AuthRepository + Credential Manager
- [ ] A1-02 LoginScreen
- [ ] A1-03 Start routing & logout

### S2 — Onboarding profil & alamat
- [ ] B2-01 `PATCH /api/me` + `PATCH /api/me/onboarding`
- [ ] B2-02 Places `GET` + `PUT /api/places/{kind}`
- [ ] B2-03 `GET /api/bootstrap`
- [ ] A2-01 Room entities & BootstrapRepository
- [ ] A2-02 Onboarding host + langkah 1 "Kenalan"
- [ ] A2-03 Langkah 2 "Alamat"

### S3 — Jadwal kuliah
- [ ] B3-01 CRUD class sessions + deteksi bentrok
- [ ] A3-01 ScheduleRepository + ScheduleScreen
- [ ] A3-02 ClassEditSheet (tambah/edit/hapus)
- [ ] A3-03 Onboarding langkah 3

### S4 — Rutinitas, perjalanan, mesin waktu
- [ ] B4-01 Routine activities API
- [ ] B4-02 Commute options API + settings API
- [ ] A4-01 Domain model + Estimator (TDD)
- [ ] A4-02 PlanCalculator (TDD)
- [ ] A4-03 RoutineScreen
- [ ] A4-04 Onboarding langkah 4 & 5
- [ ] A4-05 `CsSkyPlan` + HomeScreen versi 1
- [ ] A4-06 Onboarding langkah 6 "Rencana pagimu"

### S5 — Mode Uji
- [ ] B5-01 Trials API (batch idempotent)
- [ ] A5-01 Timer engine
- [ ] A5-02 TrialSyncWorker
- [ ] A5-03 MorningTrialScreen
- [ ] A5-04 CommuteTrialScreen + tombol "Saya berangkat"
- [ ] A5-05 TrialHistorySheet

### S6 — Alarm
- [ ] A6-01 Izin & channel
- [ ] A6-02 AlarmScheduler
- [ ] A6-03 AlarmReceiver + AlarmActivity
- [ ] A6-04 BootReceiver & perubahan waktu
- [ ] A6-05 Skip date ("Lewati alarm besok")
- [ ] A6-06 AlarmHelpScreen

### S7 — Insight, pengaturan, akun
- [ ] A7-01 InsightEngine (TDD)
- [ ] A7-02 Home final
- [ ] A7-03 Saya / Pengaturan
- [ ] B7-01 + A7-04 Hapus akun
- [ ] B7-02 Halaman publik `/privacy` & `/delete-account`

### S8 — Rilis
- [ ] D8-01 Hardening backend
- [ ] D8-02 Backup DB
- [ ] A8-01 Signing & build release
- [ ] D8-03 (opsional) GitHub Actions build APK
- [ ] A8-02 Uji akhir
