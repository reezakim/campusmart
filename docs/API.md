# API — CampuSmart (v1 & v2)

Base: `/api`. Semua request & response JSON (`Accept: application/json`). Auth: `Authorization: Bearer <sanctum_token>` kecuali disebut **publik**.

## Konvensi

- Waktu lokal: `"HH:MM"` (string). Tanggal: `"YYYY-MM-DD"`. Timestamp: ISO-8601 UTC `"2026-12-11T22:05:13Z"`.
- Hari: integer ISO 1–7.
- Respons sukses: `{ "data": ... }`. List: `{ "data": [ ... ] }`.
- Error validasi (422, format bawaan Laravel):
  ```json
  { "message": "Jam selesai harus setelah jam mulai.", "errors": { "end_time": ["Jam selesai harus setelah jam mulai."] } }
  ```
- Error lain: `{ "message": "..." }` dengan status 401 / 403 / 404 / 429 / 500. Pesan dalam Bahasa Indonesia (file `lang/id/validation.php`).
- Data milik user lain → **404** (bukan 403), supaya tidak bocor keberadaan data.

---

## Auth

### `POST /api/auth/google` — publik, rate limit 10/menit/IP
Request:
```json
{ "id_token": "eyJ...", "device_name": "Pixel 7" }
```
Proses: verifikasi token (ARCHITECTURE §7) → cek `ALLOWED_EMAIL_DOMAINS` (kalau diisi) → cari user by `google_sub` (atau tautkan ke user dengan `email` sama bila sudah mendaftar lewat email/password); kalau tidak ada buat user + `profiles` kosong + `user_settings` default + 3 `routine_activities` bawaan + `commute_options` motorcycle (primary, 30 mnt) → update `last_login_at`, `name`, `avatar_url` → buat token Sanctum.

Response 200:
```json
{ "data": { "token": "1|abc...", "is_new_user": true, "user": { /* UserResource */ } } }
```

### `POST /api/auth/register` — publik, rate limit 10/menit/IP
Request: `{ "name": "Dina", "email": "dina@example.com", "password": "...", "password_confirmation": "...", "device_name": "CampusMart Web" }`.
Validasi Bahasa Indonesia (`name` 2–80, `email` unik, `password` min 8 & konfirmasi cocok), patuh pada `ALLOWED_EMAIL_DOMAINS` (403 jika di luar domain). Membuat user + seluruh default yang sama dengan login Google. Response **201** dengan `{ "data": { "token", "is_new_user": true, "user" } }` (`password` tidak pernah dikembalikan).

### `POST /api/auth/login` — publik, rate limit 10/menit/IP
Request: `{ "email": "dina@example.com", "password": "...", "device_name": "CampusMart Web" }`.
Jika email terdaftar hanya via Google (`password = null`) → 422 dengan pesan agar masuk lewat Google. Jika cocok → 200 dengan `{ "data": { "token", "is_new_user": false, "user" } }`.
Error: 422 `id_token` kosong; 401 "Login Google gagal. Coba lagi."; 403 "Gunakan email kampus kamu." (domain ditolak).

### `POST /api/auth/logout`
Hapus token saat ini. 204.

---

## Me & onboarding

### `GET /api/me`
```json
{ "data": {
  "id": 7, "email": "dina@gmail.com", "name": "Dina Pratiwi", "nickname": "Dina",
  "avatar_url": "https://...", "timezone": "Asia/Jakarta", "onboarding_step": "schedule",
  "profile": { "university": "UIN Bandung", "faculty": null, "major": "Informatika", "semester": 3 },
  "settings": { "arrive_early_minutes": 10, "traffic_buffer_minutes": 0, "wake_grace_minutes": 5,
                "wake_alarm_enabled": true, "depart_alarm_enabled": true, "depart_reminder_enabled": true }
} }
```

