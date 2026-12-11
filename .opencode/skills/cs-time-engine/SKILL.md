---
name: cs-time-engine
description: Use for CampuSmart morning-plan math, the trial (Uji) estimator, timers and their unit tests — PlanCalculator, Estimator, ActiveTimer, InsightEngine inputs.
---

# Mesin waktu CampuSmart

Semua logika di sini adalah **Kotlin murni** di paket `domain/` (tanpa `import android.*`), supaya bisa di-test dengan JUnit biasa. Pakai `java.time` (`LocalTime`, `LocalDate`, `ZonedDateTime`, `Instant`, `Duration`, `DayOfWeek`).

## 1. Model

```kotlin
enum class EstimateSource { MANUAL, NOT_TESTED, TRIAL_ROUGH, TRIAL_ACCURATE }
data class Estimate(val minutes: Int, val source: EstimateSource, val trialCount: Int)

data class Trial(val durationSeconds: Long, val endedAt: Instant, val kept: Boolean)
data class RoutineActivity(val key: String, val label: String, val mode: Mode, val manualMinutes: Int, val enabled: Boolean, val sortOrder: Int)
data class ClassSession(val id: Long, val courseName: String, val day: DayOfWeek, val start: LocalTime, val end: LocalTime, val room: String?)
data class Settings(val arriveEarly: Int, val trafficBuffer: Int, val wakeGrace: Int)

data class DayPlan(
    val date: LocalDate,            // tanggal KELAS
    val firstClass: ClassSession,
    val wakeAt: LocalDateTime,      // bisa di tanggal sebelumnya
    val prepStartAt: LocalDateTime,
    val departAt: LocalDateTime,
    val arriveAt: LocalDateTime,
    val classAt: LocalDateTime,
    val prepMinutes: Int, val commuteMinutes: Int,
    val tooEarly: Boolean           // wakeAt < 04:00 pada harinya
)
```

## 2. Estimator

```kotlin
object Estimator {
    fun estimate(mode: Mode, manualMinutes: Int, trials: List<Trial>): Estimate
}
```
Aturan (urut):
1. `mode == MANUAL` → `Estimate(manualMinutes, MANUAL, n)` (n = jumlah trial kept, hanya info).
2. Ambil trial `kept == true`, urut `endedAt` desc, ambil **5 terbaru** → `recent`.
3. `recent.isEmpty()` → `Estimate(manualMinutes, NOT_TESTED, 0)`.
4. `m = median(recent.durationSeconds)` (genap → rata-rata dua tengah). `minutes = ceil(m / 60.0).toInt()`.
5. `n = jumlah semua trial kept` (bukan hanya 5). `n < 3` → `TRIAL_ROUGH`, else `TRIAL_ACCURATE`.

`fun isSuspicious(durationSeconds: Long, current: Estimate): Boolean = durationSeconds > current.minutes * 60 * 2 && current.minutes > 0` → UI menanyakan "Simpan hasil ini?".
`fun autoDiscard(durationSeconds: Long) = durationSeconds < 60 || durationSeconds > 3 * 3600`.

### Kasus test wajib (`EstimatorTest`)
| # | mode | manual | trial (menit, terbaru dulu) | hasil |
|---|---|---|---|---|
| 1 | MANUAL | 20 | [30,30,30] | 20, MANUAL |
| 2 | TRIAL | 20 | [] | 20, NOT_TESTED, 0 |
| 3 | TRIAL | 20 | [23] | 23, TRIAL_ROUGH, 1 |
| 4 | TRIAL | 20 | [22, 25] | 24 (23.5 → ceil), TRIAL_ROUGH, 2 |
| 5 | TRIAL | 20 | [22, 25, 21] | 22, TRIAL_ACCURATE, 3 |
| 6 | TRIAL | 20 | [20,21,22,23,24,90] (6 data) | median 5 terbaru [20..24] = 22, ACCURATE, 6 |
| 7 | TRIAL | 20 | [22, 25, 21] dengan 25 `kept=false` | median [22,21] = 22 (21.5→ceil), ROUGH, 2 |
| 8 | TRIAL | 15 | durasi 14m30s, 15m10s, 15m40s | median 910s → ceil(15.17)=16, ACCURATE |
isSuspicious: (2700s, est 20) → true; (2400s, est 20) → false. autoDiscard: 59 → true, 60 → false, 10801 → true.

## 3. PlanCalculator

