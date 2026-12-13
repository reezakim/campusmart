<?php

namespace Tests\Feature;

use App\Models\Place;
use App\Models\RouteTrip;
use App\Models\User;
use App\Services\Routing\RouteFingerprint;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\Client\ConnectionException;
use Illuminate\Support\Facades\Config;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class RoutePlanningAndTripTest extends TestCase
{
    use RefreshDatabase;

    private function fakeValhallaTrip(float $lengthKm = 12.0, int $timeSec = 1800, bool $toll = false): array
    {
        return [
            'summary' => [
                'length' => $lengthKm,
                'time' => $timeSec,
                'has_toll' => $toll,
                'has_highway' => false,
                'has_ferry' => false,
            ],
            'legs' => [
                [
                    'shape' => '_p~iF~ps|U_ulLnnqC',
                    'maneuvers' => [
                        [
                            'instruction' => 'Mulai ke arah timur di Jl. Dipatiukur.',
                            'length' => 1.5,
                            'time' => 240,
                            'type' => 1,
                            'begin_shape_index' => 0,
                            'end_shape_index' => 1,
                            'street_names' => ['Jl. Dipatiukur'],
                        ],
                        [
                            'instruction' => 'Tiba di tujuan.',
                            'length' => 0.0,
                            'time' => 0,
                            'type' => 4,
                            'begin_shape_index' => 1,
                            'end_shape_index' => 1,
                        ],
                    ],
                ],
            ],
        ];
    }

    public function test_guest_is_rejected_on_route_and_trip_endpoints(): void
    {
        $this->postJson('/api/routes/plan', [])->assertUnauthorized();
        $this->getJson('/api/route-trips/history')->assertUnauthorized();
        $this->postJson('/api/route-trips', [])->assertUnauthorized();
        $this->postJson('/api/route-trips/1/complete', [])->assertUnauthorized();
        $this->deleteJson('/api/route-trips/1')->assertUnauthorized();
        $this->deleteJson('/api/route-trips')->assertUnauthorized();
    }

    public function test_route_plan_validates_inputs_and_maps_all_four_travel_modes(): void
    {
        Sanctum::actingAs(User::factory()->create());
        Config::set('services.valhalla.base_url', 'http://valhalla.internal:8002');

        $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => 95.0, 'lng' => 107.6],
            'destination' => ['lat' => -6.93, 'lng' => 107.71],
            'transport_mode' => 'jetpack',
            'alternatives' => 5,
        ])->assertStatus(422)->assertJsonValidationErrors(['origin.lat', 'transport_mode', 'alternatives']);

        $expectedCostings = [
            'motorcycle' => 'motor_scooter',
            'car' => 'auto',
            'bicycle' => 'bicycle',
            'walking' => 'pedestrian',
        ];

        foreach ($expectedCostings as $mode => $expectedCosting) {
            $capturedCosting = null;
            Http::fake(function ($request) use (&$capturedCosting) {
                $capturedCosting = $request['costing'] ?? null;

                return Http::response([
                    'trip' => $this->fakeValhallaTrip(12.0, 1800),
                    'alternates' => [
                        ['trip' => $this->fakeValhallaTrip(14.5, 2000, true)],
                    ],
                ], 200);
            });

            $res = $this->postJson('/api/routes/plan', [
                'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
                'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
                'transport_mode' => $mode,
                'alternatives' => 2,
            ])->assertOk();

            $this->assertSame($expectedCosting, $capturedCosting);
            $res->assertJsonPath('data.live_traffic_available', false)
                ->assertJsonCount(2, 'data.routes')
                ->assertJsonPath('data.routes.0.costing_profile', $expectedCosting)
                ->assertJsonPath('data.routes.0.distance_meters', 12000)
                ->assertJsonPath('data.routes.0.duration_seconds', 1800)
                ->assertJsonPath('data.routes.0.average_speed_kmh', 24)
                ->assertJsonPath('data.routes.0.estimate_source', 'routing_baseline')
                ->assertJsonPath('data.routes.1.has_toll', true);
        }
    }

    public function test_motorcycle_no_route_does_not_silently_fallback_to_car(): void
    {
        Sanctum::actingAs(User::factory()->create());
        Config::set('services.valhalla.base_url', 'http://valhalla.internal:8002');

        Http::fake([
            'http://valhalla.internal:8002/route' => Http::response([
                'error_code' => 442,
                'error' => 'No path could be found for input',
            ], 400),
        ]);

        $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'motorcycle',
        ])
            ->assertStatus(422)
            ->assertJsonPath('error_code', 'no_route');

        // Must never silently retry with auto costing.
        Http::assertSentCount(1);
    }

    public function test_provider_unconfigured_timeout_and_malformed_responses_return_safe_503_without_logging_coords(): void
    {
        Sanctum::actingAs(User::factory()->create());
        Log::spy();

        Config::set('services.valhalla.base_url', '');
        $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'motorcycle',
        ])->assertStatus(503)->assertJsonPath('error_code', 'provider_unconfigured');

        Config::set('services.valhalla.base_url', 'http://valhalla.internal:8002');
        Http::fake(function () {
            throw new ConnectionException('Connection timed out');
        });
        $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'motorcycle',
        ])->assertStatus(503)->assertJsonPath('error_code', 'timeout');

        Log::shouldNotHaveReceived('info');
        Log::shouldNotHaveReceived('debug');
        Log::shouldNotHaveReceived('error');
    }

    public function test_malformed_valhalla_response_returns_safe_503(): void
    {
        Sanctum::actingAs(User::factory()->create());
        Config::set('services.valhalla.base_url', 'http://valhalla.internal:8002');
        Http::fake(['*' => Http::response(['unexpected' => true], 200)]);

        $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'car',
        ])->assertStatus(503)->assertJsonPath('error_code', 'invalid_response');
    }

    public function test_personal_historical_eta_requires_five_opted_in_samples_and_reverts_on_delete(): void
    {
        $user = User::factory()->create(['timezone' => 'Asia/Jakarta']);
        Sanctum::actingAs($user);
        Config::set('services.valhalla.base_url', 'http://valhalla.internal:8002');

        Http::fake([
            'http://valhalla.internal:8002/route' => Http::response([
                'trip' => $this->fakeValhallaTrip(12.0, 1500),
            ], 200),
        ]);

        $fingerprint = RouteFingerprint::forEndpoints(-6.8915, 107.6107, -6.9311, 107.7175, 'motorcycle');

        // Seed 4 opted-in completed trips + 2 non-consenting trips -> still below threshold (5)
        foreach ([1200, 1500, 1800, 2100] as $sec) {
            RouteTrip::create([
                'user_id' => $user->id,
                'transport_mode' => 'motorcycle',
                'costing_profile' => 'motor_scooter',
                'route_fingerprint' => $fingerprint,
                'planned_distance_meters' => 12000,
                'planned_duration_seconds' => 1500,
                'actual_duration_seconds' => $sec,
                'started_at' => now()->subDays(2),
                'completed_at' => now()->subDays(2)->addSeconds($sec),
                'status' => 'completed',
                'weekday' => 1,
                'departure_bucket' => 'morning_rush',
                'estimate_source' => 'routing_baseline',
                'consent_for_eta' => true,
            ]);
        }

        RouteTrip::create([
            'user_id' => $user->id,
            'transport_mode' => 'motorcycle',
            'costing_profile' => 'motor_scooter',
            'route_fingerprint' => $fingerprint,
            'planned_distance_meters' => 12000,
            'planned_duration_seconds' => 1500,
            'actual_duration_seconds' => 3000,
            'started_at' => now()->subDay(),
            'completed_at' => now()->subDay()->addSeconds(3000),
            'status' => 'completed',
            'weekday' => 1,
            'departure_bucket' => 'morning_rush',
            'estimate_source' => 'routing_baseline',
            'consent_for_eta' => false,
        ]);

        $belowThreshold = $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'motorcycle',
        ])->assertOk();

        $belowThreshold
            ->assertJsonPath('data.routes.0.estimate_source', 'routing_baseline')
            ->assertJsonPath('data.routes.0.sample_count', 0)
            ->assertJsonPath('data.routes.0.duration_seconds', 1500);

        // Add 5th opted-in trip -> [1200, 1500, 1800, 2100, 2400]: median = 1800, P80 = 2160
        $fifth = RouteTrip::create([
            'user_id' => $user->id,
            'transport_mode' => 'motorcycle',
            'costing_profile' => 'motor_scooter',
            'route_fingerprint' => $fingerprint,
            'planned_distance_meters' => 12000,
            'planned_duration_seconds' => 1500,
            'actual_duration_seconds' => 2400,
            'started_at' => now()->subHours(5),
            'completed_at' => now()->subHours(5)->addSeconds(2400),
            'status' => 'completed',
            'weekday' => 1,
            'departure_bucket' => 'morning_rush',
            'estimate_source' => 'routing_baseline',
            'consent_for_eta' => true,
        ]);

        $learned = $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'motorcycle',
        ])->assertOk();

        $learned
            ->assertJsonPath('data.routes.0.estimate_source', 'historical_personal')
            ->assertJsonPath('data.routes.0.sample_count', 5)
            ->assertJsonPath('data.routes.0.duration_seconds', 1800)
            ->assertJsonPath('data.routes.0.historical_median_seconds', 1800)
            ->assertJsonPath('data.routes.0.historical_p80_seconds', 2160);

        // Deleting 5th trip drops samples back to 4 -> reverts to routing_baseline
        $this->deleteJson("/api/route-trips/{$fifth->id}")->assertNoContent();

        $reverted = $this->postJson('/api/routes/plan', [
            'origin' => ['lat' => -6.8915, 'lng' => 107.6107],
            'destination' => ['lat' => -6.9311, 'lng' => 107.7175],
            'transport_mode' => 'motorcycle',
        ])->assertOk();

        $reverted->assertJsonPath('data.routes.0.estimate_source', 'routing_baseline');
    }

    public function test_trip_lifecycle_and_user_isolation(): void
    {
        $owner = User::factory()->create();
        $other = User::factory()->create();
        $otherPlace = Place::factory()->create(['user_id' => $other->id, 'kind' => 'home']);

        Sanctum::actingAs($owner);

        // Cannot attach another user's place
        $this->postJson('/api/route-trips', [
            'transport_mode' => 'motorcycle',
            'route_fingerprint' => str_repeat('a', 64),
            'origin_place_id' => $otherPlace->id,
            'planned_distance_meters' => 8000,
            'planned_duration_seconds' => 1200,
        ])->assertStatus(422);

        $tripId = $this->postJson('/api/route-trips', [
            'transport_mode' => 'motorcycle',
            'route_fingerprint' => str_repeat('a', 64),
            'origin_label' => 'Kos',
            'destination_label' => 'Kampus',
            'planned_distance_meters' => 8000,
            'planned_duration_seconds' => 1200,
            'consent_for_eta' => false,
        ])->assertCreated()->json('data.id');

        // Other user cannot complete or delete owner's trip
        Sanctum::actingAs($other);
        $this->postJson("/api/route-trips/{$tripId}/complete", [
            'status' => 'completed',
            'actual_duration_seconds' => 1300,
        ])->assertNotFound();
        $this->deleteJson("/api/route-trips/{$tripId}")->assertNotFound();

        // Owner completes trip with explicit opt-in consent
        Sanctum::actingAs($owner);
        $this->postJson("/api/route-trips/{$tripId}/complete", [
            'status' => 'completed',
            'actual_duration_seconds' => 1320,
            'consent_for_eta' => true,
        ])
            ->assertOk()
            ->assertJsonPath('data.status', 'completed')
            ->assertJsonPath('data.actual_duration_seconds', 1320)
            ->assertJsonPath('data.consent_for_eta', true);

        $this->getJson('/api/route-trips/history')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        $this->deleteJson('/api/route-trips')->assertNoContent();
        $this->assertDatabaseCount('route_trips', 0);
    }
}
