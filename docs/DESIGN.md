# DESIGN — "Langit Subuh"

Sumber visual: `docs/design/mockup-langit-subuh.png` (lihat gambarnya sebelum membuat layar). File `.html` di folder yang sama adalah sumbernya, bisa dibuka di browser.

## 1. Ide besar

App ini dipakai jam 5 pagi, mata belum terbuka, buru-buru. Jadi:
- **Satu elemen khas: Pita Langit.** Rencana pagi digambar sebagai tumpukan pita, warnanya dari langit malam (bangun) ke langit terang (masuk kelas). Gradasinya punya arti: menunjukkan waktu. Ini satu-satunya tempat warna "ramai".
- **Sisanya tenang:** latar putih kebiruan, garis tipis, satu warna aksi (biru subuh). Tanpa gradient di tombol, tanpa bayangan ungu, tanpa emoji.
- **Angka jam = tokoh utama.** Besar, tebal, angka tabular (lebarnya sama, tidak "goyang" saat stopwatch berjalan).
- **Layar gelap untuk momen pagi** (Uji pagi, Alarm). Layar terang untuk mengatur (Jadwal, Rutinitas, Onboarding) yang dipakai malam/siang.

## 2. Token warna

| Token | Hex | Dipakai untuk |
|---|---|---|
| `malam` | `#1B2540` | Pita "Bangun", latar layar Uji & Alarm |
| `malam2` | `#24345A` | Pita "Mulai siap", gradasi alarm |
| `subuh` | `#2F4A78` | Pita "Berangkat", **warna aksi utama** (tombol primer, tab aktif, fokus) |
| `fajar` | `#5F7FB0` | Avatar, aksen sekunder |
| `pagi` | `#E9A75E` | Pita "Tiba", penanda "sekarang", tombol primer di layar gelap |
| `terang` | `#F8E2BE` | Pita "Kelas" |
| `kertas` | `#F4F6F9` | Latar layar terang |
| `permukaan` | `#FFFFFF` | Kartu, sheet |
| `garis` | `#DCE2EA` | Border 1px, divider |
| `tinta` | `#17202E` | Teks utama |
| `tinta2` | `#4E5A6B` | Teks sekunder (kontras ≥ 4.5:1 di `kertas`) |
| `tepat` / `tepatBg` | `#2E7D5B` / `#E3F1EA` | Status akurat/berhasil |
| `uji` / `ujiBg` | `#9A5B12` / `#FBEBD3` | Status mode Uji belum lengkap |
| `telat` / `telatBg` | `#B83A26` / `#F9E4DF` | Error, bentrok, peringatan |

**Mode gelap sistem:** v1 pakai skema terang untuk layar pengaturan dan skema gelap tetap untuk Uji & Alarm. Dynamic color (Material You) **dimatikan** supaya identitas tidak hilang.

Kotlin (`core/designsystem/Color.kt`):
```kotlin
object CsColors {
    val Malam = Color(0xFF1B2540); val Malam2 = Color(0xFF24345A); val Subuh = Color(0xFF2F4A78)
    val Fajar = Color(0xFF5F7FB0); val Pagi = Color(0xFFE9A75E); val Terang = Color(0xFFF8E2BE)
    val Kertas = Color(0xFFF4F6F9); val Permukaan = Color(0xFFFFFFFF); val Garis = Color(0xFFDCE2EA)
    val Tinta = Color(0xFF17202E); val Tinta2 = Color(0xFF4E5A6B)
    val Tepat = Color(0xFF2E7D5B); val TepatBg = Color(0xFFE3F1EA)
    val Uji = Color(0xFF9A5B12); val UjiBg = Color(0xFFFBEBD3)
    val Telat = Color(0xFFB83A26); val TelatBg = Color(0xFFF9E4DF)
}
```
Map ke `lightColorScheme(primary = Subuh, onPrimary = White, background = Kertas, surface = Permukaan, onSurface = Tinta, onSurfaceVariant = Tinta2, outline = Garis, error = Telat, ...)`.

## 3. Tipografi

