---
name: cs-design-system
description: Use for any CampuSmart UI work — colors, typography, components, copywriting and the anti "AI slop" checklist for the Langit Subuh design.
---

# Design system "Langit Subuh"

Sumber lengkap: `docs/DESIGN.md` dan gambar `docs/design/mockup-langit-subuh.png`. **Buka gambarnya** sebelum membuat layar (kalau model kamu bisa melihat gambar).

## Inti dalam 6 kalimat
1. Elemen khas satu-satunya: `CsSkyPlan`, pita langit malam→terang yang menampilkan Bangun / Mulai siap / Berangkat / Tiba / Kelas.
2. Gradasi hanya di: Pita Langit, layar Login, layar Alarm. Di tempat lain warna datar.
3. Warna aksi = `CsColors.Subuh` (#2F4A78). Di layar gelap, tombol utama = `CsColors.Pagi` (#E9A75E) dengan teks `Tinta`.
4. Font tunggal Plus Jakarta Sans; jam selalu angka tabular, besar, tebal 800.
5. Kartu putih + border 1dp `Garis`, tanpa bayangan. Radius berhierarki: 24 / 16 / 14 / 8.
6. Teks Bahasa Indonesia santai, kalimat biasa, tombol = kata kerja ("Simpan kelas").

## Token cepat
`Malam #1B2540 · Malam2 #24345A · Subuh #2F4A78 · Fajar #5F7FB0 · Pagi #E9A75E · Terang #F8E2BE · Kertas #F4F6F9 · Permukaan #FFFFFF · Garis #DCE2EA · Tinta #17202E · Tinta2 #4E5A6B · Tepat #2E7D5B/#E3F1EA · Uji #9A5B12/#FBEBD3 · Telat #B83A26/#F9E4DF`

## Checklist sebelum menutup task UI (wajib semua ✓)
- [ ] Tidak ada gradient selain 3 tempat yang diizinkan.
- [ ] Tidak ada ungu/indigo, tidak ada emoji, tidak ada label HURUF KAPITAL.
- [ ] Tidak ada chip jargon ("Smart", "AI", "Presisi").
- [ ] Semua warna dari `CsColors`/`MaterialTheme`; semua teks dari `strings.xml`.
- [ ] Teks terkecil 12sp; target sentuh ≥ 48dp.
- [ ] Empty state = satu kalimat + satu tombol aksi.
- [ ] Error = apa yang salah + cara memperbaiki.
- [ ] Preview `fontScale = 1.3f` tidak memotong teks.
- [ ] Jam bangun tidak muncul lebih dari sekali di satu layar.

## Contoh copy
| Situasi | Tulis | Jangan |
|---|---|---|
| Tombol simpan kelas | "Simpan kelas" | "Submit", "OK" |
| Jadwal kosong | "Belum ada kelas hari Senin. Tambah kelas pertamamu." | "Data tidak ditemukan" |
| Error jaringan | "Tidak ada koneksi. Perubahan belum tersimpan." | "Error 500" |
| Uji kasar | "Uji 2/3, masih kasar" | "Confidence: LOW" |
| Izin alarm | "Alarm bisa telat karena izin belum diberikan." | "Permission denied" |
