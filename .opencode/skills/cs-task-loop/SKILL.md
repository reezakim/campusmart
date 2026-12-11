---
name: cs-task-loop
description: Use at the start of every CampuSmart coding session — the step-by-step loop for picking one task from SPRINT_PLAN, implementing, verifying, updating PROGRESS and committing.
---

# Loop kerja satu task

Ikuti urutan ini. Jangan lompati langkah.

## 1. Orientasi (maks 5 menit)
1. Baca `AGENTS.md`.
2. Buka `docs/PROGRESS.md` → ambil **task pertama yang belum dicentang** (kecuali user menyebut ID lain). Kalau ada bagian "Blocker" yang belum selesai untuk task itu, baca dulu.
3. Baca blok task itu di `docs/SPRINT_PLAN.md`.
4. Baca dokumen yang disebut task (API.md, ARCHITECTURE.md §x, DESIGN.md §x) dan skill yang relevan.
5. Lihat file yang sudah ada di folder terkait (`ls`, baca 1–2 file contoh) supaya mengikuti pola yang ada.

## 2. Rencana singkat
Tulis di jawabanmu (bukan file) 3–7 baris: file yang akan dibuat/diubah, dan bagaimana AC akan dibuktikan. Kalau task terlalu besar (> ~8 file), pecah jadi sub-langkah dan tetap selesaikan semuanya dalam task ini.

## 3. Kerjakan
- Kalau task menyebut **TDD** atau ada tabel kasus: tulis test dulu, jalankan (harus gagal), baru implementasi.
- Ubah file seminimal mungkin. Jangan refactor bagian yang tidak terkait.
- Jangan menambah dependency yang tidak ada di AGENTS.md §3 tanpa catatan di DECISIONS.md.

## 4. Verifikasi
- Jalankan perintah **Cek** task. Baca outputnya sungguh-sungguh.
- Gagal → perbaiki → jalankan lagi **hanya bagian yang gagal**. Maks 3 putaran.
- Masih gagal → tulis di `docs/PROGRESS.md`:
  ```
  ## Blocker
  - <ID>: <perintah> gagal. Error: <potongan error 5-15 baris>. Sudah dicoba: <apa saja>.
  ```
  lalu berhenti dan laporkan.
- Task UI: jalankan checklist DESIGN.md §8.

## 5. Tutup
1. Centang task di `docs/PROGRESS.md` + 1 baris catatan (apa yang dibuat, cara mencoba).
2. Keputusan yang tidak tertulis di docs → `docs/DECISIONS.md`:
   ```
   ## <tanggal> <ID> <judul singkat>
   Konteks: ... Keputusan: ... Alasan: ...
   ```
3. `git add -A && git commit -m "<type>(<scope>): <ID> <ringkasan>"`. Pastikan `git status` tidak menampilkan file rahasia.
4. Laporan ke user (format):
   ```
   Selesai: <ID> <judul>
   Bukti: <perintah> → <ringkasan hasil>
   Catatan: <hal yang perlu diketahui / dicoba manual>
   Berikutnya: <ID task berikutnya>
   ```
5. **Berhenti.** Jangan mulai task berikutnya.

## Jika ragu
- Nama/kolom/endpoint tidak ada di docs → jangan mengarang; pilih yang paling konsisten dengan docs, catat di DECISIONS.
- Docs bertentangan → ikuti urutan sumber kebenaran di AGENTS.md §1.
- Perintah butuh sesuatu yang tidak ada (Android SDK, Docker, kredensial Google) → tulis di laporan, kerjakan bagian yang bisa, jangan pura-pura lulus.
