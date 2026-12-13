<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('route_trips', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->enum('transport_mode', ['motorcycle', 'car', 'bicycle', 'walking']);
            $table->string('costing_profile', 32);
            $table->string('route_fingerprint', 64)->index();
            $table->foreignId('origin_place_id')->nullable()->constrained('places')->nullOnDelete();
            $table->foreignId('destination_place_id')->nullable()->constrained('places')->nullOnDelete();
            $table->string('origin_label', 80)->nullable();
            $table->string('destination_label', 80)->nullable();
            $table->unsignedInteger('planned_distance_meters');
            $table->unsignedInteger('planned_duration_seconds');
            $table->unsignedInteger('actual_duration_seconds')->nullable();
            $table->timestamp('started_at');
            $table->timestamp('completed_at')->nullable();
            $table->enum('status', ['in_progress', 'completed', 'cancelled'])->default('in_progress');
            $table->unsignedTinyInteger('weekday');
            $table->string('departure_bucket', 24);
            $table->string('estimate_source', 32)->default('routing_baseline');
            $table->boolean('consent_for_eta')->default(false);
            $table->timestamps();

            $table->index(['user_id', 'route_fingerprint', 'transport_mode', 'status'], 'route_trips_eta_lookup_idx');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('route_trips');
    }
};
