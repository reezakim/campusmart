# WEB-RUST-003 — Authentication & API Bridge

## 1. Tujuan

Menghubungkan browser Vue/Inertia dengan API Laravel PHP existing secara aman. Laravel Rust menjadi Backend for Frontend (BFF). Browser tidak pernah menerima Sanctum personal access token PHP.

## 2. Existing authentication contract

API PHP saat ini mendokumentasikan:

`POST /api/auth/google`

Request:

```json
{
  "id_token": "<Google ID token>",
  "device_name": "CampusMart Web"
}
```

Success response berisi `data.token`, `data.is_new_user`, dan `data.user`. Endpoint logout adalah `POST /api/auth/logout` dan menghapus token aktif.

Jangan mengubah contract mobile yang sudah berjalan.

## 3. Login flow

1. Browser memuat Google Identity Services (GIS) menggunakan Web OAuth Client ID yang sah.
2. Pengguna memilih akun Google dan browser menerima Google ID token/credential.
3. Browser mengirim credential ke endpoint login Laravel Rust melalui HTTPS + CSRF sesuai kebijakan route.
4. Rust melakukan validasi awal format, rate limit web, dan mengirim `id_token` melalui internal HTTP ke PHP `POST /api/auth/google`, `device_name = CampusMart Web`.
5. PHP tetap memverifikasi signature, issuer, audience, expiry, email verification, dan allowed-domain policy sebagaimana existing AuthController.
6. PHP mengembalikan Sanctum token dan user resource.
7. Rust menyimpan token dalam **server-side session storage** yang aman. Token tidak dimasukkan ke Inertia props, HTML, JS bundle, browser storage, URL, browser cookie plaintext, atau log.
8. Rust memutar session ID setelah login dan mengembalikan cookie session opaque.
9. Rust mengambil/menampilkan user dan melanjutkan onboarding berdasarkan `onboarding_step`.

### Penting: rate limit dan source IP

PHP login endpoint sudah memiliki throttle 10 request/menit/IP. Karena request datang dari BFF, jangan membuat semua user tampak berasal dari satu IP backend atau mematikan throttle.

Audit trusted proxy chain. Jika perlu meneruskan IP browser, hanya percayai header proxy dari service internal yang dikenal dan hanya bila direct client tidak bisa memalsukan header tersebut. Tambahkan integration test untuk membuktikan spoofed `X-Forwarded-For` tidak bisa melewati throttle/identity controls. Jika ini tidak bisa dibuat aman, rancang endpoint web exchange khusus dengan policy/rate limiter yang eksplisit dan catat ADR; jangan bypass limit diam-diam.

## 4. Session requirements

Gunakan session native Laravel Rust sesuai dokumentasi versi yang dipin.

- Server-side session store persisten, bukan in-memory-only untuk production.
- Sanctum token disimpan server-side dan dilindungi dengan mekanisme framework yang didokumentasikan.
- Cookie: `HttpOnly=true`, `Secure=true` pada HTTPS, `SameSite=Lax` atau lebih ketat bila kompatibel.
- Cookie hanya mengandung session identifier/opaque session reference; jangan simpan bearer token mentah di cookie.
- Rotasi session ID saat login dan setelah perubahan privilege.
- Idle timeout dan absolute timeout dikonfigurasi.
- Logout memanggil PHP `POST /api/auth/logout` menggunakan token sesi, lalu menghapus session dan cookie walau API logout gagal (catat kegagalan tanpa token).
- Revoke token bila account deletion terjadi.
- Jangan menyimpan token Sanctum di `localStorage`, `sessionStorage`, IndexedDB, local JS state persisten, URL, atau Inertia shared props.

### Session store isolation

Jangan berbagi migration history Laravel Rust dan Laravel PHP. Bila Laravel Rust membutuhkan table sessions/cache/queue:

- Gunakan database atau table namespace khusus untuk infrastruktur web (contoh logical DB `campusmart_web`, atau nama tabel unik yang dikonfigurasi secara resmi).
- Jangan membuat tabel `users`, `profiles`, `class_sessions`, `places`, atau tabel domain lain di Rust.
- Pastikan session records dibersihkan sesuai expiry.
- Jangan memilih memory store sebagai solusi production.
- Jika driver/konfigurasi session yang didukung framework beta belum jelas, baca docs dan buat minimal proof-of-concept sebelum mengimplementasikan flow login lengkap.

## 5. BFF routes (web-side)

