<?php

namespace App\Http\Requests;

use App\Models\University;
use Closure;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

class SearchUniversitiesRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    public function rules(): array
    {
        $hasQueryParam = array_key_exists('q', $this->query->all());

        $qRules = $hasQueryParam
            ? [
                'required',
                'string',
                'max:100',
                function (string $attribute, mixed $value, Closure $fail): void {
                    if (! is_string($value)) {
                        return;
                    }

                    $normalized = University::normalizeName($value);
                    if (mb_strlen($normalized, 'UTF-8') < 2) {
                        $fail('Kata kunci pencarian minimal 2 karakter.');
                    }
                },
            ]
            : ['nullable', 'string', 'max:100'];

        return [
            'q' => $qRules,
            'province' => ['nullable', 'string', 'max:80'],
            'type' => ['nullable', 'string', Rule::in(University::INSTITUTION_TYPES)],
            'per_page' => ['nullable', 'integer', 'between:1,50'],
            'page' => ['nullable', 'integer', 'min:1'],
        ];
    }

    public function messages(): array
    {
        return [
            'q.required' => 'Kata kunci pencarian minimal 2 karakter.',
            'q.max' => 'Kata kunci pencarian maksimal 100 karakter.',
            'type.in' => 'Jenis perguruan tinggi tidak valid.',
            'per_page.integer' => 'Jumlah data per halaman harus berupa angka.',
            'per_page.between' => 'Jumlah data per halaman harus antara 1 sampai 50.',
            'page.integer' => 'Nomor halaman harus berupa angka.',
            'page.min' => 'Nomor halaman minimal 1.',
        ];
    }
}
