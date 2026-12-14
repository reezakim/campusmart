# WEB-RUST-002 — CampusMart Web Feature Parity

## 1. Prinsip

Website harus memberi fungsi inti yang sama dengan Android, bukan hanya halaman publik atau prototipe. UI boleh menyesuaikan desktop/mobile, tetapi hasil CRUD, perhitungan, validasi, dan data yang tersimpan harus konsisten.

Semua fitur domain menggunakan Laravel PHP API existing melalui Laravel Rust BFF. Jangan membangun API bisnis kedua.

## 2. Feature inventory

Agent wajib audit screen Android, ViewModel, repository, DTO, API.md, dan backend route/controller untuk memastikan seluruh fitur terdaftar. Matrix berikut adalah minimum.

| Domain | Fungsi web yang harus tersedia | PHP API existing / catatan |
|---|---|---|
| Authentication | Google sign-in, logout, session persistence, error/unauthorized handling | `POST /api/auth/google`, `POST /api/auth/logout` |
| Onboarding | Wizard profil, universitas, lokasi rumah/kampus, jadwal, rutinitas, moda perjalanan, pengaturan | `GET/PATCH /api/me`, `PATCH /api/me/onboarding`, API modul terkait |
| Dashboard / Today | Rencana hari ini, kelas berikutnya, waktu persiapan/berangkat/bangun, insight, status setup | `GET /api/bootstrap`, data modul, kalkulasi sesuai `PlanCalculator.kt` |
| Profile | Nickname, timezone, universitas, fakultas, prodi, semester | `GET/PATCH /api/me` |
| University picker | Cari nama/NPSN, pagination, detail, fallback manual sesuai Android | `GET /api/universities`, detail/campuses |
| Places / Address | CRUD alamat rumah dan kampus, search Photon, pin map, manual coordinate, university linking | `GET /api/places`, `PUT /api/places/{kind}` |
| Schedule | Daftar mingguan, create/edit/delete kelas, warnings bentrok, SKS/time input | `GET/POST/PATCH/DELETE /api/class-sessions` |
| Routine | Aktivitas default/custom, enable/disable, reorder, manual/trial mode, durasi | `GET/POST/PATCH/DELETE /api/routine-activities` |
| Trial stopwatch | Start/stop activity trial, commute trial, history, keep/discard, sync | `GET /api/trials`, `POST /api/trials/batch`, `PATCH/DELETE /api/trials/{client_uuid}` |
| Commute options | Pilih moda, durasi manual, primary mode, update/delete | `GET/PUT/DELETE /api/commute-options` |
| Skip dates | Lihat tanggal libur/non-alarm, add/remove skip date | `GET/PUT/DELETE /api/skip-dates` |
| Settings | Arrive early, traffic buffer, wake grace, alarm toggles, route history opt-in, timezone, display preferences if stored | `PATCH /api/me/settings` + settings model |
| Morning habits | CRUD habits, daily check/uncheck, streak, weekly completion | `GET/POST/PATCH/DELETE /api/habits`, check/uncheck |
| Wake-up feedback | Submit planned vs actual wake time, history and delay | `GET/PUT /api/wakeup-feedbacks` |
| Route preview | Select origin/destination, transport, departure time, alternatives, route line, distance, duration, arrival, speed estimate and source labels | `POST /api/routes/plan` |
| Navigation | Map follows browser location while page is active, current route, next maneuver, remaining distance/time, off-route UX, stop session | Route plan API; browser Geolocation API; no guaranteed background tracking |
| Trip history | Start/complete/cancel trip, history list, opt-in, delete one/all | `GET/POST /api/route-trips/history`, `POST /api/route-trips`, complete/delete endpoints |
| Alarm planner | Preview wake/depart reminders, explain schedule, browser notification best-effort | Planning calculation mirrors Android; browser cannot guarantee exact alarm in closed tab |
| Account | Logout, delete account confirmation, privacy and data deletion explanation | `DELETE /api/me`; public `/privacy`, `/delete-account` |

If actual latest Android UI has more features than this table, add them to the parity matrix; do not omit them silently.

## 3. Responsive information architecture

### Desktop (>= 1024 px)

- Persistent sidebar with CampusMart identity and primary navigation.
- Main content area with top bar, title, contextual actions, profile menu.
- Dashboard uses responsive cards and weekly planner.
- Map page can use split view: map + route/details panel.

### Tablet (768–1023 px)

- Collapsible sidebar or compact navigation.
- Forms and maps remain usable without horizontal overflow.

### Mobile (<768 px)

