<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('university_campuses', function (Blueprint $table) {
            $table->id();
            $table->foreignId('university_id')->constrained('universities')->cascadeOnDelete();
            $table->string('name', 180);
            $table->string('address', 255)->nullable();
            $table->string('province', 80)->nullable();
            $table->string('regency', 80)->nullable();
            $table->decimal('lat', 10, 7)->nullable();
            $table->decimal('lng', 10, 7)->nullable();
            $table->string('coordinate_source', 40)->nullable();
            $table->string('external_reference', 180)->nullable();
            $table->boolean('is_primary')->default(false);
            $table->timestamp('verified_at')->nullable();
            $table->timestamps();

            $table->index(['university_id', 'is_primary']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('university_campuses');
    }
};
