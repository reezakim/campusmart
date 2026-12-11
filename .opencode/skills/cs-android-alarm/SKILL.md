---
name: cs-android-alarm
description: Use when working on CampuSmart alarms — AlarmManager scheduling, alarm receiver and full-screen alarm activity, notification channels, exact-alarm and notification permissions, boot/time-change rescheduling.
---

# Alarm Android CampuSmart

Tujuan: alarm bangun & berangkat **pasti bunyi** walau app ditutup, HP terkunci, Doze, atau habis restart.

## 1. Manifest

```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM"/>
<uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT"/>
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
<uses-permission android:name="android.permission.VIBRATE"/>
<uses-permission android:name="android.permission.WAKE_LOCK"/>

<receiver android:name=".alarm.AlarmReceiver" android:exported="false"/>
<receiver android:name=".alarm.TrialActionReceiver" android:exported="false"/>
<receiver android:name=".alarm.BootReceiver" android:exported="true">
  <intent-filter>
    <action android:name="android.intent.action.BOOT_COMPLETED"/>
    <action android:name="android.intent.action.TIME_SET"/>
    <action android:name="android.intent.action.TIMEZONE_CHANGED"/>
    <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
    <action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"/>
  </intent-filter>
</receiver>
<activity android:name=".alarm.AlarmActivity" android:exported="false"
    android:showWhenLocked="true" android:turnScreenOn="true"
    android:launchMode="singleInstance" android:excludeFromRecents="true"
    android:theme="@style/Theme.CampuSmart.Alarm"/>
```
Gunakan `SCHEDULE_EXACT_ALARM` (bukan `USE_EXACT_ALARM`) untuk sideload. Catat di DECISIONS kalau nanti rilis Play Store dan berubah.

## 2. Channel notifikasi (dibuat di `CampuSmartApp.onCreate`)

| ID | Nama (Indonesia) | Importance | Suara |
|---|---|---|---|
| `alarm` | "Alarm bangun & berangkat" | HIGH | nada alarm, `AudioAttributes.USAGE_ALARM` |
| `reminder` | "Pengingat berangkat" | DEFAULT | default |
| `trial` | "Uji berjalan" | LOW | tanpa suara |

## 3. AlarmScheduler

```kotlin
enum class AlarmType(val requestCode: Int) { WAKE(1001), DEPART(1002), DEPART_REMINDER(1003) }
data class AlarmSpec(val type: AlarmType, val triggerAt: ZonedDateTime, val planDate: LocalDate)

object AlarmPlanner { // Kotlin murni, di-unit-test
    fun next(plans: List<DayPlan>, settings: AlarmSettings, now: ZonedDateTime, zone: ZoneId): List<AlarmSpec>
}
```
Aturan `AlarmPlanner.next`:
- Untuk tiap tipe yang aktif, cari **plan pertama** (dari `nextPlans`) yang waktunya `> now`. WAKE → `wakeAt`, DEPART → `departAt`, DEPART_REMINDER → `departAt - 10 menit`.
- Paling banyak 1 spec per tipe.
- Test: (a) setting wake off → tidak ada WAKE; (b) now setelah wake hari ini tapi sebelum depart → WAKE dari hari kuliah berikutnya, DEPART hari ini; (c) tidak ada kelas 7 hari → list kosong.

`AlarmScheduler.rescheduleAll()` (dipanggil di background thread / coroutine IO):
1. Baca data dari Room → bangun `PlanCalculator` → `nextPlans(now, 8)` → `AlarmPlanner.next`.
2. **Batalkan** semua 3 PendingIntent (requestCode tetap) dulu, lalu pasang yang baru:
```kotlin
val pi = PendingIntent.getBroadcast(ctx, type.requestCode,
    Intent(ctx, AlarmReceiver::class.java).putExtra("type", type.name).putExtra("planDate", spec.planDate.toString()),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
val showPi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
if (type == DEPART_REMINDER || !alarmManager.canScheduleExactAlarms()) {
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, epochMillis, pi) // fallback tidak tepat
} else {
    alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(epochMillis, showPi), pi)
}
```
(`canScheduleExactAlarms()` hanya ada di API 31+; di bawahnya anggap `true`.)
3. Simpan ringkasan alarm terpasang ke DataStore (untuk ditampilkan di Saya → "Alarm berikutnya").

## 4. AlarmReceiver

```kotlin
override fun onReceive(ctx: Context, intent: Intent) {
    val type = AlarmType.valueOf(intent.getStringExtra("type")!!)
    if (type == DEPART_REMINDER) { showReminderNotification(); reschedule(); return }
    val full = PendingIntent.getActivity(ctx, type.requestCode,
        Intent(ctx, AlarmActivity::class.java).putExtras(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val n = NotificationCompat.Builder(ctx, "alarm")
        .setSmallIcon(R.drawable.ic_stat_alarm)
        .setContentTitle(if (type == WAKE) "Waktunya bangun" else "Waktunya berangkat")
        .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
        .setFullScreenIntent(full, true).setOngoing(true).setAutoCancel(false).build()
    NotificationManagerCompat.from(ctx).notify(type.requestCode, n)
    reschedule(ctx) // goAsync() + coroutine → AlarmScheduler.rescheduleAll()
}
```
Pakai `goAsync()` kalau memanggil kode suspend; selesaikan dalam < 10 detik.

## 5. AlarmActivity

- Compose UI sesuai DESIGN "Layar alarm".
- Bunyi: `RingtoneManager.getDefaultUri(TYPE_ALARM)` → `MediaPlayer` dengan `AudioAttributes.USAGE_ALARM`, `isLooping = true`. Getar pola `[0, 800, 600]` berulang.
- **Matikan** → stop suara, `cancel` notifikasi, `finish()`.
- **Tunda 5 menit** → stop suara, pasang alarm satu kali `setAlarmClock(now+5m)` dengan requestCode `2000 + type.requestCode`, hitung tunda di extras (`snoozeCount`); `snoozeCount >= 2` → tombol tunda disembunyikan.
- Auto-stop setelah 5 menit tanpa respons (notifikasi tetap ada: "Alarm terlewat").
- `onDestroy` selalu melepas MediaPlayer.

## 6. Izin di runtime (urut)

1. Android 13+: `POST_NOTIFICATIONS` via `rememberLauncherForActivityResult(RequestPermission())`.
2. Android 12+: `if (!am.canScheduleExactAlarms()) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))`.
3. Android 14+: `if (!nm.canUseFullScreenIntent()) startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))`.
4. Setelah kembali ke app (`ON_RESUME`) → cek ulang → `rescheduleAll()` → update banner.

## 7. Cara uji

```bash
adb shell dumpsys alarm | grep -A3 id.campusmart.app        # lihat alarm terpasang
adb shell cmd deviceidle force-idle                           # paksa Doze
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p id.campusmart.app
adb shell cmd deviceidle unforce
```
Build debug punya tombol "Uji alarm 1 menit" di layar Saya (dibungkus `if (BuildConfig.DEBUG)`).

## 8. Kesalahan umum
- `FLAG_IMMUTABLE` lupa → crash di Android 12+.
- Request code berbeda tiap pemasangan → alarm lama tidak terbatalkan → alarm dobel.
- Memasang 7 hari alarm sekaligus → sulit dibatalkan. Pasang **hanya berikutnya**.
- Memulai Activity langsung dari receiver → diblokir sistem. Wajib lewat full-screen intent.
- Lupa memanggil `rescheduleAll()` setelah data/estimasi berubah.