### `PATCH /api/me`
Body (semua opsional): `nickname` (2–40), `timezone` (enum 3 nilai), `profile.university_id` (opsional, FK `universities.id`; jika diisi server otomatis mengisi `profile.university` dari nama kanonik katalog), `profile.university` (wajib jika `university_id` tidak diisi, ≤180), `profile.faculty`, `profile.major`, `profile.semester` (1–14). → 200 UserResource (memuat `profile.university_id`).

### `PATCH /api/me/onboarding`
`{ "step": "routine" }` — hanya boleh maju 1 langkah atau mundur; `done` hanya jika minimal 1 class_session ada. → 200 UserResource. Salah → 422.

### `PATCH /api/me/settings`
Field di `settings` (opsional semua, batas di ARCHITECTURE §2). → 200 `{ data: settings }`.

### `DELETE /api/me`
Body `{ "confirm": "HAPUS" }`. Hapus user + semua data (cascade) + semua token. → 204.

---

## Places

### `GET /api/places` → `{ data: [ {id, kind, label, address, building, lat, lng, coordinate_source, university_id, university_campus_id} ] }`
### `PUT /api/places/{kind}` (`kind` = `home`|`campus`, upsert)
Body: `label` (1–40), `address` (5–255), `building` (opsional, ≤80), `lat` (`-90..90`, wajib berpasangan dengan `lng`), `lng` (`-180..180`, wajib berpasangan dengan `lat`), `coordinate_source` (`manual_pin`|`photon`|`gps`|`catalog_campus`|`osm`|`manual`), serta khusus `campus`: `university_id` (opsional, FK `universities`) dan `university_campus_id` (opsional, FK `university_campuses` yang harus cocok dengan `university_id`). → 200 place.

---

## Class sessions

### `GET /api/class-sessions` → urut `day_of_week`, `start_time`
```json
{ "data": [ { "id": 3, "course_name": "Struktur Data", "day_of_week": 1, "start_time": "07:00",
              "end_time": "09:30", "room": "C-204", "lecturer": null, "sks": 3 } ] }
```
### `POST /api/class-sessions`
Body: `course_name` (1–120), `day_of_week` (1–7), `start_time` (HH:MM), `end_time` (HH:MM, > start) **atau** `sks` (1–6, end = start + sks×50 mnt jika `end_time` kosong), `room`, `lecturer` opsional.
Response 201: `{ "data": {...}, "warnings": [ { "type": "overlap", "with_id": 5, "message": "Bentrok dengan Kalkulus (07:30–09:10)." } ] }` — bentrok **tidak** menolak, hanya memperingatkan.
### `PATCH /api/class-sessions/{id}` — sama, semua opsional. 200 + `warnings`.
### `DELETE /api/class-sessions/{id}` — 204.

---

## Routine activities

### `GET /api/routine-activities` → urut `sort_order`
```json
{ "data": [ { "key": "shower", "label": "Mandi", "icon": "shower", "mode": "trial",
              "manual_minutes": 20, "is_enabled": true, "sort_order": 1 } ] }
```
### `POST /api/routine-activities` — custom: `label` (1–40), `icon` (enum ARCHITECTURE §2), `manual_minutes` (0–180). Server membuat `key = custom_<n>`. Maks 6 → 422 "Maksimal 6 aktivitas.". 201.
### `PATCH /api/routine-activities/{key}` — `label`, `icon`, `mode`, `manual_minutes`, `is_enabled`, `sort_order`. 200.
### `DELETE /api/routine-activities/{key}` — hanya `custom_*`; bawaan → 422 "Aktivitas bawaan cukup dimatikan.". Hapus juga trial terkait. 204.

---

## Commute options

### `GET /api/commute-options`
### `PUT /api/commute-options/{transport}` (upsert) — `mode`, `manual_minutes` (1–240), `is_primary` (bool). Jika `is_primary=true`, yang lain otomatis `false`. 200.
### `DELETE /api/commute-options/{transport}` — tidak boleh menghapus yang primary (422). 204.

---

## Trials

