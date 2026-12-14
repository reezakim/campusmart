# Laporan Optimasi Performa Android — CampuSmart (`AND-PERF`)

**Tanggal:** 14 Desember 2026  
**Target perangkat acuan:** Infinix Note 12 2023 (Helio G99, Mali-G57 MC2, FHD+ AMOLED 60 Hz, target frame ≤16,67 ms)  
**Status validasi perangkat fisik:** **PENDING** (mesin build Linux tidak tersambung ke perangkat fisik Infinix Note 12 2023; semua perubahan diverifikasi lewat unit test, lint, dan build Debug + Release R8, serta checklist pengukuran fisik disediakan di bawah).

---

## 1. Perbaikan yang Diterapkan

| Task | Fokus | Perubahan Kode | Dampak yang Ditargetkan |
|---|---|---|---|
| `AND-PERF-01` | Blocking startup `SessionStore` | Menghapus `init { runBlocking { load() } }` dari `SessionStore.kt`; menambah `ready: StateFlow<Boolean>`, `ensureLoaded()` berbasis `Mutex` pada `Dispatchers.IO`, fallback aman jika DataStore gagal dibaca, splash gate ringan di `MainActivity.kt`, dan `sessionStore.ensureLoaded()` di `AlarmScheduler.rescheduleAll()` (`Dispatchers.IO`). `AuthInterceptor` tetap non-blocking. | Menghilangkan potensi main-thread stall saat cold start tanpa memicu auth-token race atau flicker layar login. |
| `AND-PERF-02` | Recompute berulang di `HomeViewModel` | Mengganti 9 collector `Flow` terpisah dengan pipeline `combine` + `mapLatest` yang menjalankan `Estimator`, `PlanCalculator`, `RouteCommuteResolver`, dan `InsightEngine` di `Dispatchers.Default`. | Mengurangi recompute duplikat, membatalkan hasil kalkulasi usang, dan membebaskan Main thread saat Home dibuka/refresh. |
| `AND-PERF-03` | Lifecycle `MapLibre` | Menambah guard anti double-`onDestroy` dan pembersihan eksplisit `mapRef`/`styleRef` pada `MapLocationPickerDialog.kt` dan `RouteScreen.kt`; `MapView` tetap lazy (tidak dibuat saat startup). | Mencegah callback setelah view hancur dan kebocoran referensi Activity pada buka-tutup peta berulang. |
| `AND-PERF-04` | Idle ticker `TrialViewModel` | Mengganti loop permanen `while (true) { delay(1000) }` dengan `flatMapLatest` kondisional yang hanya aktif ketika `startedAt != null`, menghitung durasi dari timestamp (`TrialElapsedTicker.elapsedSeconds`). | Nol wakeup coroutine saat stopwatch tidak aktif; akurasi tetap terjaga lintas process recreation. |
| `AND-PERF-05` | Identitas list Compose | Menambahkan `key` dan `contentType` eksplisit pada item `LazyRow`/`LazyColumn` di `HomeScreen.kt`. | Memudahkan Compose melewati recomposition item yang tidak berubah saat state sekitar berubah. |
| `AND-PERF-06` | Perbandingan Build Debug vs Release (R8) | Memverifikasi `assembleRelease` dengan `isMinifyEnabled = true`, `isShrinkResources = true`, dan ART profile compilation. | Build produksi jauh lebih ringan dan cepat dibanding Debug APK (Compose di Debug memang memiliki overhead runtime tinggi). |

---

## 2. Pengukuran Build & Test Terverifikasi

| Metrik | Hasil |
|---|---|
| `app-debug.apk` (tanpa R8) | **68 MB** (`android/app/build/outputs/apk/debug/app-debug.apk`) |
| `app-release.apk` (R8 minified + shrunk + ART profile) | **50 MB** (−26,5% vs debug; `android/app/build/outputs/apk/release/app-release.apk`) |
| `./gradlew testDebugUnitTest` | **62 tests passed (14 suites, 0 failures)** — termasuk `PerformanceHardeningTest` & golden fixtures planner |
| `./gradlew lintDebug` & `lintVitalRelease` | **PASS (0 error)** |

> **Catatan jujur:** Karena tidak ada perangkat fisik Infinix Note 12 2023 yang terhubung ke host build, angka *startup median*, *frame timing P50/P95/P99*, dan *PSS/native heap* MapLibre pada perangkat fisik **belum diukur** dan tidak boleh diklaim sudah terverifikasi.

---

## 3. Checklist Pengukuran Fisik (Infinix Note 12 2023)

Install **Release APK** (`app-release.apk`), bukan Debug APK, lalu jalankan via `adb`:

1. **Cold Launch Time (ulang 5×, ambil median):**
   ```bash
   adb shell am force-stop id.campusmart.app
   adb shell am start-activity -W -n id.campusmart.app/.MainActivity
   ```
   Catat `TotalTime` & `WaitTime`.
2. **Frame Timing / Jank (Scroll Home, Jadwal, Rutinitas, Rute):**
   ```bash
   adb shell dumpsys gfxinfo id.campusmart.app reset
   # scroll semua tab utama selama 30 detik
   adb shell dumpsys gfxinfo id.campusmart.app framestats
   ```
   Catat `Janky frames`, `50th/90th/95th/99th percentile` (target P95 ≤ 16,67 ms pada 60 Hz).
3. **Memory / Native Heap MapLibre (buka-tutup Map Picker 10×):**
   ```bash
   adb shell dumpsys meminfo id.campusmart.app
   ```
   Bandingkan `TOTAL PSS` & `Native Heap` sebelum siklus, setelah siklus ke-1, ke-5, dan ke-10.
4. **Alarm & Offline Regression:**
   - Cek `adb shell dumpsys alarm | grep campusmart` setelah cold start & restart HP.
   - Uji mode pesawat → buka app → rencana pagi tetap tampil dari Room tanpa hang.