Satu keluarga: **Plus Jakarta Sans** (font dibuat untuk identitas kota Jakarta, gratis OFL). File `.ttf` 400/500/600/700/800 di `app/src/main/res/font/` (unduh dari Google Fonts, jangan pakai downloadable fonts supaya jalan offline).

| Gaya | Ukuran/tinggi baris | Berat | Dipakai |
|---|---|---|---|
| `timeHero` | 84/84 sp, letterSpacing −3 | 800 | Stopwatch, jam alarm (96 sp di alarm) |
| `timeBand` | 30/34 sp, −1 | 800 | Jam di Pita Langit (baris pertama 38 sp) |
| `title` | 24/29 sp, −0.4 | 800 | Judul layar / pertanyaan onboarding |
| `heading` | 18/24 sp | 800 | Judul seksi ("Senin") |
| `bodyStrong` | 16/22 sp | 700 | Nama aktivitas, nama matkul |
| `body` | 15/22 sp | 400–600 | Teks biasa |
| `caption` | 13/18 sp | 500 | Info tambahan. **Minimal 12 sp, tidak ada yang lebih kecil.** |

Semua angka jam: `fontFeatureSettings = "tnum"`.

## 4. Bentuk & ruang

- Spasi kelipatan 4: `4, 8, 12, 16, 18 (padding layar), 24, 32`.
- Radius **berhierarki** (jangan satu radius untuk semua): Pita Langit & sheet 24, kartu 16, tombol 14, chip & segmented 8–10, avatar bulat.
- Kartu: putih + border `garis` 1dp, **tanpa shadow**. Shadow hanya di FAB.
- Target sentuh minimal 48dp. Tombol utama tinggi 52dp, di layar alarm 60dp.

## 5. Komponen (buat di `core/designsystem/`, prefix `Cs`)

| Komponen | Spesifikasi |
|---|---|
| `CsSkyPlan(plan: DayPlan, now: LocalTime?)` | 5 pita: Bangun (`malam`, teks putih, jam 38sp), Mulai siap (`malam2`), Berangkat (`subuh`), Tiba (`pagi`, teks `tinta`), Kelas (`terang`, teks `tinta`). Kolom: jam (lebar 112dp) / label / durasi kecil kanan. Garis `pagi` 2dp + pill "sekarang HH:MM" kalau `now` di antara bangun dan kelas, posisinya proporsional terhadap waktu. |
| `CsPrimaryButton` / `CsSecondaryButton` | Primer: isi `subuh` teks putih. Sekunder: putih, border `garis` 1.5dp, teks `subuh`. Di layar gelap: primer = `pagi` teks `tinta`; sekunder = transparan border putih 25%. Ada state loading (spinner menggantikan teks, lebar tetap). |
| `CsAccuracyChip(est: Estimate)` | `Manual` → putih border; `Belum diuji` / `Uji n/3` → `ujiBg`/`uji`; `Akurat, n data` → `tepatBg`/`tepat`. |
| `CsTrialDots(count: Int)` | 3 titik 10dp: terisi = sudah, kosong = belum; teks di kanan. |
| `CsMinuteStepper` | − [nilai "20 m"] +, langkah 5 menit, tekan lama = ulang. Ketuk angka = input angka. |
| `CsModeToggle` | Segmented 2 opsi "Manual" / "Uji". |
| `CsStepProgress(total=6, current)` | 6 bar 5dp. |
| `CsInsightCard` | Putih, garis kiri 4dp `pagi`, teks body. Tanpa ikon, tanpa judul. |
| `CsBanner(type)` | Peringatan di atas Beranda (izin alarm, offline): `telatBg` + tombol aksi teks. |
| `CsClassCard` | Kolom jam (mulai besar, selesai kecil) + nama + ruang. Kelas pertama hari itu: border `subuh` 2dp + caption "Kelas pertama, dasar alarm hari ini". |
| `CsEmptyState` | Satu kalimat apa yang kosong + satu tombol aksi. Tanpa ilustrasi. |

