# CampuSmart Kit

Paket dokumen untuk membangun CampuSmart v1 (Android native + Laravel API + MariaDB) dengan opencode.

## Isi

| File | Untuk siapa | Isi |
|---|---|---|
| `KICKOFF_PROMPT.md` | kamu | Prompt siap tempel untuk opencode |
| `AGENTS.md` | agent | Aturan kerja, stack final, struktur repo, perintah |
| `docs/PRD.md` | semua | Fitur, alur onboarding, mode Uji, alarm, rumus |
| `docs/ARCHITECTURE.md` | agent | Skema DB, struktur paket Android, alarm, aturan insight, keamanan |
| `docs/API.md` | agent | Kontrak endpoint + contoh JSON |
| `docs/DESIGN.md` + `docs/design/` | agent & kamu | Arah desain "Langit Subuh", token, komponen, mockup 6 layar |
| `docs/SPRINT_PLAN.md` | agent | ±50 task kecil dengan AC & perintah Cek |
| `docs/DEPLOY.md` | kamu | Docker, Laragon, Google Cloud, build & distribusi APK |
| `docs/REVIEW_LEGACY.md` | semua | Bug & masalah UI prototipe lama |
| `docs/PROGRESS.md`, `docs/DECISIONS.md` | agent | Checklist & log keputusan |
| `.opencode/skills/*/SKILL.md` | agent | 6 skill: task loop, Laravel, Compose, design, mesin waktu, alarm |
| `legacy/` | referensi | Prototipe lama, jangan diubah |

## Tips memakai model gratis
- **Satu sesi = satu task.** Model kecil cepat "lupa" kalau konteks panjang. Mulai sesi baru tiap task.
- Task paling sulit: `A4-01/A4-02` (mesin waktu), `A5-01` (timer), `A6-02/A6-03` (alarm), `B1-01` (verifikasi token). Pakai model terkuat yang kamu punya untuk task ini; sisanya model gratis biasanya cukup.
- Selalu jalankan **Prompt review** di akhir sprint dengan model yang berbeda dari yang menulis kode.
- Kalau model mulai mengarang (file/kolom baru yang tidak ada di docs), hentikan, `git restore .`, ulangi dengan prompt utama.

## Yang harus kamu lakukan sendiri (agent tidak bisa)
1. Google Cloud OAuth (Web client + Android client dengan SHA-1) — `docs/DEPLOY.md §4`.
2. Membuat keystore release dan menyimpannya aman — `DEPLOY.md §5`.
3. Daftar Android Developer Console (verifikasi developer) sebelum membagikan APK — `DEPLOY.md §6`.
4. Uji alarm di HP sungguhan — `DEPLOY.md §7`.
