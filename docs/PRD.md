# PRD — CampuSmart v1

## 1. Masalah

Mahasiswa sering telat kuliah pagi bukan karena malas, tapi karena **salah menebak durasi**: "mandi 10 menit" ternyata 22 menit, "ke kampus 20 menit" ternyata 35 menit di jam berangkat. Prototipe lama (`legacy/`) sudah menghitung mundur, tapi angkanya tebakan, alarm hanya bunyi kalau tab browser terbuka, dan jadwalnya tidak dipakai untuk alarm.

## 2. Tujuan v1

1. Mahasiswa bisa **login dengan Google** dan datanya tersimpan di server (pindah HP tidak hilang).
2. **Onboarding terpandu** sampai rencana pagi pertama jadi dalam ±3 menit.
3. Durasi rutinitas dan perjalanan bisa **manual** atau **diukur (mode Uji)**.
4. **Alarm Android** bangun dan berangkat, otomatis mengikuti kelas pertama tiap hari, tetap bunyi walau app ditutup atau HP restart.
5. **Ringkasan & rekomendasi** sederhana berbasis aturan (bukan AI).

### Ukuran sukses
- 80% user baru menyelesaikan onboarding.
- Setelah 2 minggu, selisih estimasi vs uji nyata < 5 menit untuk user yang memakai mode Uji.
- Alarm berbunyi tepat waktu (±1 menit) pada HP uji Android 10, 13, 14+.

## 3. Bukan tujuan v1 (jangan dibangun)

- Versi iOS, versi web untuk mahasiswa.
- Admin panel, multi-kampus, kelas bersama.
- Peta interaktif, routing otomatis (OSRM), lalu lintas real-time. (Kandidat v2, lihat §9.)
- Chatbot/AI. Rekomendasi cukup berbasis aturan.
- Login email/password. Hanya Google.

## 4. Persona

**Dina, 19, mahasiswa semester 3**, ngekos 6 km dari kampus, naik motor. Kelas paling pagi Senin 07:00. Sering bangun pakai 5 alarm, tetap telat karena sarapan dan cari parkir.

## 5. Alur utama

```
Buka app ──► Login Google ──► (user baru?) ──► Onboarding 6 langkah ──► Beranda "Hari ini"
                                  └──(lama)──────────────────────────────► Beranda
```

### 5.1 Login
- Satu tombol **"Masuk dengan Google"**. Di bawahnya satu kalimat nilai: "Tahu kapan harus bangun, bukan cuma kapan kelas mulai."
- Gagal (batal, tidak ada internet, akun Google tidak ada di HP): pesan jelas + tombol coba lagi. Jangan crash.
- Opsional konfigurasi server: `ALLOWED_EMAIL_DOMAINS` (mis. `student.uinsgd.ac.id`). Kalau diisi, email di luar domain ditolak dengan pesan "Gunakan email kampus kamu".

### 5.2 Onboarding (wajib, bisa dilanjutkan kalau app ditutup)
Langkah disimpan di `users.onboarding_step`. Progress bar 6 titik di atas. Tombol "Kembali" selalu ada; "Lewati" hanya di langkah 5 dan 6 (pakai default).