### `GET /api/trials?subject_type=activity&subject_key=shower&limit=20`
Urut `ended_at` desc.
```json
{ "data": [ { "client_uuid": "6f1c...", "subject_type": "activity", "subject_key": "shower",
              "started_at": "2026-12-10T22:01:00Z", "ended_at": "2026-12-10T22:24:30Z",
              "duration_seconds": 1410, "status": "kept" } ] }
```
### `POST /api/trials/batch` — idempotent by `client_uuid`
Body: `{ "trials": [ { client_uuid, subject_type, subject_key, started_at, ended_at, status } ] }` (1–50 item).
Validasi per item: `ended_at > started_at`, durasi 60 dtk – 3 jam (di luar itu disimpan dengan `status=discarded`), `subject_key` harus ada milik user.
Response 200: `{ "data": { "saved": ["uuid1"], "duplicates": ["uuid2"], "rejected": [ { "client_uuid": "uuid3", "message": "..." } ] } }`.
### `PATCH /api/trials/{client_uuid}` — `{ "status": "discarded" | "kept" }`. 200.
### `DELETE /api/trials/{client_uuid}` — 204.

---

## Skip dates

### `GET /api/skip-dates?from=2026-12-01` → `{ data: ["2026-12-15"] }`
### `PUT /api/skip-dates/{date}` — 204 (idempotent). `DELETE /api/skip-dates/{date}` — 204.

---

## Bootstrap (dipakai app untuk isi cache sekali jalan)

### `GET /api/bootstrap`
```json
{ "data": {
  "user": { /* /api/me */ },
  "places": [...], "class_sessions": [...], "routine_activities": [...],
  "commute_options": [...], "trials": [ /* 30 terakhir per subject, status kept */ ],
  "skip_dates": [ /* 60 hari ke depan */ ]
} }
```

---

## Universities (V2 catalog, read-only, auth:sanctum, throttle:120,1)

### `GET /api/universities?q={query}&province={province}&type={institution_type}&per_page=20&page=1`
- `q` (opsional, maks 100): jika dikirim, wajib ≥2 karakter bermakna setelah normalisasi (`University::normalizeName`). Mencocokkan exact `npsn` (string, mempertahankan leading zero), `normalized_name`, `province`, dan `regency`.
- `province` (opsional, maks 80): filter exact nilai provinsi kanonik (34 provinsi).
- `type` (opsional): filter exact `institution_type` aktual (`Sekolah Tinggi`, `Universitas`, `Akademi`, `Institut`, `Politeknik`, `Akademi Komunitas`).
- `per_page` (opsional, integer `1..50`, default `20`), `page` (opsional, integer `>=1`, default `1`).
- Urutan: exact NPSN → exact nama → prefix nama → partial nama → provinsi/kabupaten, lalu `name ASC, id ASC`.
- Tidak mengembalikan `source_metadata` maupun kolom spreadsheet mentah.
```json
{
  "data": [
    { "id": 4250, "npsn": "001058", "name": "Universitas Teuku Umar", "institution_type": "Universitas",
      "institution_group": "Negeri", "province": "Prov. Aceh", "regency": "Kab. Aceh Barat",
      "accreditation_status": "Baik Sekali" }
  ],
  "meta": { "current_page": 1, "per_page": 20, "total": 1, "last_page": 1 }
}
```

### `GET /api/universities/{university}`
Mengembalikan field aman universitas ditambah `"campuses": [...]` (`[]` bila belum ada kampus fisik terverifikasi). 404 jika tidak ditemukan.

### `GET /api/universities/{university}/campuses`
Mengembalikan `{ "data": [ ... ] }` daftar kampus fisik terverifikasi milik universitas tersebut (`[]` bila kosong). 404 jika universitas tidak ditemukan.

---

## Morning Habits & Wake-up Feedback (V2, terpisah dari kalkulasi alarm)

### `GET /api/habits?date=YYYY-MM-DD`
Mengembalikan checklist kebiasaan pagi milik user (auto-seed 4 kebiasaan bawaan bila belum ada), statistik 7 hari (`current_streak`, `best_streak`, `weekly_completion_rate`, `weekly_days`), `today_wakeup_feedback`, dan `recent_wakeup_feedbacks` (7 terakhir).