- Compact top bar and bottom navigation matching Android's information hierarchy.
- Full-width forms and map.
- Touch targets at least 44x44 CSS px.
- Dialogs become bottom sheets/drawers where appropriate.
- Do not shrink desktop layout; intentionally adapt.

## 4. UX details by domain

### 4.1 Onboarding

- Continue/resume from backend `onboarding_step`.
- Do not duplicate users or create temporary duplicate profile data.
- University search must preserve NPSN leading zeros.
- Location form supports search result and manual pin, including no geocoder result.
- Do not fabricate university campus coordinate; a user-selected personal campus pin is stored through existing places API.
- Onboarding cannot mark done until API requirements are satisfied.

### 4.2 Schedule

- ISO weekday mapping: Monday=1 ... Sunday=7.
- Show schedule per week and grouped by day.
- Add/edit uses accessible time picker; API payload uses `HH:mm`.
- Show overlap warning returned by PHP; do not locally reject a valid class overlap.
- Delete dialog shows pending state and only closes after confirmed success.
- On API failure keep the form/dialog state and show Indonesian error.

### 4.3 Routine & trial

- Distinguish routine duration settings from morning habit tracker.
- Trial uses timestamps (`started_at`, `ended_at`) rather than incrementing seconds only in component state.
- Use UTC ISO-8601 timestamps for server trial payload; display using user timezone.
- Prevent duplicate submit and use idempotent client UUID as defined by API.
- If browser tab is backgrounded, resume UI from stored start timestamp; do not claim a guaranteed browser background timer.

### 4.4 Planner parity

- Read Android `PlanCalculator.kt`, `Estimator.kt`, relevant models and route ETA integration before implementation.
- Build cross-platform test cases for the same inputs.
- Handle first class per ISO weekday, skip dates, activity enabled/disabled, commute mode/manual/trial estimate, arrive early, traffic buffer, wake grace, no class, date rollover, and `tooEarly`.
- Preserve labels that distinguish manual estimate, tested estimate, routing baseline, and personal historical estimate.
- Never label baseline route ETA as live traffic.

### 4.5 Route and navigation

- Use `POST /api/routes/plan`; web must not call Valhalla directly from the browser.
- Decode/convert route polyline using correct precision from API contract; do not assume polyline5 if backend returns polyline6.
- Draw main and alternatives with clear differentiation and accessible selected-route state.
- Show mode-specific route and warnings returned by backend.
- Live location requested only when user enters active navigation and grants permission.
- Watch geolocation only while navigation view is active; handle denied, unavailable, stale, and low-accuracy fixes.
- Use `maneuvers[]` for next turn and route step details.
- Off-route detection should use documented thresholds/hysteresis; do not re-route on one noisy GPS point.
- User can end navigation and stop location watcher immediately.
- No raw GPS trace persistence unless the backend contract and explicit informed consent are changed; existing route-trip flow stores summaries only.

### 4.6 Alarm planner

- Show planned wake/depart times and reasons/inputs.
- Offer browser notification opt-in where supported, with honest limitation text.
- Never show “alarm guaranteed” on web.
- Android remains the only platform with the existing persistent exact alarm implementation.

## 5. Cross-platform design system

- Inspect `android/app/src/main/java/.../core/designsystem` and actual screenshots/styles before creating web tokens.
- Reuse visual identity: typography, spacing rhythm, semantic colors, surface levels, cards, corner radii, icon semantics.
- Translate tokens to CSS variables/Tailwind theme. Do not copy Compose components mechanically.
- Avoid generic dashboard template/AI-generated visual clutter.
- Use consistent Indonesian UI copy.
- All forms must have labels, keyboard navigation, visible focus, aria semantics, validation and loading/error/empty states.

## 6. Data consistency rules

- Every mutation goes to canonical PHP API.
- After mutation, update Inertia props/client cache from confirmed API response; don't optimistic-delete irreversibly.
- A browser refresh must show persisted data.
- Android changes must be visible after Android sync/bootstrap or browser refresh; web changes must be visible after Android sync/bootstrap.
- No domain database table in Rust.
- No fake local-only records presented as saved.

## 7. Acceptance criteria

A feature is only marked parity-complete when:

1. User can perform the same underlying task on web as Android.
2. Request reaches expected PHP API endpoint.
3. Data persists and is returned after refresh.
4. Errors and authorization are handled.
5. Mobile and desktop layouts work.
6. Tests cover happy path, validation failure, loading/empty state where applicable, unauthorized and cross-user isolation through backend tests.
7. Platform-only limitations (alarm/background GPS) are explicitly communicated.
