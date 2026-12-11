<?php

namespace App\Http\Controllers\Api;

use App\Actions\CreateNewUser;
use App\Exceptions\InvalidGoogleToken;
use App\Http\Controllers\Controller;
use App\Http\Requests\Auth\GoogleLoginRequest;
use App\Http\Resources\UserResource;
use App\Models\User;
use App\Services\Auth\GoogleTokenVerifier;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class AuthController extends Controller
{
    public function google(GoogleLoginRequest $request, GoogleTokenVerifier $verifier, CreateNewUser $createNewUser): JsonResponse
    {
        try {
            $identity = $verifier->verify($request->string('id_token')->toString());
        } catch (InvalidGoogleToken $e) {
            return response()->json(['message' => $e->getMessage()], 401);
        }

        if (! $this->domainAllowed($identity->email)) {
            return response()->json(['message' => 'Gunakan email kampus kamu.'], 403);
        }

        $user = User::where('google_sub', $identity->sub)->first();
        $isNewUser = $user === null;

        if ($isNewUser) {
            $user = $createNewUser->execute($identity);
        } else {
            $user->update([
                'name' => $identity->name,
                'avatar_url' => $identity->picture,
                'last_login_at' => now(),
            ]);
        }

        $token = $user->createToken('android:'.($request->input('device_name') ?: 'Android'))->plainTextToken;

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
