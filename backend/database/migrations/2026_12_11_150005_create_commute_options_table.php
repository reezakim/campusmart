<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('commute_options', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->enum('transport', ['motorcycle', 'car', 'ride_hailing', 'bus', 'train', 'walk', 'bicycle']);
            $table->enum('mode', ['manual', 'trial']);
            $table->unsignedSmallInteger('manual_minutes');
            $table->boolean('is_primary')->default(false);
            $table->timestamps();
            $table->unique(['user_id', 'transport']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('commute_options');
    }
};
