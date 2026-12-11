<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('routine_activities', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('key', 32);
            $table->string('label', 40);
            $table->string('icon', 32);
            $table->enum('mode', ['manual', 'trial'])->default('manual');
            $table->unsignedSmallInteger('manual_minutes');
            $table->boolean('is_enabled')->default(true);
            $table->unsignedTinyInteger('sort_order');
            $table->timestamps();
            $table->unique(['user_id', 'key']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('routine_activities');
    }
};
