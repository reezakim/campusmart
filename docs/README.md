# Dokumentasi CampuSmart

Indeks dokumentasi resmi proyek **CampuSmart** (v1, v2 Lokasi & Katalog Universitas, serta v2 Route & Navigasi).

## Dokumen Inti

| Dokumen | Deskripsi |
|---|---|
| [PRD.md](PRD.md) | Masalah, tujuan produk, alur onboarding/utama, rumus rencana pagi, dan ruang lingkup v1 & v2. |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Arsitektur Android + Laravel + MariaDB + Valhalla, skema tabel, Room v3, alarm engine, insight, dan keamanan. |
| [API.md](API.md) | Kontrak endpoint REST `/api/*`, validasi, format respons, autentikasi Sanctum, dan halaman publik (`/privacy`, `/delete-account`). |
| [DESIGN.md](DESIGN.md) | Sistem desain *Langit Subuh*, token warna/tipografi, dan panduan layar Compose. |
| [DEPLOY.md](DEPLOY.md) | Panduan deployment Docker produksi, backup & restore, provisioning Valhalla privat, Google OAuth, dan rilis APK. |
| [DECISIONS.md](DECISIONS.md) | Architecture Decision Records (ADR) keputusan teknis utama proyek. |
| [SPRINT_PLAN.md](SPRINT_PLAN.md) | Rencana pengerjaan bertahap dari S0–S8 hingga V2 & V2 Route. |
| [PROGRESS.md](PROGRESS.md) | Daftar progres yang sudah selesai beserta ringkasan hasil verifikasi terbaru. |
| [REVIEW_LEGACY.md](REVIEW_LEGACY.md) | Catatan audit prototipe web lama (`legacy/`) agar bug lama tidak terulang. |

## Spesifikasi Teknis V2

### Katalog Universitas, Peta & Kebiasaan Pagi
- [V2_LOCATION_AND_UNIVERSITY_SPEC.md](V2_LOCATION_AND_UNIVERSITY_SPEC.md) — spesifikasi katalog universitas, lokasi rumah/kampus, dan kebiasaan pagi.
- [V2_DATA_SOURCES.md](V2_DATA_SOURCES.md) — sumber data resmi perguruan tinggi (Kemdiktisaintek/PDDikti) & aturan validasi.
- [V2_PROVIDER_DECISION.md](V2_PROVIDER_DECISION.md) — pemilihan MapLibre, OpenFreeMap, OpenStreetMap, dan Photon (tanpa Google billing).
- [V2_EXECUTION_BACKLOG.md](V2_EXECUTION_BACKLOG.md) — backlog implementasi & acceptance criteria V2.

### Rute, Navigasi Visual & ETA Pribadi
- [V2_ROUTE_NAVIGATION_SPEC.md](V2_ROUTE_NAVIGATION_SPEC.md) — spesifikasi GPS presisi, gateway routing, UI peta rute, navigasi turn-by-turn, dan ETA pribadi.
- [V2_ROUTING_PROVIDER_DECISION.md](V2_ROUTING_PROVIDER_DECISION.md) — pemilihan Valhalla self-hosted (`motor_scooter`) dan guardrail privasi/operasional.
- [V2_ROUTE_EXECUTION_BACKLOG.md](V2_ROUTE_EXECUTION_BACKLOG.md) — backlog implementasi & acceptance criteria `V2-ROUTE-01` s.d. `V2-ROUTE-08`.