| # | Layar | Isi | Default/validasi |
|---|---|---|---|
| 1 | **Kenalan** | nama panggilan (prefill dari Google), universitas, prodi, semester (1–14), zona waktu (WIB/WITA/WIT, default dari HP) | nama 2–40 char, universitas wajib |
| 2 | **Alamat** | alamat tempat tinggal (teks), label ("Kos", "Rumah"), alamat kampus (teks), nama gedung utama opsional | wajib keduanya, 5–255 char |
| 3 | **Jadwal kuliah** | tambah kelas: nama matkul, hari, jam mulai, jam selesai (atau SKS → otomatis 50 mnt/SKS), ruangan | minimal 1 kelas; peringatan (bukan blok) kalau bentrok |
| 4 | **Rutinitas pagi** | 3 aktivitas bawaan: Mandi (20), Sarapan (15), Bersiap (10). Bisa ubah menit, matikan, tambah 1–3 aktivitas sendiri (mis. "Sholat Subuh"). Tiap aktivitas: mode **Manual** / **Uji** | 0–180 menit |
| 5 | **Perjalanan** | pilih moda utama (Motor, Mobil, Ojol, Angkot/Bus, KRL/Kereta, Jalan kaki, Sepeda) + menit perkiraan + mode Manual/Uji | 1–240 menit |
| 6 | **Rencana pagimu** | ringkasan: kelas paling pagi minggu ini, jam bangun & berangkat per hari kuliah, 3 rekomendasi pertama, tombol **"Aktifkan alarm"** (minta izin notifikasi + alarm tepat) | — |

Setelah langkah 6: `onboarding_step = done`.

### 5.3 Beranda "Hari ini"
- **Papan keberangkatan** (lihat DESIGN): baris BANGUN · MULAI SIAP · BERANGKAT · TIBA · KELAS dengan jam besar.
- Kalau hari ini tidak ada kelas: "Hari ini bebas kelas" + kelas berikutnya ("Besok Selasa 08:00, bangun 06:10").
- Kalau jam berangkat sudah lewat: tampilkan kelas berikutnya hari ini atau besok.
- Badge akurasi tiap durasi: `Manual`, `Uji 1/3`, `Uji 2/3`, `Akurat · 5 data`.
- Tombol cepat: **Mulai Uji Pagi** (kalau ada aktivitas mode Uji), **Saya berangkat** (mulai uji perjalanan).
- Toggle "Lewati alarm besok" (libur, dosen batal).

### 5.4 Mode Uji (inti fitur)
**Rutinitas pagi** — layar "Uji Pagi" berurutan:
1. Daftar aktivitas mode Uji muncul berurutan. Tombol besar **Mulai Mandi**.
2. Saat jalan: stopwatch besar + notifikasi berjalan (chronometer) di status bar, supaya bisa dihentikan dari notifikasi tanpa buka app.
3. **Selesai** → otomatis tawarkan aktivitas berikutnya. Bisa **Lewati** atau **Batalkan** (data dibuang).
4. Setelah semua: ringkasan "Mandi 23 mnt (perkiraanmu 20)".

**Perjalanan** — tombol **Saya berangkat** (mulai) → **Sudah sampai** (selesai). Dicatat per moda.

**Aturan estimasi** (detail di skill `cs-time-engine`):
- 0 data → pakai angka manual, badge "Belum diuji".
- 1–2 data → pakai **median** data uji, badge "Uji n/3 · masih kasar".
- ≥3 data → **median 5 data terakhir**, dibulatkan ke atas, badge "Akurat · n data".
- Data < 1 menit atau > 3 jam otomatis dibuang (kemungkinan lupa stop).
- Data > 2× estimasi saat ini → tanya "Simpan hasil ini? 47 menit jauh di atas biasanya." (Simpan / Buang).
- User bisa melihat & menghapus riwayat uji per aktivitas.

### 5.5 Alarm
- **Alarm bangun** di `wake_at` dan **alarm berangkat** di `depart_at`. Opsional **pengingat 10 menit sebelum berangkat** (notifikasi biasa, bukan alarm).
- Alarm tampil di atas layar kunci, bunyi nada alarm, tombol **Matikan** dan **Tunda 5 menit** (maks 2× tunda; tunda ke-3 disembunyikan).
- Alarm tetap jalan setelah HP restart, ganti jam/zona waktu, atau app di-update.
- Jika izin alarm tepat dicabut: banner merah di Beranda "Alarm bisa telat. Izinkan alarm tepat" + tombol ke pengaturan.
- Panduan khusus HP Xiaomi/Oppo/Vivo/Realme (penghemat baterai) di Pengaturan → "Alarm tidak bunyi?".

