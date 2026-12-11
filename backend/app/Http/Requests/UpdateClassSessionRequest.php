<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class UpdateClassSessionRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    public function rules(): array
    {
        return [
            'course_name' => ['sometimes', 'required', 'string', 'max:120'],
            'day_of_week' => ['sometimes', 'required', 'integer', 'between:1,7'],
            'start_time' => ['sometimes', 'required', 'date_format:H:i'],
            'end_time' => ['sometimes', 'nullable', 'date_format:H:i'],
            'sks' => ['sometimes', 'nullable', 'integer', 'between:1,6'],
            'room' => ['sometimes', 'nullable', 'string', 'max:80'],
            'lecturer' => ['sometimes', 'nullable', 'string', 'max:120'],
        ];
    }
}
