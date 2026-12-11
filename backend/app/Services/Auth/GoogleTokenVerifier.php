<?php

namespace App\Services\Auth;

use App\Exceptions\InvalidGoogleToken;

interface GoogleTokenVerifier
{
    /**
     * @throws InvalidGoogleToken
     */
    public function verify(string $idToken): GoogleIdentity;
}
