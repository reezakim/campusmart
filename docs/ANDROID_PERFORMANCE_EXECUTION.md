# Android Performance Optimization — Execution Backlog

Workstream ini wajib dikerjakan bersama inisiatif web Laravel Rust. Scope-nya adalah memperbaiki pengalaman Android pada perangkat kelas menengah, dengan Infinix Note 12 2023 sebagai target validasi fisik.

## AND-PERF-00 — Baseline dan profiling

- Audit `git status` dan source sebelum edit.
- Pastikan perangkat fisik tersedia; catat model, RAM fisik, Android/XOS version, build variant, refresh rate, battery/thermal state.
- Ukur cold/warm startup, Home first content, scrolling Home/Routine/Schedule, open-close MapLibre, dan Trial screen.
- Gunakan Macrobenchmark/System Trace/Perfetto/CPU+Memory Profiler.
- Simpan baseline metrics dan trace summary.

Acceptance:
- Ada tabel baseline median/P95/P99.
- Tidak ada klaim berdasarkan emulator saja.
- Jika perangkat tidak tersedia, tandai hasil physical validation sebagai pending.

## AND-PERF-01 — Hilangkan blocking SessionStore startup

File fokus: `SessionStore.kt`, `AppContainer.kt`, `CampuSmartApp.kt`, `MainActivity.kt`, `AuthInterceptor.kt`.

- Refactor constructor agar tidak melakukan `runBlocking`.
- Tambahkan asynchronous initialization/readiness state.
- Gate route selection sampai initial session read selesai, gunakan splash/loading state ringan.
- Pastikan request yang memerlukan auth menunggu readiness melalui caller/session gate, bukan blocking interceptor.
- Pastikan alarm receiver/rescheduler aman ketika cache session belum terisi.
- Test fresh install, authenticated restart, logout, corrupted/unavailable DataStore read.

Acceptance:
- Tidak ada synchronous DataStore read pada main startup path.
- Tidak ada false logout/login flicker atau request tanpa token karena race.
- Startup benchmark lebih baik atau setidaknya tidak regress.

## AND-PERF-02 — Planner computation dan Home state

File fokus: `HomeViewModel.kt`, `PlanCalculator.kt`, `Estimator.kt`, `InsightEngine.kt`.

- Trace recompute dari setiap Flow emission.
- Gabungkan streams jika mengurangi duplicate recomputation dan state inconsistency.
- Pindahkan CPU-bound calculation ke `Dispatchers.Default` hanya bila trace menunjukkan main-thread work.
- Gunakan immutable snapshots, `mapLatest`/cancellation, dan hindari stale result writes.
- Jangan memindahkan Room/network I/O ke main.

Acceptance:
- Planner output tidak berubah.
- Jumlah redundant recompute berkurang bila memang ditemukan.
- Home scroll/tap frame timing tidak regress.

## AND-PERF-03 — MapLibre lifecycle dan rendering

File fokus: `MapLocationPickerDialog.kt`, `LocationConfig.kt`.

- Pastikan map hanya dimuat ketika map picker dibuka.
- Review satu-siklus lifecycle dan pelepasan listener.
- Hindari style reload saat camera/marker berubah.
- Uji tile loading lambat, offline, dan map load failure.
- Jalankan open-close loop 5–10 kali, periksa native heap/PSS.
- Jangan mengubah provider map sebelum profiling.

Acceptance:
- Tidak ada MapView duplikat, destroyed-view callback, atau leak.
- Close dialog mengembalikan resource dengan benar.
- Map tetap berfungsi pada koneksi lambat dan fallback manual.

## AND-PERF-04 — Trial ticker dan lifecycle

File fokus: `TrialViewModel.kt`, timer UI.

- Pastikan ticker aktif hanya ketika stopwatch berjalan dan diperlukan oleh UI.
- Batalkan ticker saat timer selesai/dibatalkan/ViewModel tidak lagi aktif.
- Hitung elapsed dari timestamp, bukan akumulasi tick.
- Pertahankan akurasi setelah proses mati/recreate.

Acceptance:
- Tidak ada loop satu detik yang idle saat tidak ada timer.
- Elapsed time akurat dan testable.

## AND-PERF-05 — Compose rendering audit

Audit: `HomeScreen.kt`, `RoutineScreen.kt`, `ScheduleScreen.kt`, `OnboardingScreen.kt`, `MapLocationPickerDialog.kt`.

- Gunakan Layout Inspector dan composition tracing.
- Audit state read scope, unstable parameters, expensive work in composable, nested scroll, list keys/contentType.
- Pecah composables hanya untuk isolasi state/recomposition yang terbukti.
- Cache perhitungan mahal yang terbukti berulang.
- Jangan mengejar recomposition count sebagai angka vanity.

Acceptance:
- Temuan memiliki trace/measurement.
- Tidak ada regresi visual/fungsional.

## AND-PERF-06 — Baseline Profile dan dependency review

- Evaluasi Macrobenchmark module dan Baseline Profile plugin sesuai versi AGP/Kotlin aktual.
- Cover cold start, dashboard, schedule, routine, dan map entry journey.
- Evaluasi Compose BOM/dependency compatibility sebagai set; upgrade hanya bila kompatibel dan dibuktikan.
- Bandingkan release/minified dan debug build.

Acceptance:
- Baseline Profile dihasilkan, diverifikasi, dan disertakan jika kompatibel.
- Dependency lock/config dikomit.
- Release build + lint + tests lulus.

## AND-PERF-07 — Regression dan laporan

- Jalankan seluruh Android tests.
- Jalankan backend tests untuk memastikan perubahan tidak memengaruhi API.
- Bandingkan baseline dan post-change metrics.
- Uji alarm, timezone, Room migration, offline cache, login/session, map, dan trip.
- Update `docs/PROGRESS.md`, `docs/SPRINT_PLAN.md`, `docs/DECISIONS.md`.
- Buat commit terpisah `perf(android): ...`.

Acceptance:
- Semua hasil test dicatat nyata.
- Laporan menyebut apakah pengujian fisik Infinix selesai atau masih pending.
- Tidak ada data user yang hilang dan tidak ada destructive migration.

## Urutan eksekusi

Jalankan AND-PERF-00 → AND-PERF-01 → AND-PERF-02/03/04/05 (sesuai dependency) → AND-PERF-06 → AND-PERF-07. Lanjutkan pekerjaan web Laravel Rust yang tidak terblokir. Jangan berhenti untuk meminta approval antar-task, tetapi tetap buat checkpoint dan commit per workstream.
