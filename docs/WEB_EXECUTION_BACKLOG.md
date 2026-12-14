# WEB-RUST-004 — End-to-End Execution Backlog

## Execution rule

This backlog is ordered by dependency, but the user explicitly authorizes Antigravity to complete the **entire web initiative in one continuous execution** without pausing for approval between tasks. The agent must still checkpoint, test, and commit logical chunks. A genuine blocker may be documented, but unrelated tasks should continue where safe.

This is a scoped exception to the older `AGENTS.md` instruction “one session = one task / stop after one task” for this user-approved web initiative only. Do not weaken or globally rewrite existing engineering safeguards.

## Phase 0 — Audit and ADR

### WEB-00.1 Repository audit

- Check branch, commit, working tree, untracked files, and local changes.
- Read `AGENTS.md`, PRD, architecture, API, decisions, design, deployment, progress, V2 specs, Android source, backend routes/controllers, Docker Compose and Nginx config.
- Inspect actual Laravel Rust official docs and CLI version at execution time.
- Confirm Rust >=1.99 and Node LTS available in build environment.
- Record baseline test results where practical.

**Acceptance:** report actual baseline, no destructive changes, list current web/API/Android modules. Existing dirty changes preserved.

### WEB-00.2 ADR

Append an ADR to `docs/DECISIONS.md` documenting:

- Laravel Rust beta (version pinned).
- Vue 3 + TypeScript + Inertia.
- Rust as web BFF, PHP API remains canonical.
- API token kept server-side only.
- No duplicate domain database/schema.
- MariaDB remains canonical DB.
- Browser alarm/background location capability boundaries.

**Acceptance:** decision has context, options, selected approach, consequences, rollback plan.

## Phase 1 — Scaffold and local runtime

### WEB-01.1 Create Laravel Rust app

- Add `web-rust/` at repository root using official Laravel CLI and current official Rust scaffold.
- Use Inertia + Vue 3 + TypeScript. If CLI scaffold defaults React, follow current official Inertia Vue setup rather than silently keeping React.
- Use official compatible package versions; pin Rust and frontend dependencies.
- Commit `Cargo.lock` and frontend lockfile.
- Do not create new domain models/migrations.

**Acceptance:** official starter page renders; `cargo check`, `cargo test`, frontend typecheck/build pass.

### WEB-01.2 Docker integration

- Add a `web-rust` service to compose without deleting/changing the behavior of PHP `app`, PHP `web`, MariaDB `db`, or Valhalla.
- Expose local web on a separate development port (default 8080).
- Rust container calls PHP API via internal Docker network URL, not public DNS.
- Multi-stage Dockerfile and healthcheck.
- Ensure app recompilation/build does not occur on every production startup.

**Acceptance:** existing stack still starts; Rust web starts; `curl` healthcheck passes; Rust container can reach PHP API internally.

## Phase 2 — BFF, session, and authentication

### WEB-02.1 Typed PHP API client

- Implement a single typed API client/service.
- Fixed base URL from env, bearer token supplied server-side, `Accept: application/json`, timeout, response mapping, safe logging.
- No arbitrary forwarding proxy.

**Acceptance:** unit tests for 200, 204, 401, 422, 429, 5xx, timeout, and forbidden target URL/path.

### WEB-02.2 Secure sessions

- Use documented Laravel Rust persistent server-side session store.
- Store Sanctum token server-side only.
- Isolate web infra sessions/migrations from PHP migration tables.
- Cookie flags, rotation, idle/absolute expiry, CSRF.

**Acceptance:** session persists across requests and app restart according to configured store; bearer token absent from all browser-visible data.

### WEB-02.3 Google login/logout bridge

- Integrate Google Identity Services.
- Exchange ID token with existing PHP `/api/auth/google`.
- Preserve PHP verifier and rate limit.
- Store returned token server-side.
- Logout revokes PHP token and destroys Rust session.

**Acceptance:** new and existing user login, rejected token, wrong audience, blocked domain, throttle, logout, expired session tests.

## Phase 3 — Feature parity implementation

### WEB-03.1 Shared app shell and onboarding

- Responsive navigation and visual design tokens based on Android.
- Login, profile, university picker, locations, onboarding resume and completion.

### WEB-03.2 Dashboard and planner