Rute internal web yang disarankan (nama bisa mengikuti konvensi project):

| Method | Web route | Tindakan |
|---|---|---|
| GET | `/login` | Render login page |
| POST | `/auth/google` | Terima GIS credential, exchange melalui PHP, buat session |
| POST | `/logout` | Revoke API token, destroy session |
| GET | `/app` | Load bootstrap/user, redirect onboarding atau dashboard |
| GET | `/app/...` | Render Inertia page sesuai modul |
| POST/PATCH/PUT/DELETE | `/web-api/...` atau action route per modul | Validasi UX, panggil PHP API melalui typed client |

Pilih URL yang konsisten dan tidak menimpa endpoint `/api/*` existing.

## 6. API client mapping

Rust BFF harus memanggil contract PHP yang tercantum di `docs/API.md` dan source `backend/routes/api.php`.

Minimum endpoint inventory:

- `GET /api/bootstrap`
- `GET/PATCH /api/me`
- `PATCH /api/me/onboarding`
- `PATCH /api/me/settings`
- `DELETE /api/me`
- `GET /api/places`, `PUT /api/places/{kind}`
- `GET/POST/PATCH/DELETE /api/class-sessions...`
- `GET/POST/PATCH/DELETE /api/routine-activities...`
- `GET/PUT/DELETE /api/commute-options...`
- `GET /api/trials`, `POST /api/trials/batch`, `PATCH/DELETE /api/trials/{client_uuid}`
- `GET/PUT/DELETE /api/skip-dates...`
- `GET /api/universities...`
- `GET/POST/PATCH/DELETE /api/habits...` and check/uncheck routes
- `GET/PUT /api/wakeup-feedbacks...`
- `POST /api/routes/plan`
- `GET/POST/DELETE /api/route-trips...` and complete action

Verify every path/method against active `routes/api.php`; this list is not permission to invent new API endpoints.

## 7. Error mapping

| PHP API status | Web behavior |
|---|---|
| 200/201 | Update props/state from confirmed response |
| 204 | Show success and refresh/invalidate relevant data |
| 401 | Destroy invalid session and redirect login; never retry protected action with no token |
| 403 | Show permission/allowed-domain error without leaking internals |
| 404 | Show not found; preserve backend's cross-user concealment behavior |
| 422 | Map `message` and `errors[field]` into Inertia form errors |
| 429 | Show localized rate-limit feedback and Retry-After where available |
| 5xx / network timeout | Keep form values, show retry message, do not assume mutation failed or retry blindly |

## 8. API client safety

- Base URL comes only from environment; never from request input.
- No arbitrary proxy URL, arbitrary method, arbitrary headers, or open relay.
- Restrict allowed methods and endpoint paths.
- Use per-request timeout and response size limits.
- Do not log credentials, token, personal address, precise coordinates, or raw route request payloads.
- Avoid automatic retry for non-idempotent actions.
- Preserve correlation IDs but strip Authorization.
- Avoid dumping upstream response bodies into user-facing 500 pages.
- Keep API response contract stable for Android.

## 9. Google OAuth config

- Use Google Identity Services official web client.
- The web client ID must be among accepted audiences in PHP token verifier; inspect current implementation before changing config.
- Do not expose Google client secret. Client ID is public configuration, not a secret.
- Update OAuth authorized JavaScript origins and redirect URIs only with explicit domain values from deployment config; do not invent production domain.
- Test invalid/expired token, wrong audience, unverified email, blocked domain, rate limiting, and successful existing/new user login.

## 10. Logout/account deletion

- Logout: PHP token revoke → Rust session destroy → cookie clear; if PHP unavailable, session must still be cleared and the UI report that server revoke could not be confirmed.
- Delete account: confirmation UX, call `DELETE /api/me` with `{ "confirm": "HAPUS" }`, then destroy web session regardless of outcome after handling response.
- Do not delete a local web session only while leaving an active token silently if PHP returned 500; log a safe operational alert and provide recovery guidance.

## 11. Security acceptance tests

- Sanctum token never appears in browser response, page props, HTML, source map, local/session storage, or logs.
- Session cookie has required flags in production configuration.
- CSRF mutation without valid token is rejected.
- Session rotates after login.
- Logout invalidates token and session.
- Cross-user data access remains blocked by PHP backend.
- BFF cannot be used as arbitrary URL proxy.
- 401/422/429/5xx are mapped correctly.
- Throttle is not disabled or widened without explicit tested ADR.
