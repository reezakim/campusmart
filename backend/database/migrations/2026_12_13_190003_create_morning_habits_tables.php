<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('morning_habits', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('title', 80);
            $table->unsignedTinyInteger('sort_order')->default(1);
            $table->boolean('is_active')->default(true);
            $table->timestamps();

            $table->index(['user_id', 'sort_order']);
        });

        Schema::create('morning_habit_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->foreignId('morning_habit_id')->constrained('morning_habits')->cascadeOnDelete();
            $table->date('log_date');
            $table->timestamp('completed_at');
            $table->timestamps();

            $table->unique(['morning_habit_id', 'log_date']);
            $table->index(['user_id', 'log_date']);
        });

        Schema::create('wakeup_feedbacks', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->date('feedback_date');
            $table->timestamp('planned_wake_at');
            $table->timestamp('actual_wake_at');
            $table->smallInteger('delay_minutes');
            $table->string('note', 160)->nullable();
            $table->timestamps();

            $table->unique(['user_id', 'feedback_date']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('wakeup_feedbacks');
        Schema::dropIfExists('morning_habit_logs');
        Schema::dropIfExists('morning_habits');
    }
};