- Bootstrap data, weekly plans, next class, wake/depart/arrival times, insight cards.
- Port PlanCalculator/Estimator behavior from current Android source into a typed Rust domain service or an explicitly justified server-side calculation service.
- Keep one documented algorithm specification and shared golden fixtures; no divergent thresholds.
- If API PHP already provides newer authoritative route-aware ETA logic, use it rather than reimplementing an older formula.

**Acceptance:** all golden fixtures pass in web/Rust and Android Kotlin tests; ISO weekday, timezone, date rollover, skipped day, no-class day, and median behavior covered.

### WEB-03.3 Schedule and settings

- Class list/week view, create/edit/delete, overlap warnings, time picker, timezone, skip dates, notification/alarm settings.

### WEB-03.4 Routine, commute, and trials

- Activity settings, reorder/enable, manual/trial mode, commute option, stopwatch trial, history, keep/discard.
- Use timestamps and client UUIDs as existing API requires.

### WEB-03.5 Places, university, and map

- Search universities, Photon search, MapLibre GL JS pin map, home/campus location CRUD.
- Preserve OpenStreetMap/OpenFreeMap attribution.
- Don't invent verified campus locations or route data.

### WEB-03.6 Habits and wake-up feedback

- Habit CRUD, daily check/uncheck, streak and weekly stats, wake-up feedback.

### WEB-03.7 Route planning and navigation

- Route preview via PHP `POST /api/routes/plan` only.
- Use Valhalla response polyline6 and maneuvers as documented by API contract.
- Main/alternate route cards, route line, distance, duration, arrival, average speed, source label.
- Browser geolocation only in active page/navigation, explicit permission, robust stale/low-accuracy handling, stop watch on exit.
- Trip history and opt-in via existing API.

### WEB-03.8 Alarm planner capability

- Full planner UI and plan previews.
- Optional browser Notification API while available and permission granted.
- Clearly state browser cannot guarantee exact alarms while browser/tab is closed or device sleeps.
- Do not emulate Android exact alarm or claim parity for OS-level background behavior.

**Acceptance for Phase 3:** feature matrix in `WEB_FEATURE_PARITY.md` has evidence/test per module; all mutations persist via PHP API and load correctly after refresh.

## Phase 4 — Quality, security, and regression

### WEB-04.1 Automated tests

- Rust unit/integration tests.
- Frontend typecheck and production build.
- Browser E2E (Playwright or an equivalent only if justified and pinned) for login mock, onboarding, schedule CRUD, routine/trial, habits, route preview, logout.
- PHP PHPUnit full suite and Pint.
- Android unit tests and build/lint if toolchain available.

### WEB-04.2 Security review

- Token non-exposure, CSRF, session fixation, cookie flags, rate limit, XSS, SSRF, authorization and cross-user isolation.
- Logs redacted.
- No secrets in Git.

### WEB-04.3 Performance and accessibility

- Measure actual local response latency and browser interaction; don't repeat vendor benchmark as CampusMart result.
- Responsive checks at mobile/tablet/desktop.
- Keyboard navigation, semantic labels, focus state, contrast, loading/error states.

## Phase 5 — Documentation, deployment, and finish

### WEB-05.1 Documentation

Update existing `docs/` instead of creating duplicates:

- `docs/ARCHITECTURE.md`
- `docs/API.md` (only if a PHP API contract actually changes)
- `docs/DECISIONS.md`
- `docs/DEPLOY.md`
- `docs/PROGRESS.md`
- `README.md`

Add any dedicated web docs by their existing names from this pack.

### WEB-05.2 Production routing

- Inspect actual `compose.prod.yaml`, Nginx/reverse proxy, TLS/domain and host resource limits before changing production routing.
- Keep `/api/*` accessible to Android as before.
- Route web root to Rust web service without breaking PHP API, `/privacy`, `/delete-account`, `/up`, or Valhalla gateway.
- Do not invent production domain/credentials.

### WEB-05.3 Git

- Commit coherent chunks using Conventional Commits and WEB task IDs.
- Do not commit `.env`, credentials, Google client secret, Sanctum token, keystore, service account keys, or dataset XLSX.
- Do not stage unrelated pre-existing local changes.
- Report exact commit hashes and exact test commands/results.

## Final report format

1. Implemented modules and feature parity matrix.
2. New/changed files.
3. Architecture and local URLs.
4. Auth/security behavior.
5. Browser limitations (alarms/background location).
6. Commands run and real outputs.
7. Known bugs/blockers with repro.
8. Commit hashes.
9. Remaining items, clearly separated from completed work.

Do not claim completion for modules that are only mockups or compiled but not functionally integrated.
