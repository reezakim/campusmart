# CampusMart Android Performance Audit

## Tujuan

Dokumen ini menambahkan workstream optimasi performa Android pada proyek CampusMart. Perangkat acuan pengguna adalah **Infinix Note 12 2023**. Tujuannya bukan sekadar mengurangi ukuran APK, tetapi membuat startup, navigasi layar, scroll, input, dialog peta, dan perpindahan state tetap responsif pada perangkat kelas menengah.

Audit statis ini dibuat dari source archive `campusmart-source(1).zip` yang diberikan pada 14 Desember 2026. Ini bukan hasil profiling runtime. Antigravity wajib memverifikasi setiap hipotesis dengan benchmark dan trace; jangan menyatakan penyebab pasti hanya dari inspeksi kode.

## 1. Temuan dari source saat ini

### P0 — Blocking read saat inisialisasi SessionStore

File:

- `android/app/src/main/java/id/campusmart/app/core/datastore/SessionStore.kt`
- `android/app/src/main/java/id/campusmart/app/AppContainer.kt`
- `android/app/src/main/java/id/campusmart/app/CampuSmartApp.kt`
- `android/app/src/main/java/id/campusmart/app/MainActivity.kt`

Temuan:

```kotlin
init {
    runBlocking { load() }
}
```

`CampuSmartApp.onCreate()` membuat `AppContainer`; `AppContainer` membuat `SessionStore`; constructor `SessionStore` menjalankan `runBlocking { dataStore.data.first() }`. Jalur ini terjadi ketika proses aplikasi sedang startup dan dapat menahan thread pemanggil (umumnya main thread pada `Application.onCreate`). Ini adalah risiko cold-start jank/blank startup yang paling konkret dari inspeksi statis.

Perbaikan wajib:

- Hilangkan `runBlocking` dari constructor/initialization path.
- Sediakan inisialisasi suspend/asinkron dan state readiness yang eksplisit.
- Tampilkan splash/loading state ringan sambil membaca session di coroutine IO.
- Tentukan start destination setelah session readiness tercapai; hindari race yang menganggap token kosong sebelum DataStore selesai dibaca.
- Pastikan `AuthInterceptor` tidak mengirim request sebelum session initialization selesai untuk jalur yang membutuhkan autentikasi. Jangan memblokir OkHttp interceptor dengan `runBlocking`.
- Pastikan alarm receiver/rescheduler tetap aman jika dipanggil sebelum session readiness; operasi lokal alarm tidak boleh menunggu network.
- Tambahkan test untuk fresh install, existing authenticated session, logged-out session, dan DataStore read failure.

Jangan mengubah perilaku logout, onboarding resume, token cache, atau alarm tanpa regression tests.

### P1 — Recompute planner pada Main dispatcher dari banyak Flow

File:

- `android/app/src/main/java/id/campusmart/app/feature/home/HomeViewModel.kt`
- `android/app/src/main/java/id/campusmart/app/domain/PlanCalculator.kt`
- `android/app/src/main/java/id/campusmart/app/domain/Estimator.kt`
- `android/app/src/main/java/id/campusmart/app/domain/InsightEngine.kt`

Temuan:

`HomeViewModel` mengoleksi beberapa Flow secara terpisah. Setiap collector memperbarui variabel lokal dan memanggil `recompute()`. Fungsi tersebut menghitung estimasi, membuat `PlanCalculator`, mencari rencana hari ini dan beberapa rencana berikutnya, serta menjalankan `InsightEngine.generate()`. Collector berjalan di `viewModelScope` tanpa dispatcher eksplisit, sehingga transformasi sinkron ini berpotensi berlangsung pada Main dispatcher.

Perbaikan yang disarankan setelah profiling:

- Gabungkan sumber state terkait menggunakan `combine` atau mekanisme setara agar snapshot input konsisten.
- Hitung planner/insights pada `Dispatchers.Default` jika trace membuktikan kerja CPU tersebut bermakna.
- Gunakan `mapLatest`/cancellation atau generation token agar hasil kalkulasi lama tidak menimpa hasil terbaru.
- Publikasikan satu immutable `HomeUiState` dari hasil perhitungan.
- Hindari memindahkan operasi Room/network ke Main; repository harus memakai suspend DAO/dispatcher yang sesuai.
- Jangan menambah dispatcher switching untuk kalkulasi trivial tanpa bukti bahwa ada frame deadline yang terlewati.

### P1 — MapLibre MapView adalah komponen berat dan sebaiknya benar-benar lazy

File:

- `android/app/src/main/java/id/campusmart/app/feature/location/MapLocationPickerDialog.kt`
- `android/app/src/main/java/id/campusmart/app/core/location/LocationConfig.kt`

Temuan:

MapLibre `MapView` dan style vector tile dibuat ketika dialog lokasi dipakai. Ini wajar, tetapi renderer native, style parsing, glyph/sprite, dan tile loading dapat meningkatkan CPU/RAM ketika map pertama kali dibuka, terutama jika device sedang melakukan pekerjaan lain.

Perbaikan yang disarankan:

