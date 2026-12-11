# DECISIONS — CampuSmart

Format:
```
## <YYYY-MM-DD> <ID task> <judul singkat>
Konteks: ...
Keputusan: ...
Alasan: ...
```

## 2026-12-11 KIT Android native + Laravel API
Konteks: app harus bisa alarm walau ditutup, login Google, hosting Docker/Laragon.
Keputusan: Android native Kotlin/Compose untuk app; Laravel 13 + MariaDB sebagai API.
Alasan: alarm paling andal di native; Laravel paling mudah di Laragon dan konvensinya kuat untuk model AI.

## 2026-12-11 KIT Tanpa Hilt
Keputusan: DI manual lewat AppContainer.
Alasan: mengurangi error konfigurasi KSP/Hilt saat dikerjakan model gratis.

## 2026-12-11 KIT Estimasi pakai median
Keputusan: median 5 data terakhir, akurat setelah 3 data, dibulatkan ke atas.
Alasan: median tahan terhadap satu pagi yang ekstrem; pembulatan ke atas lebih aman.