Ikon: **Material Symbols Rounded** (`androidx.compose.material:material-icons-extended` atau vektor dari fonts.google.com/icons). **Tidak boleh emoji.**

## 6. Layar (ringkas; lihat mockup)

| Layar | Latar | Catatan penting |
|---|---|---|
| Login | gradasi langit penuh (malam→subuh→pagi→terang) | Judul 38sp di bawah, satu tombol Google putih. |
| Onboarding 1–6 | `kertas` | Pertanyaan sebagai judul ("Berapa lama persiapan pagimu?"), progress 6 bar, tombol Kembali/Lanjut di bawah. Langkah 6 menampilkan `CsSkyPlan` untuk hari kuliah paling pagi + 3 insight + tombol "Aktifkan alarm". |
| Hari ini | `kertas` | Sapaan + kalimat konteks → `CsSkyPlan` → chip akurasi → 2 tombol → insight. Hari tanpa kelas: kartu "Hari ini bebas kelas" + rencana kelas berikutnya. |
| Jadwal | `kertas` | Strip 7 hari (hari tanpa kelas redup), daftar kelas, FAB "+ Tambah kelas" → bottom sheet form. |
| Rutinitas | `kertas` | Daftar aktivitas (stepper + mode + dots), seksi Perjalanan (moda utama), seksi Buffer. Ketuk aktivitas → sheet riwayat uji. |
| Uji pagi | `malam` | Nama aktivitas, stopwatch 84sp, perbandingan dengan perkiraan, antrean aktivitas, tombol Selesai/Lewati/Batalkan. |
| Uji perjalanan | `malam` | Sama, tombol "Sudah sampai". |
| Alarm | gradasi `malam`→`malam2` | Tanggal, jam 96sp, "Waktunya bangun"/"Waktunya berangkat", rencana singkat, tombol Matikan (60dp) dan Tunda 5 menit. |
| Saya | `kertas` | Profil, alamat, buffer, alarm, "Alarm tidak bunyi?", Keluar, Hapus akun (teks `telat`, paling bawah). |

## 7. Gaya tulisan

- Bahasa Indonesia santai-sopan, "kamu". Kalimat biasa, bukan huruf kapital semua.
- Tombol = kata kerja yang jelas: "Mulai uji pagi", "Selesai mandi", "Simpan kelas". Bukan "Submit", bukan "OK".
- Error menjelaskan apa yang salah + cara memperbaiki: "Jam selesai harus setelah jam mulai." bukan "Input tidak valid".
- Kosong = ajakan: "Belum ada kelas hari Senin. Tambah kelas pertamamu."

## 8. Larangan "AI slop" (cek sebelum menyelesaikan task UI)

- [ ] Tidak ada gradient di tombol, kartu, atau header (gradient **hanya** di Pita Langit, Login, Alarm).
- [ ] Tidak ada warna ungu/indigo (`#4f46e5`, `#6366f1`, dsb.).
- [ ] Tidak ada emoji sebagai ikon.
- [ ] Tidak ada chip/label jargon ("Algoritma Presisi", "Smart", "AI-powered").
- [ ] Tidak ada label HURUF KAPITAL di atas setiap judul.
- [ ] Angka yang sama (jam bangun) tidak diulang di lebih dari 1 tempat per layar.
- [ ] Tidak ada teks < 12sp.
- [ ] Tidak ada warna hex langsung di file layar: semua lewat `CsColors`/`MaterialTheme`.
- [ ] Animasi hanya sebagai respons aksi (buka sheet, centang selesai). Tidak ada animasi masuk di setiap kartu.

## 9. Aksesibilitas

- Kontras teks ≥ 4.5:1 (token sudah memenuhi; jangan pakai `tinta2` di atas `garis`).
- Semua ikon tanpa teks punya `contentDescription` Bahasa Indonesia.
- Stopwatch: `semantics { liveRegion = LiveRegionMode.Polite }` hanya di menit, bukan detik.
- Ukuran huruf sistem diperbesar 130% tidak memotong teks Pita Langit (uji di Preview `fontScale = 1.3f`).
