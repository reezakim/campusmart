# Stage 1: Build Vue 3 + TypeScript + Tailwind + Inertia assets
FROM node:22-slim AS assets
WORKDIR /app
COPY web-rust/package.json web-rust/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY web-rust/tsconfig.json web-rust/vite.config.ts ./
COPY web-rust/resources ./resources
RUN npm run typecheck && npm run build

# Stage 2: Build Laravel Rust binary (release mode)
FROM rust:1-slim-bookworm AS builder
ARG CARGO_BUILD_JOBS=2
ENV CARGO_BUILD_JOBS=${CARGO_BUILD_JOBS}
RUN apt-get update && apt-get install -y --no-install-recommends pkg-config libssl-dev ca-certificates \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /work/web-rust
COPY web-rust/Cargo.toml web-rust/Cargo.lock ./
COPY web-rust/src ./src
COPY web-rust/resources/views ./resources/views
RUN cargo build --release --locked

# Stage 3: Minimal production runtime
FROM debian:bookworm-slim AS runtime
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 1000 --create-home appuser
WORKDIR /app
COPY --from=builder /work/web-rust/target/release/campusmart-web /app/campusmart-web
COPY --from=assets /app/public/build /app/public/build
COPY web-rust/resources/views /app/resources/views
RUN mkdir -p /app/storage/framework/sessions /app/storage/logs \
 && chown -R appuser:appuser /app/storage /app/public /app/resources

USER appuser
ENV APP_BASE_PATH=/app \
    SERVER_HOST=0.0.0.0 \
    SERVER_PORT=8080 \
    INERTIA_SSR=false

EXPOSE 8080
HEALTHCHECK --interval=20s --timeout=5s --retries=5 --start-period=10s \
  CMD curl -fsS http://127.0.0.1:8080/web-health >/dev/null || exit 1

CMD ["/app/campusmart-web"]