- Jangan instantiate MapLibre pada startup atau layar yang tidak menampilkan peta.
- Pastikan hanya ada satu `MapView` untuk satu instance dialog.
- Audit lifecycle `onCreate/onStart/onResume/onPause/onStop/onDestroy`; pastikan tidak ada double-destroy, reference leak, atau callback yang menahan Activity.
- Lepas listener/callback ketika view dihancurkan.
- Jangan mengganti style atau reload source ketika hanya marker/camera yang berubah.
- Hindari menyimpan seluruh hasil map/feature ke Compose state bila hanya perlu koordinat terpilih.
- Pertimbangkan placeholder skeleton dan tampilkan map setelah area terlihat.
- Uji buka/tutup map 5–10 kali serta pantau PSS/native heap dan logcat.
- Jangan mengganti MapLibre sebelum ada trace yang menunjukkan renderer sebagai bottleneck.

### P2 — Timer Trial membangunkan coroutine setiap detik meski timer tidak aktif

File:

- `android/app/src/main/java/id/campusmart/app/feature/trial/TrialViewModel.kt`

Temuan:

Ada loop `while (true) { delay(1000); ... }`. Ketika `startedAt == null`, loop tetap bangun setiap detik lalu `continue`. Ini bukan bukti utama lag UI, tetapi merupakan pekerjaan periodik yang tidak diperlukan saat stopwatch tidak aktif dan dapat terus hidup selama ViewModel masih berada di back stack.

Perbaikan:

- Jalankan ticker hanya ketika `startedAt` non-null dan UI/flow memerlukan update.
- Gunakan `flatMapLatest`/job yang dibatalkan ketika timer berhenti, atau pola ticker yang lifecycle-aware.
- Simpan waktu mulai sebagai timestamp; jangan mengandalkan penambahan 1 detik per tick sebagai sumber waktu. Hitung elapsed dari `System.currentTimeMillis()` atau monotonic clock yang sesuai.
- Pastikan timer tetap akurat setelah process recreation dengan timestamp persisten.

### P2 — Compose state dan list identity perlu diaudit

File utama:

- `feature/home/HomeScreen.kt`
- `feature/routine/RoutineScreen.kt`
- `feature/schedule/ScheduleScreen.kt`
- `feature/onboarding/OnboardingScreen.kt`
- `feature/location/MapLocationPickerDialog.kt`

Temuan:

- Beberapa layar memiliki composable besar dan banyak section; ukuran file bukan penyebab langsung lag, tetapi membuat isolasi state dan profiling lebih sulit.
- `HomeScreen` mempunyai `LazyRow`/`LazyColumn` yang sebagian `items` belum memakai key eksplisit.
- State HomeViewModel berubah ketika beberapa Flow emit; ukur apakah perubahan state menyebabkan recomposition yang luas.

Perbaikan:

- Pecah composable berdasarkan batas state yang jelas, bukan sekadar memecah file.
- Berikan stable key dan contentType pada lazy item jika identitas item tersedia.
- Gunakan immutable UI models dan parameter yang stabil.
- Cache kalkulasi yang memang mahal dengan `remember`/derived state yang tepat.
- Defer pembacaan state yang berubah cepat ke lambda modifier/layout/draw phase jika sesuai.
- Jangan mengejar angka recomposition rendah tanpa trace; recomposition sendiri bukan otomatis masalah.
- Hindari nested scroll container dan `Column` panjang untuk daftar dinamis; gunakan satu lazy container dengan sections bila sesuai.

### P2 — Profil build dan versi dependency

File:

- `android/app/build.gradle.kts`
- `android/gradle/libs.versions.toml`

Temuan:

- Release build sudah mengaktifkan `isMinifyEnabled = true` dan `isShrinkResources = true`.
- Tidak ditemukan module Macrobenchmark/Baseline Profile pada archive Android yang diperiksa.
- Compose BOM `2024.12.01`, Kotlin `2.0.21`, AGP `8.7.3`, Room `2.6.1` adalah baseline dependency yang perlu dievaluasi kompatibilitas dan dukungan performanya.

Perbaikan:

- Bandingkan **release/minified build** dengan debug build; jangan menilai performa produksi dari debug APK.
- Tambahkan Macrobenchmark dan Baseline Profile untuk critical user journeys jika konfigurasi Gradle/AGP/Kotlin kompatibel.
- Evaluasi upgrade Compose BOM, Lifecycle, Navigation, Room, AGP, Kotlin, dan KSP sebagai satu compatibility set. Jangan upgrade versi satu per satu secara acak.
- Commit version catalog dan lock/config yang diperlukan.
- Jangan menghapus `material-icons-extended`, MapLibre, atau dependency lain hanya berdasarkan ukuran; ukur APK, memory, startup, dan runtime dulu.

## 2. Profil perangkat acuan

Sumber spesifikasi publik untuk Infinix Note 12 2023 menyebut MediaTek Helio G99, GPU Mali-G57 MC2, RAM fisik 8 GB pada varian Indonesia, layar FHD+ AMOLED 60 Hz. Verifikasi varian RAM dan OS aktual langsung pada perangkat sebelum benchmark. RAM virtual/extended RAM bukan pengganti RAM fisik.

