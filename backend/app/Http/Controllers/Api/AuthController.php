<?php

namespace App\Http\Controllers\Api;

use App\Actions\CreateNewUser;
use App\Exceptions\InvalidGoogleToken;
use App\Http\Controllers\Controller;
use App\Http\Requests\Auth\GoogleLoginRequest;
use App\Http\Requests\Auth\LoginRequest;
use App\Http\Requests\Auth\RegisterRequest;
use App\Http\Resources\UserResource;
use App\Models\User;
use App\Services\Auth\GoogleTokenVerifier;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;

class AuthController extends Controller
{
    public function register(RegisterRequest $request, CreateNewUser $createNewUser): JsonResponse
    {
        $email = $request->string('email')->toString();

        if (! $this->domainAllowed($email)) {
            return response()->json(['message' => 'Gunakan email kampus kamu.'], 403);
        }

        $user = $createNewUser->executeWithPassword(
            name: $request->string('name')->toString(),
            email: $email,
            password: $request->string('password')->toString(),
        );

        $token = $user->createToken($this->tokenName($request))->plainTextToken;

        return response()->json([
            'data' => [
                'token' => $token,
                'is_new_user' => true,
                'user' => (new UserResource($user->load('profile', 'settings')))->resolve(),
            ],
        ], 201);
    }

    public function login(LoginRequest $request): JsonResponse
    {
        $email = $request->string('email')->toString();
        $password = $request->string('password')->toString();

        $user = User::where('email', $email)->first();

        if ($user === null) {
            return response()->json([
                'message' => 'Email atau kata sandi salah.',
                'errors' => ['email' => ['Email atau kata sandi salah.']],
            ], 422);
        }

        if ($user->password === null) {
            return response()->json([
                'message' => 'Akun ini terdaftar lewat Google. Gunakan tombol Masuk dengan Google.',
                'errors' => ['email' => ['Akun ini terdaftar lewat Google. Gunakan tombol Masuk dengan Google.']],
            ], 422);
        }

        if (! Hash::check($password, $user->password)) {
            return response()->json([
                'message' => 'Email atau kata sandi salah.',
                'errors' => ['email' => ['Email atau kata sandi salah.']],
            ], 422);
        }

        if (! $this->domainAllowed($user->email)) {
            return response()->json(['message' => 'Gunakan email kampus kamu.'], 403);
        }

        $user->update(['last_login_at' => now()]);
        $token = $user->createToken($this->tokenName($request))->plainTextToken;

        return response()->json([
            'data' => [
                'token' => $token,
                'is_new_user' => false,
                'user' => (new UserResource($user->load('profile', 'settings')))->resolve(),
            ],
        ]);
    }

    public function google(GoogleLoginRequest $request, GoogleTokenVerifier $verifier, CreateNewUser $createNewUser): JsonResponse
    {
        try {
            $identity = $verifier->verify($request->string('id_token')->toString());
        } catch (InvalidGoogleToken $e) {
            return response()->json(['message' => $e->getMessage()], 401);
        }

        $email = strtolower(trim($identity->email));

        if (! $this->domainAllowed($email)) {
            return response()->json(['message' => 'Gunakan email kampus kamu.'], 403);
        }

        $user = User::where('google_sub', $identity->sub)->first()
            ?? User::where('email', $email)->first();
        $isNewUser = $user === null;

        if ($isNewUser) {
            $user = $createNewUser->execute($identity);
        } else {
            $user->update([
                'google_sub' => $user->google_sub ?: $identity->sub,
                'name' => $identity->name,
                'avatar_url' => $identity->picture,
                'last_login_at' => now(),
            ]);
        }

        $token = $user->createToken($this->tokenName($request))->plainTextToken;

        return response()->json([
            'data' => [
                'token' => $token,
                'is_new_user' => $isNewUser,
                'user' => (new UserResource($user->load('profile', 'settings')))->resolve(),
            ],
        ]);
    }

    public function logout(Request $request): JsonResponse
    {
        $request->user()->currentAccessToken()->delete();

        return response()->json(null, 204);
    }

    private function tokenName(Request $request): string
    {
        $device = trim((string) $request->input('device_name', ''));

        if ($device === '') {
            return 'android:Android';
        }

        if (str_starts_with(strtolower($device), 'campusmart web')) {
            return 'web:'.$device;
        }

        return 'android:'.$device;
    }

    private function domainAllowed(string $email): bool
    {
        $domains = array_filter(array_map('trim', explode(',', (string) config('services.google.allowed_email_domains'))));

        if ($domains === []) {
            return true;
        }

        foreach ($domains as $domain) {
            if (str_ends_with($email, '@'.ltrim($domain, '@'))) {
                return true;
            }
        }

        return false;
    }
}
