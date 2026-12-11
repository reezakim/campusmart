<?php

namespace App\Providers;

use App\Services\Auth\FirebaseJwtGoogleTokenVerifier;
use App\Services\Auth\GoogleTokenVerifier;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        $this->app->bind(GoogleTokenVerifier::class, FirebaseJwtGoogleTokenVerifier::class);
    }

    public function boot(): void
    {
        //
    }
}
