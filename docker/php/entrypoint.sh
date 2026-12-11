#!/bin/sh
set -e

if [ "${APP_ENV:-production}" != "local" ] && [ "${APP_ENV:-production}" != "testing" ]; then
    php artisan config:cache
    php artisan route:cache
fi

exec php-fpm
