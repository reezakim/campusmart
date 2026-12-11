<?php

namespace App\Services\Auth;

use App\Exceptions\InvalidGoogleToken;
use Firebase\JWT\JWK;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;

class FirebaseJwtGoogleTokenVerifier implements GoogleTokenVerifier
{
    public function verify(string $idToken): GoogleIdentity
    {
        $jwks = Cache::remember('google_jwks', 3600, function (): array {
            $response = Http::timeout(10)->get(config('services.google.jwks_url'));

            if (! $response->successful() || ! is_array($response->json('keys'))) {
                throw new InvalidGoogleToken;
            }

            return $response->json();
        });

        try {
            $keys = JWK::parseKeySet($jwks, 'RS256');
            $payload = (array) JWT::decode($idToken, $keys);
        } catch (\Throwable) {
            throw new InvalidGoogleToken;
        }

        $issuer = $payload['iss'] ?? null;
        if (! in_array($issuer, ['accounts.google.com', 'https://accounts.google.com'], true)) {
            throw new InvalidGoogleToken;
        }

        if (($payload['aud'] ?? null) !== config('services.google.web_client_id')) {
            throw new InvalidGoogleToken;
        }

        if (($payload['email_verified'] ?? false) !== true) {
            throw new InvalidGoogleToken;
        }

        if (! isset($payload['sub'], $payload['email'], $payload['name'])) {
            throw new InvalidGoogleToken;
        }

        return new GoogleIdentity(
            sub: (string) $payload['sub'],
            email: strtolower((string) $payload['email']),
            name: (string) $payload['name'],
            picture: isset($payload['picture']) ? (string) $payload['picture'] : null,
            emailVerified: true,
        );
    }
}
