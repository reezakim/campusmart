FROM php:8.4-fpm-bookworm
RUN apt-get update && apt-get install -y --no-install-recommends git unzip libzip-dev libicu-dev libsqlite3-dev \
 && docker-php-ext-install pdo_mysql pdo_sqlite intl zip bcmath opcache \
 && rm -rf /var/lib/apt/lists/*
COPY --from=composer:2 /usr/bin/composer /usr/bin/composer
COPY docker/php/entrypoint.sh /usr/local/bin/campusmart-entrypoint
RUN chmod +x /usr/local/bin/campusmart-entrypoint
ENV APP_ENV=production \
    APP_DEBUG=false
WORKDIR /var/www/html
COPY backend/ ./
RUN composer install --optimize-autoloader --no-interaction \
 && chown -R www-data:www-data storage bootstrap/cache
USER www-data

ENTRYPOINT ["campusmart-entrypoint"]
