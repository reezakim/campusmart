<?php

return [

    /*
    |--------------------------------------------------------------------------
    | Third Party Services
    |--------------------------------------------------------------------------
    |
    | This file is for storing the credentials for third party services such
    | as Resend, Postmark, AWS, and more. This file provides the de facto
    | location for this type of information, allowing packages to have
    | a conventional file to locate the various service credentials.
    |
    */

    'postmark' => [
        'key' => env('POSTMARK_API_KEY'),
    ],

    'resend' => [
        'key' => env('RESEND_API_KEY'),
    ],

    'ses' => [
        'key' => env('AWS_ACCESS_KEY_ID'),
        'secret' => env('AWS_SECRET_ACCESS_KEY'),
        'region' => env('AWS_DEFAULT_REGION', 'us-east-1'),
    ],

    'slack' => [
        'notifications' => [
            'bot_user_oauth_token' => env('SLACK_BOT_USER_OAUTH_TOKEN'),
            'channel' => env('SLACK_BOT_USER_DEFAULT_CHANNEL'),
        ],
    ],

    'google' => [
        'web_client_id' => env('GOOGLE_WEB_CLIENT_ID'),
        'jwks_url' => env('GOOGLE_JWKS_URL', 'https://www.googleapis.com/oauth2/v3/certs'),
        'allowed_email_domains' => env('ALLOWED_EMAIL_DOMAINS', ''),
    ],

    'valhalla' => [
        'base_url' => rtrim((string) env('VALHALLA_BASE_URL', ''), '/'),
        'timeout_seconds' => (int) env('VALHALLA_TIMEOUT_SECONDS', 10),
        'connect_timeout_seconds' => (int) env('VALHALLA_CONNECT_TIMEOUT_SECONDS', 3),
        'region_label' => env('VALHALLA_REGION_LABEL', 'Jawa (Bandung & Jawa Barat)'),
        'history_min_samples' => (int) env('ROUTE_HISTORY_MIN_SAMPLES', 5),
        'route_ttl_minutes' => (int) env('ROUTE_ESTIMATE_TTL_MINUTES', 180),
    ],

];
