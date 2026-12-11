# Prompt untuk opencode

## Persiapan (sekali)
1. Buat folder repo `campusmart/`, ekstrak isi kit ini ke dalamnya (sehingga ada `AGENTS.md`, `docs/`, `.opencode/skills/`, `legacy/`).
2. `git init && git add -A && git commit -m "chore: import campusmart kit"`.
3. Pastikan terpasang: PHP 8.4 + Composer (atau Docker), JDK 17+, Android Studio/SDK (untuk task `A*`).
4. Jalankan `opencode` di root repo.

## Prompt utama (pakai setiap sesi baru)

```
Baca AGENTS.md lalu skill cs-task-loop. Ambil task pertama yang belum dicentang di docs/PROGRESS.md dan kerjakan HANYA task itu sampai AC terpenuhi dan perintah Cek lulus. Baca skill lain yang disebut AGENTS.md §7 jika relevan dengan task. Jangan mengarang nama file, kolom, endpoint, atau warna yang tidak ada di docs. Setelah selesai: centang PROGRESS, commit dengan ID task, laporkan dengan format di cs-task-loop, lalu berhenti.
```

## Prompt kalau ingin task tertentu
```
Baca AGENTS.md dan skill cs-task-loop. Kerjakan task <ID> saja dari docs/SPRINT_PLAN.md dengan aturan yang sama.
```

## Prompt kalau sesi sebelumnya gagal/terputus
```
Baca AGENTS.md, docs/PROGRESS.md (termasuk bagian Blocker), lalu `git status` dan `git log -5`. Tentukan apakah task terakhir setengah jadi. Lanjutkan atau perbaiki task itu sampai Cek lulus, jangan mulai task baru.
```

## Prompt review (pakai model yang paling kuat yang kamu punya, tiap akhir sprint)
```
Kamu reviewer. Baca AGENTS.md, docs/SPRINT_PLAN.md bagian sprint <Sx>, dan `git diff <commit-awal-sprint>..HEAD`. Cari: (1) AC yang belum terpenuhi, (2) query tanpa scope user (IDOR), (3) warna/teks hardcode di Compose, (4) waktu yang salah zona/tengah malam, (5) PendingIntent tanpa FLAG_IMMUTABLE atau requestCode tidak tetap. Tulis temuan sebagai daftar task perbaikan "FIX-<Sx>-nn" di akhir docs/PROGRESS.md. Jangan ubah kode.
```