### `POST /api/habits` / `PATCH /api/habits/{id}` / `DELETE /api/habits/{id}`
CRUD kebiasaan pagi milik user (maks 12 item; akses milik user lain → 404).

### `PUT /api/habits/{id}/check/{date}` & `DELETE /api/habits/{id}/check/{date}`
Idempotent menandai/membatalkan kebiasaan selesai pada tanggal `YYYY-MM-DD` → 204.

### `GET /api/wakeup-feedbacks?limit=14` & `PUT /api/wakeup-feedbacks/{date}`
Body PUT: `planned_wake_at` (ISO-8601), `actual_wake_at` (ISO-8601), `note` (opsional, ≤160). Server menghitung `delay_minutes` bertanda (`actual - planned`, batas ±720 menit). → 200 WakeupFeedbackResource.

---

## Route Planning & Personal Trip History (V2 Route, auth:sanctum)

### `PATCH /api/me/settings` (tambahan field)
- `route_history_opt_in` (boolean, default `false`): izin eksplisit pengguna untuk menyimpan ringkasan durasi perjalanan guna melatih ETA pribadi.

### `POST /api/routes/plan` (`throttle:30,1`)
Gateway privat backend menuju instance **Valhalla** self-hosted (client Android tidak mengakses engine routing secara langsung).
Body:
```json
{
  "origin": { "lat": -6.9312, "lng": 107.7175 },
  "destination": { "lat": -6.8914, "lng": 107.6106 },
  "transport_mode": "motorcycle",
  "depart_at": "2026-12-14T06:30:00+07:00",
  "alternatives": 2
}
```
- `transport_mode`: `motorcycle` (Valhalla `motor_scooter`), `car` (`auto`), `bicycle` (`bicycle`), `walking` (`pedestrian`). Tidak ada fallback diam-diam `motorcycle → car`.
- Respons 200 berisi `routes[]` (`route_id`, `is_primary`, `route_fingerprint`, `transport_mode`, `costing_profile`, `distance_meters`, `duration_seconds`, `baseline_duration_seconds`, `average_speed_kmh`, `arrival_at`, `polyline6`, `maneuvers[]`, `has_toll`, `has_highway`, `has_ferry`, `estimate_source` = `routing_baseline` | `historical_personal`, `sample_count`, `historical_median_seconds`, `historical_p80_seconds`, `warnings[]`), `region_label`, `computed_at`, `expires_at`, dan `live_traffic_available: false`.
- Bila engine routing belum aktif/timeout/error: mengembalikan `503` aman dalam Bahasa Indonesia tanpa log koordinat.

### `GET /api/route-trips/history?limit=30`
Mengembalikan daftar ringkasan perjalanan milik user (tanpa jejak GPS mentah).

### `POST /api/route-trips`
Memulai sesi perjalanan (`transport_mode`, `route_fingerprint`, `origin_place_id`, `destination_place_id`, `origin_label`, `destination_label`, `planned_distance_meters`, `planned_duration_seconds`, `estimate_source`, `consent_for_eta`). → 201 `RouteTripResource`.

### `POST /api/route-trips/{id}/complete`
Menyelesaikan (`completed`) atau membatalkan (`cancelled`) perjalanan dengan `actual_duration_seconds` dan `consent_for_eta`. Akses milik user lain → 404.

### `DELETE /api/route-trips/{id}` & `DELETE /api/route-trips`
Menghapus satu riwayat atau seluruh riwayat perjalanan milik user (→ 204). Menghapus riwayat otomatis mengembalikan ETA ke `routing_baseline` bila sampel valid < 5.

## Halaman web publik (Blade, bukan API)
- `GET /privacy` — kebijakan privasi (data apa yang disimpan, untuk apa, cara hapus).
- `GET /delete-account` — instruksi hapus akun (lewat app: Saya → Hapus akun; atau email admin).
- `GET /up` — healthcheck bawaan Laravel.
