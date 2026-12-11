<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('user_settings', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->unique()->constrained()->cascadeOnDelete();
            $table->unsignedTinyInteger('arrive_early_minutes')->default(10);
            $table->unsignedTinyInteger('traffic_buffer_minutes')->default(0);
            $table->unsignedTinyInteger('wake_grace_minutes')->default(5);
            $table->boolean('wake_alarm_enabled')->default(true);
            $table->boolean('depart_alarm_enabled')->default(true);
            $table->boolean('depart_reminder_enabled')->default(true);
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('user_settings');
    }
};