Pada layar 60 Hz, target frame sekitar 16,67 ms. Frame yang melewati deadline dapat terasa sebagai stutter. Jangan menyimpulkan device tidak kuat hanya karena UI terasa berat; Helio G99 seharusnya cukup untuk aplikasi produktivitas Compose yang dioptimasi dengan wajar.

## 3. Hipotesis awal (bukan diagnosis final)

Urutan yang paling layak diperiksa:

1. Cold start: `SessionStore.runBlocking` saat Application/AppContainer initialization.
2. Home screen: kalkulasi gabungan HomeViewModel yang berjalan di Main dan memicu beberapa state update.
3. Map picker: biaya awal MapLibre/style/tile rendering dan lifecycle.
4. Trial screen: periodic ticker tetap hidup saat stopwatch tidak berjalan.
5. Compose UI: recomposition/measure/layout berlebih pada Home, Routine, Schedule, dan Onboarding.
6. Debug build: overhead debug dibanding release build yang sudah di-minify.

Urutan ini adalah prioritas investigasi, bukan klaim bahwa seluruh lag berasal dari faktor-faktor tersebut.

## 4. Prinsip optimasi

- Measure → trace → identify → change → re-measure.
- Dilarang melakukan optimasi berdasarkan tebakan saja.
- Jangan mengorbankan keterbacaan atau maintainability untuk micro-optimization yang tidak terbukti.
- Jangan menghapus animasi, mengubah desain, mengganti Compose, atau mengganti MapLibre tanpa bukti.
- Jangan melakukan database query, JSON parsing besar, sorting/filtering besar, atau file I/O pada Main thread.
- Tampilkan data Room/cache dahulu bila tersedia; refresh API di background dan jangan menahan first content pada network.
- Hindari polling berkala jika Flow/event/lifecycle sudah cukup.
- Pertahankan exact alarm behavior, timezone, Room migrations, offline behavior, dan scheduler saat optimasi.
- Tidak ada destructive migration.

## 5. Performance measurement wajib

Buat baseline sebelum perubahan dan bandingkan sesudah perubahan pada **perangkat fisik Infinix Note 12 2023** jika tersedia.

Critical journeys:

1. Cold launch → login/session resolve → Home.
2. Home load dari cache dan refresh API.
3. Scroll Home.
4. Buka Schedule → scroll → buka form → simpan kelas.
5. Buka Routine → scroll → edit activity/habit.
6. Buka Map picker → tunggu tiles → pan/zoom → search → tutup.
7. Buka Trial → start/stop → keluar layar.
8. Pindah tab berulang kali dan kembali ke Home.

Tools/metrics:

- Android Studio CPU Profiler dan Memory Profiler.
- System Trace/Perfetto dan Compose composition tracing.
- Layout Inspector recomposition counts (diagnostic only, not sole pass criterion).
- Jetpack Macrobenchmark `StartupTimingMetric` dan `FrameTimingMetric`.
- Baseline Profile generation/verification.
- `adb shell dumpsys gfxinfo id.campusmart.app framestats` sebagai pemeriksaan tambahan.
- `adb shell dumpsys meminfo id.campusmart.app` sebelum/sesudah map open-close loops.
- Logcat untuk GC pauses, StrictMode violations, skipped frames, ANR, MapLibre lifecycle errors.

Catat median dan P95/P99; jangan hanya mencatat satu run terbaik. Benchmark pada release-like build dan ulangi beberapa iterasi dalam kondisi yang konsisten. Emulator tidak menggantikan hasil pengukuran perangkat fisik.

## 6. Acceptance criteria

- Tidak ada `runBlocking` atau operasi disk/network sinkron pada startup Main thread.
- Session readiness tidak menghasilkan auth race atau start destination yang salah.
- Cold start median dan frame timing dibandingkan baseline; ada bukti hasil sebelum/sesudah.
- Interaksi scroll dan tap utama tidak menunjukkan frame overrun yang persisten pada P95/P99.
- Map dialog tidak membuat MapView duplikat/leak; buka-tutup berulang tidak menyebabkan memory terus meningkat tanpa pelepasan.
- Trial ticker berhenti ketika tidak aktif.
- Planner output, alarm schedule, timezone, offline behavior, dan seluruh fitur existing tetap sama.
- Android unit tests, instrumentation tests yang tersedia, `assembleDebug`, `assembleRelease`, dan `lintDebug` dijalankan jika environment mendukung.
- Jika perangkat Infinix tidak tersedia bagi agent, buat benchmark suite dan checklist manual, laporkan bahwa validasi fisik belum dilakukan. Jangan mengklaim performa Infinix sudah membaik.

## 7. Dokumentasi

Update `docs/PROGRESS.md`, `docs/SPRINT_PLAN.md`, dan `docs/DECISIONS.md` dengan hasil audit/perbaikan. Simpan laporan angka baseline dan post-change di `docs/performance/` atau lokasi dokumentasi performa yang sudah ada. Jangan menggandakan dokumen spesifikasi lain.
