<?php

namespace App\Exceptions;

use Exception;

class InvalidGoogleToken extends Exception
{
    public function __construct(string $message = 'Login Google gagal. Coba lagi.')
    {
        parent::__construct($message);
    }
}
