<?php

use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\BootstrapController;
use App\Http\Controllers\Api\ClassSessionController;
use App\Http\Controllers\Api\CommuteOptionController;
use App\Http\Controllers\Api\MeController;
use App\Http\Controllers\Api\MorningHabitController;
use App\Http\Controllers\Api\PlaceController;
use App\Http\Controllers\Api\RouteController;
use App\Http\Controllers\Api\RouteTripController;
use App\Http\Controllers\Api\RoutineActivityController;
use App\Http\Controllers\Api\SkipDateController;
use App\Http\Controllers\Api\TrialController;
use App\Http\Controllers\Api\UniversityController;
use App\Http\Controllers\Api\WakeupFeedbackController;
use Illuminate\Support\Facades\Route;

Route::post('/auth/google', [AuthController::class, 'google'])->middleware('throttle:10,1');
Route::post('/auth/register', [AuthController::class, 'register'])->middleware('throttle:10,1');
Route::post('/auth/login', [AuthController::class, 'login'])->middleware('throttle:10,1');

Route::middleware(['auth:sanctum', 'throttle:120,1'])->group(function () {
    Route::post('/auth/logout', [AuthController::class, 'logout']);

    Route::get('/me', [MeController::class, 'show']);
    Route::patch('/me', [MeController::class, 'update']);
    Route::patch('/me/onboarding', [MeController::class, 'onboarding']);
    Route::patch('/me/settings', [MeController::class, 'updateSettings']);
    Route::delete('/me', [MeController::class, 'destroy']);

    Route::get('/places', [PlaceController::class, 'index']);
    Route::put('/places/{kind}', [PlaceController::class, 'update']);

    Route::get('/class-sessions', [ClassSessionController::class, 'index']);
    Route::post('/class-sessions', [ClassSessionController::class, 'store']);
    Route::patch('/class-sessions/{id}', [ClassSessionController::class, 'update']);
    Route::delete('/class-sessions/{id}', [ClassSessionController::class, 'destroy']);

    Route::get('/routine-activities', [RoutineActivityController::class, 'index']);
    Route::post('/routine-activities', [RoutineActivityController::class, 'store']);
    Route::patch('/routine-activities/{key}', [RoutineActivityController::class, 'update']);
    Route::delete('/routine-activities/{key}', [RoutineActivityController::class, 'destroy']);

    Route::get('/commute-options', [CommuteOptionController::class, 'index']);
    Route::put('/commute-options/{transport}', [CommuteOptionController::class, 'update']);
    Route::delete('/commute-options/{transport}', [CommuteOptionController::class, 'destroy']);

    Route::get('/trials', [TrialController::class, 'index']);
    Route::post('/trials/batch', [TrialController::class, 'batch']);
    Route::patch('/trials/{client_uuid}', [TrialController::class, 'update']);
    Route::delete('/trials/{client_uuid}', [TrialController::class, 'destroy']);

    Route::get('/skip-dates', [SkipDateController::class, 'index']);
    Route::put('/skip-dates/{date}', [SkipDateController::class, 'update']);
    Route::delete('/skip-dates/{date}', [SkipDateController::class, 'destroy']);

    Route::get('/universities', [UniversityController::class, 'index']);
    Route::get('/universities/{university}', [UniversityController::class, 'show'])->whereNumber('university');
    Route::get('/universities/{university}/campuses', [UniversityController::class, 'campuses'])->whereNumber('university');

    Route::get('/habits', [MorningHabitController::class, 'index']);
    Route::post('/habits', [MorningHabitController::class, 'store']);
    Route::patch('/habits/{id}', [MorningHabitController::class, 'update'])->whereNumber('id');
    Route::delete('/habits/{id}', [MorningHabitController::class, 'destroy'])->whereNumber('id');
    Route::put('/habits/{id}/check/{date}', [MorningHabitController::class, 'check'])->whereNumber('id');
    Route::delete('/habits/{id}/check/{date}', [MorningHabitController::class, 'uncheck'])->whereNumber('id');

    Route::get('/wakeup-feedbacks', [WakeupFeedbackController::class, 'index']);
    Route::put('/wakeup-feedbacks/{date}', [WakeupFeedbackController::class, 'upsert']);

    Route::post('/routes/plan', [RouteController::class, 'plan'])->middleware('throttle:30,1');
    Route::get('/route-trips/history', [RouteTripController::class, 'history']);
    Route::post('/route-trips', [RouteTripController::class, 'store']);
    Route::post('/route-trips/{id}/complete', [RouteTripController::class, 'complete'])->whereNumber('id');
    Route::delete('/route-trips/{id}', [RouteTripController::class, 'destroy'])->whereNumber('id');
    Route::delete('/route-trips', [RouteTripController::class, 'destroyAll']);

    Route::get('/bootstrap', [BootstrapController::class, 'show']);
});