```kotlin
class PlanCalculator(
    private val classes: List<ClassSession>,
    private val activities: List<Pair<RoutineActivity, Estimate>>,
    private val commute: Estimate,
    private val settings: Settings,
    private val skipDates: Set<LocalDate>,
) {
    fun planFor(date: LocalDate): DayPlan?          // null = tidak ada kelas atau tanggal di-skip
    fun nextPlans(now: LocalDateTime, days: Int = 7): List<DayPlan>  // hanya plan dengan wakeAt > now? lihat aturan 6
}
```
Aturan:
1. `first = classes.filter { it.day == date.dayOfWeek }.minByOrNull { it.start }` → null kalau kosong.
2. `date in skipDates` → null.
3. `classAt = date.atTime(first.start)`.
4. `arriveAt = classAt - arriveEarly`, `departAt = arriveAt - commute.minutes - trafficBuffer`.
5. `prepMinutes = activities.filter { enabled }.sumOf { estimate.minutes }`, `prepStartAt = departAt - prepMinutes`, `wakeAt = prepStartAt - wakeGrace`. Pakai `LocalDateTime.minusMinutes` → otomatis mundur ke tanggal sebelumnya.
6. `nextPlans(now)`: loop `date` dari `now.toLocalDate()` sampai `+days`; ambil plan yang `departAt > now` (plan hari ini yang jam berangkatnya sudah lewat tidak dihitung).
7. `tooEarly = wakeAt.toLocalTime() < 04:00 || wakeAt.toLocalDate() < date`.

### Kasus test wajib (`PlanCalculatorTest`)
Setting default: arriveEarly 10, traffic 0, wakeGrace 5. Aktivitas: Mandi 20, Sarapan 15, Bersiap 10 (total 45). Commute 25.
| # | Kondisi | Harapan |
|---|---|---|
| 1 | Senin kelas 07:00 & 13:00 | first = 07:00; arrive 06:50; depart 06:25; prepStart 05:40; wake 05:35 |
| 2 | Selasa tanpa kelas | `planFor` = null |
| 3 | Senin di-skip | null |
| 4 | Kelas 01:00 (ekstrem) | wake = hari sebelumnya 23:35, tooEarly = true |
| 5 | traffic 10 | depart 06:15, wake 05:25 |
| 6 | Sarapan disabled | prep 30 → wake 05:50 |
| 7 | `nextPlans(Senin 06:30)` | plan Senin tidak ada (depart 06:25 lewat); hari pertama = hari kuliah berikutnya |
| 8 | `nextPlans(Senin 06:00)` | plan Senin ada |
| 9 | Kelas Minggu (ISO 7) | dihitung normal |

## 4. Timer mode Uji

- Tabel `ActiveTimerEntity` maksimal 1 baris (`id = 1`). Mulai timer saat ada yang berjalan → tolak dengan pesan "Selesaikan uji {label} dulu."
- `start(subjectType, subjectKey)`: simpan `startedAt = Instant.now()` → tampilkan notifikasi ongoing:
  ```kotlin
  NotificationCompat.Builder(ctx, CHANNEL_TRIAL)
    .setSmallIcon(R.drawable.ic_stat_timer).setContentTitle("Uji $label berjalan")
    .setUsesChronometer(true).setWhen(startedAt.toEpochMilli()).setShowWhen(true)
    .setOngoing(true).setOnlyAlertOnce(true)
    .addAction(0, "Selesai", finishPendingIntent).addAction(0, "Batalkan", cancelPendingIntent)
  ```
- Layar menghitung tampilan dari `Duration.between(startedAt, Instant.now())` setiap 1 detik (`LaunchedEffect` loop). **Tidak** menyimpan counter.
- `finish()`: `endedAt = now`; `dur = endedAt - startedAt`; kalau `autoDiscard(dur)` → simpan dengan `kept=false`; kalau `isSuspicious` → UI tanya dulu (dari notifikasi: simpan sebagai kept, tanya nanti tidak perlu). Buat `TrialEntity(clientUuid = UUID.randomUUID())`, hapus ActiveTimer, batalkan notifikasi, enqueue sync, panggil `AlarmScheduler.rescheduleAll()` (estimasi berubah → alarm berubah).
- `cancel()`: hapus ActiveTimer tanpa trial.

## 5. Kesalahan umum
- Memakai `LocalTime` untuk aritmetika lintas tengah malam → pakai `LocalDateTime`.
- Memakai `Calendar`/`Date` → dilarang, pakai `java.time`.
- Membulatkan ke bawah → selalu **ke atas** (lebih aman terlambat bangun 0 menit daripada telat).
- Lupa memfilter aktivitas `enabled=false`.
