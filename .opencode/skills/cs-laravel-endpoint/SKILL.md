---
name: cs-laravel-endpoint
description: Use when adding or changing a CampuSmart Laravel API endpoint, migration, model, FormRequest, Resource or Feature test in backend/.
---

# Pola endpoint Laravel CampuSmart

Satu endpoint = 6 bagian. Buat semuanya, urut.

## 1. Migrasi (kalau perlu tabel/kolom baru)
`php artisan make:migration create_<tabel>_table`. Ikuti ARCHITECTURE §2 persis. FK: `$table->foreignId('user_id')->constrained()->cascadeOnDelete();`. Enum pakai `$table->enum(...)`. Jangan ubah migrasi yang sudah di-commit; buat migrasi baru.

## 2. Model
```php
class ClassSession extends Model {
    use HasFactory;
    protected $fillable = ['course_name','day_of_week','start_time','end_time','room','lecturer','sks'];
    protected function casts(): array { return ['day_of_week' => 'integer', 'sks' => 'integer']; }
    public function user(): BelongsTo { return $this->belongsTo(User::class); }
}
```
Di `User`: `public function classSessions(): HasMany { return $this->hasMany(ClassSession::class); }`

## 3. FormRequest
```php
class StoreClassSessionRequest extends FormRequest {
    public function authorize(): bool { return true; } // kepemilikan dicek via relasi di controller
    public function rules(): array {
        return [
            'course_name' => ['required','string','max:120'],
            'day_of_week' => ['required','integer','between:1,7'],
            'start_time'  => ['required','date_format:H:i'],
            'end_time'    => ['nullable','date_format:H:i','after:start_time','required_without:sks'],
            'sks'         => ['nullable','integer','between:1,6'],
            'room'        => ['nullable','string','max:80'],
            'lecturer'    => ['nullable','string','max:120'],
        ];
    }
    public function messages(): array {
        return ['end_time.after' => 'Jam selesai harus setelah jam mulai.'];
    }
}
```
Pesan default dari `lang/id/validation.php`; override hanya kalau perlu kalimat khusus.

## 4. Resource
Format waktu: `substr($this->start_time, 0, 5)` → `"07:00"`. Timestamp: `$this->started_at?->utc()->toIso8601ZuluString()`. Bentuk JSON **harus sama persis** dengan API.md.

## 5. Controller (tipis) + route
```php
public function store(StoreClassSessionRequest $request) {
    $session = $request->user()->classSessions()->create($this->normalize($request->validated()));
    return (new ClassSessionResource($session))
        ->additional(['warnings' => $this->overlap->warningsFor($session)])
        ->response()->setStatusCode(201);
}
public function update(UpdateClassSessionRequest $request, int $id) {
    $session = $request->user()->classSessions()->findOrFail($id);   // ← anti IDOR: 404 untuk milik orang lain
    ...
}
```
Route di `routes/api.php` dalam `Route::middleware(['auth:sanctum','throttle:120,1'])->group(...)`. Logika lebih dari ~15 baris → pindah ke `app/Services/` atau `app/Actions/`.

## 6. Feature test (wajib, minimal 4 test)
```php
class ClassSessionTest extends TestCase {
    use RefreshDatabase;
    public function test_user_can_create_class(): void {
        $user = User::factory()->create();
        Sanctum::actingAs($user);
        $this->postJson('/api/class-sessions', [...])->assertCreated()->assertJsonPath('data.start_time','07:00');
    }
    public function test_validation_message_is_indonesian(): void { ... ->assertStatus(422)->assertJsonValidationErrors(['end_time']); }
    public function test_cannot_touch_other_users_class(): void { ... ->assertNotFound(); }
    public function test_guest_is_rejected(): void { $this->getJson('/api/class-sessions')->assertUnauthorized(); }
}
```

## Cek
```bash
cd backend && php artisan test --filter=<NamaTest> && ./vendor/bin/pint --test
```

## Kesalahan umum
- `Model::find($id)` tanpa scope user → bocor data. Selalu lewat relasi user.
- Mengembalikan model mentah (`return $session;`) → bentuk JSON tidak sesuai. Selalu Resource.
- Menyimpan waktu lokal sebagai DATETIME UTC (atau sebaliknya). Jam kelas = `TIME` lokal; timestamp uji = UTC.
- Lupa `Accept: application/json` di test → pakai `getJson/postJson`.
