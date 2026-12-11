---
name: cs-compose-screen
description: Use when building or changing a CampuSmart Jetpack Compose screen, ViewModel, repository call or navigation route in android/.
---

# Pola layar Compose CampuSmart

## 1. Tiga file per layar
```
feature/schedule/
├── ScheduleUiState.kt     # data class + sealed event
├── ScheduleViewModel.kt   # StateFlow<UiState>, fungsi aksi
└── ScheduleScreen.kt      # ScheduleRoute (ambil VM) + ScheduleScreen (stateless) + @Preview
```

## 2. UiState
```kotlin
data class ScheduleUiState(
    val isLoading: Boolean = true,
    val selectedDay: DayOfWeek = DayOfWeek.MONDAY,
    val classes: List<ClassSession> = emptyList(),
    val firstClassId: Long? = null,
    val message: String? = null,          // snackbar sekali tampil
    val fieldErrors: Map<String, String> = emptyMap(),
)
```

## 3. ViewModel
```kotlin
class ScheduleViewModel(private val repo: ScheduleRepository) : ViewModel() {
    private val _state = MutableStateFlow(ScheduleUiState())
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repo.observeClasses().collect { list -> _state.update { it.copy(classes = list, isLoading = false) } } }
        viewModelScope.launch { repo.refresh() }  // ApiResult diabaikan kalau offline, cache tetap tampil
    }
    fun save(input: ClassInput) = viewModelScope.launch {
        when (val r = repo.save(input)) {
            is ApiResult.Success -> _state.update { it.copy(message = r.data.warnings.firstOrNull() ?: "Kelas disimpan.") }
            is ApiResult.HttpError -> _state.update { it.copy(fieldErrors = r.fieldErrors, message = r.message) }
            is ApiResult.NetworkError -> _state.update { it.copy(message = "Tidak ada koneksi. Coba lagi.") }
        }
    }
}
```
Factory (DI manual):
```kotlin
@Composable fun ScheduleRoute(app: CampuSmartApp = LocalContext.current.applicationContext as CampuSmartApp) {
    val vm: ScheduleViewModel = viewModel { ScheduleViewModel(app.container.scheduleRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    ScheduleScreen(state = state, onSave = vm::save, ...)
}
```

## 4. Screen (stateless)
- Parameter: `state` + lambda aksi. **Tidak** menerima ViewModel.
- Warna/teks/radius dari `CsTheme`/`MaterialTheme` dan komponen `Cs*`. Tidak ada `Color(0x...)`, tidak ada `16.sp` lepas (pakai `MaterialTheme.typography`/`CsType`).
- Semua teks dari `stringResource(R.string.xxx)` (Bahasa Indonesia di `values/strings.xml`).
- `Scaffold` + `SnackbarHost` untuk `state.message`; setelah tampil panggil `onMessageShown()`.
- Padding layar horizontal 18dp.

## 5. Preview wajib
```kotlin
@Preview(name = "Isi") @Composable private fun P1() = CsTheme { ScheduleScreen(state = sample, ...) }
@Preview(name = "Kosong") @Composable private fun P2() = CsTheme { ScheduleScreen(state = ScheduleUiState(isLoading = false), ...) }
@Preview(name = "Huruf besar", fontScale = 1.3f) @Composable private fun P3() = ...
```

## 6. Repository
- Baca dari Room sebagai `Flow`. Tulis: API dulu → sukses → update Room → `alarmScheduler.rescheduleAll()` jika data memengaruhi rencana (kelas, rutinitas, perjalanan, setting, skip date, timezone).
- Semua panggilan API dibungkus `safeApiCall { }` yang mengembalikan `ApiResult`.

## Cek
```bash
cd android && ./gradlew assembleDebug lintDebug
grep -rn "Color(0x" app/src/main/java | grep -v designsystem   # harus kosong
```

## Kesalahan umum
- `collectAsState()` tanpa lifecycle → pakai `collectAsStateWithLifecycle()`.
- Memanggil API di Composable → selalu lewat ViewModel.
- `LaunchedEffect(Unit)` untuk load data → taruh di `init` ViewModel.
- Membuat ViewModel dengan Hilt → proyek ini **tanpa Hilt**.
