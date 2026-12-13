<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('universities', function (Blueprint $table) {
            $table->id();
            $table->string('source_system', 40);
            $table->string('source_code', 32);
            $table->string('npsn', 32)->nullable()->index();
            $table->string('name', 180);
            $table->string('normalized_name', 180)->index();
            $table->string('institution_type', 60)->nullable();
            $table->string('institution_group', 60)->nullable();
            $table->string('institution_group_code', 20)->nullable();
            $table->string('province', 80)->nullable();
            $table->string('regency', 80)->nullable();
            $table->string('accreditation_status', 60)->nullable();
            $table->string('source_dataset', 180);
            $table->string('source_academic_year', 32)->nullable();
            $table->date('source_published_at')->nullable();
            $table->string('source_url', 255)->nullable();
            $table->timestamp('last_imported_at')->nullable();
            $table->json('source_metadata')->nullable();
            $table->timestamps();

            $table->unique(['source_system', 'source_code']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('universities');
    }
};