### 5.6 Ringkasan & rekomendasi (berbasis aturan)
Tampil di onboarding langkah 6 dan kartu "Insight" di Beranda (maks 3, urut prioritas). Aturan lengkap di `docs/ARCHITECTURE.md §6`. Contoh:
- "Senin paling berat: bangun 05:10 untuk kelas 07:00."
- "Mandi kamu rata-rata 23 menit, 3 menit lebih lama dari perkiraan. Sudah kami pakai."
- "Kamu belum menguji perjalanan. Coba tekan 'Saya berangkat' besok pagi."
- "Jumat kosong. Alarm tidak dipasang."

### 5.7 Profil & pengaturan
- Edit profil, alamat, zona waktu.
- Buffer: **Datang lebih awal** (default 10 mnt), **Cadangan macet** (default 0, satu angka saja), **Jeda bangun** (default 5 mnt: waktu dari alarm sampai benar-benar bangun).
- Toggle alarm berangkat, pengingat 10 menit.
- Keluar, **Hapus akun** (hapus semua data di server, konfirmasi ketik "HAPUS").

## 6. Rumus rencana pagi

```
kelas_pertama = kelas paling awal pada hari D (hari ISO)
tiba          = kelas_pertama.start - datang_lebih_awal
berangkat     = tiba - estimasi_perjalanan - cadangan_macet
mulai_siap    = berangkat - Σ estimasi aktivitas aktif
bangun        = mulai_siap - jeda_bangun
```
Kalau `bangun` jatuh sebelum 03:00 → peringatan "Terlalu pagi, cek lagi durasimu". Kalau sebelum 00:00 → jatuh di hari sebelumnya (alarm dipasang di tanggal sebelumnya).

## 7. Kebutuhan non-fungsional

- Bekerja offline untuk **membaca** rencana dan **alarm** (data di-cache di Room). Mengubah data butuh internet, kecuali hasil uji (diantre, disinkron nanti).
- Waktu respons API < 300 ms di server lokal.
- Data pribadi minimal: tidak menyimpan lokasi GPS di v1.
- Halaman **Kebijakan Privasi** dan **Hapus Akun** dapat diakses publik di backend (`/privacy`, `/delete-account`) — wajib untuk OAuth consent screen Google.

## 8. Perbaikan dari prototipe lama (wajib tidak terulang)
Lihat `docs/REVIEW_LEGACY.md`.

## 9. Ide & Ekstensi v2
- **Katalog Universitas & Peta Open-Source (sudah diimplementasikan di V2):** pencarian universitas resmi (4.303 PT), pemilihan titik rumah/kampus via MapLibre + OpenFreeMap + Photon, Morning Habit Tracker, Wake-up Feedback, dan Material 3 Time Picker (24h/12h/sistem).
- **Rute, Navigasi Visual Turn-by-Turn & ETA Pribadi (sudah diimplementasikan di V2 Route):**
  - Tab **Rute** menampilkan jalur jalan asli (Valhalla `polyline6`), alternatif rute, jarak, durasi, jam tiba, dan **kecepatan rata-rata estimasi** (`jarak / durasi`).
  - Label sumber estimasi bersifat jujur: `Estimasi rute` (baseline jaringan jalan OSM, tanpa klaim lalu lintas real-time) atau `Riwayat rute (N)` setelah minimal 5 perjalanan opt-in selesai (median untuk tampilan rute, P80 untuk kalkulasi alarm).
  - Navigasi visual aktif memakai foreground service dengan notifikasi persisten dan tombol "Akhiri navigasi"; kecepatan GPS hanya ditampilkan saat sinyal GPS akurat.
  - Riwayat perjalanan (`route_trips`) hanya menyimpan ringkasan durasi/jarak tanpa jejak GPS mentah dan dapat dihapus per item atau seluruhnya kapan saja.
- Kandidat lanjutan: geofence kampus, widget layar utama "Bangun 05:40 · Berangkat 06:25", statistik ketepatan tiba nyata vs jadwal.
