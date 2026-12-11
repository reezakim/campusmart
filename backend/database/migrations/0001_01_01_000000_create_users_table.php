<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('users', function (Blueprint $table) {
            $table->id();
            $table->string('google_sub', 64)->unique();
            $table->string('email', 191)->unique();
            $table->string('name', 80);
            $table->string('nickname', 40)->nullable();
            $table->string('avatar_url', 500)->nullable();
            $table->string('timezone', 40)->default('Asia/Jakarta');
            $table->enum('onboarding_step', ['profile', 'address', 'schedule', 'routine', 'commute', 'summary', 'done'])->default('profile');
            $table->dateTime('last_login_at')->nullable();
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('users');
    }
};
