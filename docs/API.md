# API — CampuSmart v1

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
Proses: verifikasi token (ARCHITECTURE §7) → cek `ALLOWED_EMAIL_DOMAINS` (kalau diisi) → cari user by `google_sub`; kalau tidak ada buat user + `profiles` kosong + `user_settings` default + 3 `routine_activities` bawaan + `commute_options` motorcycle (primary, 30 mnt) → update `last_login_at`, `name`, `avatar_url` → buat token Sanctum `android:<device_name>`.

Response 200:
```json
{ "data": { "token": "1|abc...", "is_new_user": true, "user": { /* UserResource */ } } }
```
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
Body (semua opsional): `nickname` (2–40), `timezone` (enum 3 nilai), `profile.university` (wajib jika profile dikirim, ≤120), `profile.faculty`, `profile.major`, `profile.semester` (1–14). → 200 UserResource.

### `PATCH /api/me/onboarding`
`{ "step": "routine" }` — hanya boleh maju 1 langkah atau mundur; `done` hanya jika minimal 1 class_session ada. → 200 UserResource. Salah → 422.

### `PATCH /api/me/settings`
Field di `settings` (opsional semua, batas di ARCHITECTURE §2). → 200 `{ data: settings }`.

### `DELETE /api/me`
Body `{ "confirm": "HAPUS" }`. Hapus user + semua data (cascade) + semua token. → 204.

---

## Places

### `GET /api/places` → `{ data: [ {id, kind, label, address, building} ] }`
### `PUT /api/places/{kind}` (`kind` = `home`|`campus`, upsert)
Body: `label` (1–40), `address` (5–255), `building` (opsional, ≤80). → 200 place.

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

## Halaman web publik (Blade, bukan API)
- `GET /privacy` — kebijakan privasi (data apa yang disimpan, untuk apa, cara hapus).
- `GET /delete-account` — instruksi hapus akun (lewat app: Saya → Hapus akun; atau email admin).
- `GET /up` — healthcheck bawaan Laravel.
