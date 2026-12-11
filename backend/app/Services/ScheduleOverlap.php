<?php

namespace App\Services;

use App\Models\ClassSession;

class ScheduleOverlap
{
    /**
     * @return array<int, array{type: string, with_id: int, message: string}>
     */
    public function warningsFor(ClassSession $session): array
    {
        return $session->user->classSessions()
            ->where('day_of_week', $session->day_of_week)
            ->whereKeyNot($session->id)
            ->get()
            ->filter(fn (ClassSession $other) => $session->start_time < $other->end_time && $other->start_time < $session->end_time)
            ->map(fn (ClassSession $other) => [
                'type' => 'overlap',
                'with_id' => $other->id,
                'message' => sprintf(
                    'Bentrok dengan %s (%s–%s).',
                    $other->course_name,
                    substr((string) $other->start_time, 0, 5),
                    substr((string) $other->end_time, 0, 5),
                ),
            ])->values()->all();
    }
}
