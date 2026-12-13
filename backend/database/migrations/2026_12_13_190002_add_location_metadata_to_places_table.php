<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('places', function (Blueprint $table) {
            $table->string('coordinate_source', 40)->nullable()->after('lng');
            $table->foreignId('university_id')
                ->nullable()
                ->after('coordinate_source')
                ->constrained('universities')
                ->nullOnDelete();
            $table->foreignId('university_campus_id')
                ->nullable()
                ->after('university_id')
                ->constrained('university_campuses')
                ->nullOnDelete();
        });
    }

    public function down(): void
    {
        Schema::table('places', function (Blueprint $table) {
            $table->dropConstrainedForeignId('university_campus_id');
            $table->dropConstrainedForeignId('university_id');
            $table->dropColumn('coordinate_source');
        });
    }
};
