<?php

namespace Tests\Unit;

use App\Exceptions\InvalidGoogleToken;
use App\Services\Auth\FirebaseJwtGoogleTokenVerifier;
use Firebase\JWT\JWT;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class GoogleTokenVerifierTest extends TestCase
{
    use RefreshDatabase;

    private $privateKey;

    private array $jwk;

    protected function setUp(): void
    {
        parent::setUp();

        Cache::flush();
        config()->set('services.google.web_client_id', 'test-client-id');
        config()->set('services.google.jwks_url', 'https://example.test/certs');

        $resource = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
        openssl_pkey_export($resource, $privateKey);
        $this->privateKey = $privateKey;
        $details = openssl_pkey_get_details($resource);
        $this->jwk = [
            'kty' => 'RSA',
            'kid' => 'test-kid',
            'use' => 'sig',
            'alg' => 'RS256',
            'n' => $this->base64Url($details['rsa']['n']),
            'e' => $this->base64Url($details['rsa']['e']),
        ];

        Http::fake([
            'https://example.test/certs' => Http::response(['keys' => [$this->jwk]]),
        ]);
    }

    private function base64Url(string $bytes): string
    {
        return rtrim(strtr(base64_encode($bytes), '+/', '-_'), '=');
    }

    private function token(array $overrides = []): string
    {
        $payload = array_merge([
            'sub' => '1234567890',
            'email' => 'Dina@Example.com',
            'name' => 'Dina Pratiwi',
            'picture' => 'https://example.com/a.png',
            'email_verified' => true,
            'iss' => 'https://accounts.google.com',
            'aud' => 'test-client-id',
            'iat' => time(),
            'exp' => time() + 3600,
        ], $overrides);

        return JWT::encode($payload, $this->privateKey, 'RS256', 'test-kid');
    }

    public function test_valid_token_is_accepted(): void
    {
        $identity = (new FirebaseJwtGoogleTokenVerifier)->verify($this->token());

        $this->assertSame('1234567890', $identity->sub);
        $this->assertSame('dina@example.com', $identity->email);
        $this->assertSame('Dina Pratiwi', $identity->name);
    }

    public function test_wrong_audience_is_rejected(): void
    {
        $this->expectException(InvalidGoogleToken::class);

        (new FirebaseJwtGoogleTokenVerifier)->verify($this->token(['aud' => 'other-client']));
    }

    public function test_wrong_issuer_is_rejected(): void
    {
        $this->expectException(InvalidGoogleToken::class);

        (new FirebaseJwtGoogleTokenVerifier)->verify($this->token(['iss' => 'https://evil.example']));
    }

    public function test_expired_token_is_rejected(): void
    {
        $this->expectException(InvalidGoogleToken::class);

        (new FirebaseJwtGoogleTokenVerifier)->verify($this->token(['exp' => time() - 60]));
    }

    public function test_unverified_email_is_rejected(): void
    {
        $this->expectException(InvalidGoogleToken::class);

        (new FirebaseJwtGoogleTokenVerifier)->verify($this->token(['email_verified' => false]));
    }

    public function test_bad_signature_is_rejected(): void
    {
        $other = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
        openssl_pkey_export($other, $otherKey);

        $token = JWT::encode([
            'sub' => '1', 'email' => 'a@b.c', 'name' => 'A', 'email_verified' => true,
            'iss' => 'accounts.google.com', 'aud' => 'test-client-id',
            'iat' => time(), 'exp' => time() + 3600,
        ], $otherKey, 'RS256', 'test-kid');

        $this->expectException(InvalidGoogleToken::class);

        (new FirebaseJwtGoogleTokenVerifier)->verify($token);
    }
}
