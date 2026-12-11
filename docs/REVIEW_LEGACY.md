# Review prototipe lama (`legacy/`)

Prototipe: 3 file (HTML/CSS/JS), semua data di `localStorage`. Dipakai sebagai referensi alur, **bukan** untuk disalin.

## Bug logika (wajib tidak terulang di v1)

| # | Masalah di legacy | Akibat | Aturan baru di v1 |
|---|---|---|---|
| L1 | Alarm memakai satu `classTime` global, bukan jadwal | Alarm bunyi di hari Minggu/libur, tidak ikut kelas pertama tiap hari | Rencana dihitung **per hari** dari kelas pertama hari itu. Hari tanpa kelas = tanpa alarm |
| L2 | `targets()`: kalau jam kelas lewat, pasang alarm "besok" tanpa cek besok ada kelas | Alarm salah hari | Cari **hari kuliah berikutnya** (maks 7 hari ke depan) |
| L3 | Buffer "Macet Pagi" dan "Jam Sibuk" sama-sama soal macet | Dihitung dobel (+20 mnt) | Satu angka **Cadangan macet** saja |
| L4 | Langkah "Bangun" durasinya 0 | Jam bangun = jam mulai mandi, tidak realistis | Ada **Jeda bangun** (default 5 mnt) |
| L5 | Rute OSRM selalu profil `driving`, lalu menimpa moda yang dipilih | Estimasi salah untuk KRL/jalan kaki | v1 tanpa OSRM; perjalanan manual/uji **per moda** |
| L6 | Alarm `setInterval` di tab browser | Tidak bunyi kalau tab ditutup/HP terkunci | `AlarmManager.setAlarmClock()` native |
| L7 | Zona waktu hardcode "WIB" | Salah untuk WITA/WIT | `users.timezone` |
| L8 | Hari pakai indeks 0–5 (Senin–Sabtu), Minggu tidak ada | Kelas hari Minggu tidak bisa | ISO 1–7 |
| L9 | Durasi rutinitas bisa diubah di 2 layar berbeda | Membingungkan, angka sama di 3 tempat | Satu sumber: layar Rutinitas |
| L10 | Presensi dikunci `subject+time` | Bentrok kalau nama sama | Pakai `class_session_id` (v2) |
| L11 | Kelas bentrok tidak dicek | Jadwal tumpang tindih tanpa peringatan | Peringatan bentrok saat simpan |
| L12 | Tidak ada akun | Data hilang kalau ganti HP/hapus cache | Login Google + MariaDB |

## Masalah UI ("AI slop")

- Indigo `#4f46e5` + gradient di **semua** tombol dan hero. Ini warna default template, jadi app terasa generik.
- Ikon emoji (🚿☕👕🏍) sebagai ikon utama: tidak konsisten antar HP, terlihat murahan.
- Chip jargon tanpa makna: "Algoritma Presisi", "Optimisasi Penyangga", "Hemat stres".
- Angka jam bangun yang sama muncul di 3 layar (Kalkulator, Kustom, Profil).
- Kartu putih + shadow ungu di semua tempat: tidak ada hierarki, semuanya sama penting.
- Terlalu banyak teks kecil abu-abu 10–11px: sulit dibaca jam 5 pagi.

Arah desain baru: `docs/DESIGN.md`.
