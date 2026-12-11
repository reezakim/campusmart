<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('duration_trials', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->char('client_uuid', 36)->unique();
            $table->enum('subject_type', ['activity', 'commute']);
            $table->string('subject_key', 32);
            $table->dateTime('started_at');
            $table->dateTime('ended_at');
            $table->unsignedInteger('duration_seconds');
            $table->enum('status', ['kept', 'discarded'])->default('kept');
            $table->timestamps();
            $table->index(['user_id', 'subject_type', 'subject_key', 'ended_at'], 'trials_subject_ended_idx');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('duration_trials');
    }
};
