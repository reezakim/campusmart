<?php

namespace App\Services\Routing;

use RuntimeException;

class RoutingException extends RuntimeException
{
    public function __construct(
        public readonly string $errorCode,
        string $message,
        public readonly int $httpStatus = 503,
    ) {
        parent::__construct($message);
    }
}
