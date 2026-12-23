# Taskflow: Team Task Board

[![Build and test](https://github.com/Ash-oezstzzf/task-management-app/actions/workflows/ci.yml/badge.svg)](https://github.com/Ash-oezstzzf/task-management-app/actions/workflows/ci.yml)
[![CodeQL](https://github.com/Ash-oezstzzf/task-management-app/actions/workflows/codeql.yml/badge.svg)](https://github.com/Ash-oezstzzf/task-management-app/actions/workflows/codeql.yml)
[![Container image scan](https://github.com/Ash-oezstzzf/task-management-app/actions/workflows/image-scan.yml/badge.svg)](https://github.com/Ash-oezstzzf/task-management-app/actions/workflows/image-scan.yml)

A shared task board for small teams. Plan work in three columns, assign owners, set priorities and due dates, search and filter, and move tasks forward with one click. An Angular 22 app with a Spring Boot 4 API on PostgreSQL, in six languages (English, German, French, Italian, Spanish and Hindi), accessible (WCAG 2.1 AA) and hardened for the public internet.

**Live demo:** https://taskflow-demo-8zfa.onrender.com/. Create an account with any made-up email. The sample tasks are read-only; the tasks you add are yours to edit and delete, and everyone can move tasks across the board. The demo runs on a free tier, so the first request after a quiet period takes about a minute.

![The task board with summary cards and the To do, In progress and Done columns](docs/screenshots/board.png)

| German interface | Typed form in a focus-managed dialog | Phone layout |
|---|---|---|
| ![The board in German](docs/screenshots/board-de.png) | ![New task dialog](docs/screenshots/new-task.png) | ![The board on a phone](docs/screenshots/board-mobile.png) |

## What this project shows

- **Modern Angular:** standalone components, a signal store (`TaskStore`) with computed columns and counts, zoneless change detection, lazy routes (board, activity) with functional guards, a functional HTTP interceptor, typed reactive forms, and `@defer` dialogs.
- **Product details:** one-click moves between columns, overdue highlighting, search and status filter, a session activity log, compact cards in Settings, and edit/delete rights mirrored from the server.
- **Internationalisation without a library:** typed translations in EN, DE, FR, IT, ES and HI (a missing text in any language fails the build), a language picker, plural rules per language (`Intl.PluralRules`), local date formats, translated page titles.
- **Accessibility:** skip link, visible focus, dialogs that trap and return focus and close with Escape, descriptive button labels ("Move to In progress: …"), contrast checked with axe in every end-to-end run.
- **Backend:** Spring Boot 4.2 and Spring Security 7, packages by feature, DTOs at the edge, Flyway migrations, Bean Validation, Micrometer metrics, and the schema tested on real PostgreSQL with Testcontainers.
- **Security:** a session token in an HttpOnly `__Host-` cookie, CSRF tokens, a strict nonce-based CSP, account lockout, rate limits, Cloudflare Turnstile on sign-up, email confirmation and password reset with one-time codes, sessions the server can end early (sign out, sign out everywhere, password change), a breached-password check, an audit log and task ownership. The threat model and an OWASP Top 10 mapping are in [SECURITY.md](SECURITY.md).

## Architecture

```text
Browser (Angular 22)                     Spring Boot 4.2 API                      PostgreSQL
 routes: login, board,        /api/*     security: cookie + CSRF, JWT check,      tasks
 activity                   -------->    rate limits, CSP nonce                   app_users
 TaskStore (signals)        <--------    task: controller -> service -> JPA       (Flyway V1, V2)
 interceptor: 401 -> login    JSON       account: sign-up, sign-in, lockout
```

The API also serves the built Angular app, so everything runs on one origin with no CORS in production.

| Package / folder | Responsibility |
|---|---|
| `backend/.../task` | `TaskController` → `TaskService` → `TaskRepository`, with `TaskRequest`/`TaskResponse` DTOs (entities never leave the service) |
| `backend/.../account` | Sign-up (honeypot, Turnstile, throwaway-domain and DNS checks), email codes for confirming sign-ups and resetting passwords, sign-in with lockout, token issuing, session endpoint, admin account list |
| `backend/.../mail` | Sending email through Brevo's HTTP API, or the log in local development |
| `backend/.../security` | Security filter chain, session cookie and CSRF, JWT signing and checks (HS256, issuer, expiry), current user, rate limits |
| `backend/.../web` | Error handling, request ids and audit log, CSP nonce, Angular app shell, OpenAPI description |
| `frontend/src/app/core` | Auth service, guards and interceptor; task API and store; i18n; UI state |
| `frontend/src/app/features` | Login, board, activity, settings, task form dialog |

## Quality checks

| Layer | Tool | What it covers |
|---|---|---|
| Unit and component | Vitest (`npm test` in `frontend/`) | Signal store, auth interceptor, translations, date handling, and the whole app bootstrapped like production with a faked backend |
| API | JUnit + MockMvc (`mvn test` in `backend/`) | Validation, ownership, token checks (tampered, unsigned, expired), exposed endpoints, headers, rate limits, metrics, Turnstile, email codes (with a recording mailer) |
| Database | Testcontainers PostgreSQL 18 | Migrations, schema validation and the API on real PostgreSQL |
| End-to-end | Playwright (`npm run e2e` in `frontend/`) | The real stack in a browser: sign-in, tasks, language switch, CSRF, cookie flags, forged tokens, stored XSS, CSP |
| Accessibility | axe-core in Playwright | WCAG 2.1 AA on every screen and dialog, in English and German (the other languages share the same markup) |
| Security scanning | CodeQL, Trivy, OWASP ZAP, Dependabot, `npm audit` | Code, container image, the running app and dependencies |

CI runs all of them on every push; the end-to-end job starts the app against a PostgreSQL container.

## Run locally

Requirements: Java 17+, Maven 3.9+, Node 22+, PostgreSQL 16+.

Create a `task_management` database, then put `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, a random `JWT_SECRET` of at least 32 characters and the exact `CORS_ALLOWED_ORIGINS` in an untracked `.env` in `backend/`.

```sh
cd backend && mvn spring-boot:run                 # API on http://localhost:8080 (Flyway creates the schema)
cd frontend && npm ci --ignore-scripts && npm start   # UI on http://localhost:4200, /api proxied (proxy.conf.json)
```

Optional settings:

- `API_DOCS_ENABLED=true` serves OpenAPI 3.1 and Swagger UI at `/swagger-ui/index.html` (off in production).
- Rate limits: `AUTH_RATE_LIMIT_PER_MINUTE` (default 10), `API_RATE_LIMIT_PER_MINUTE` (120), `SIGNUP_RATE_LIMIT_PER_HOUR` (5).
- `LOGIN_FAILURE_ALERT_THRESHOLD` (default 50): failed sign-ins across all accounts within five minutes that raise one `alert event=LOGIN_FAILURE_SPIKE` log line. See [SECURITY.md](SECURITY.md#watching-failed-sign-ins).
- `TURNSTILE_SITE_KEY` and `TURNSTILE_SECRET_KEY` switch on the Cloudflare Turnstile check on sign-up; without them it is off. See [SECURITY.md](SECURITY.md#operations).
- `BREVO_API_KEY` and `MAIL_FROM` (a sender address verified in Brevo; `MAIL_FROM_NAME` defaults to Taskflow) switch on email codes: new accounts confirm their address with a 6-digit code, and "Forgot password?" appears on the sign-in page. Without them, sign-up signs straight in as before. For local development, `MAIL_LOG_ONLY=true` writes the emails to the log instead. `MAIL_RATE_LIMIT_PER_HOUR` (default 10) caps code requests per IP.
- `BREACHED_PASSWORD_CHECK` (default `true`) refuses new passwords that appear in known data breaches, using the free Pwned Passwords range API (only a 5-character hash prefix leaves the server). Set it to `false` to work fully offline.

Sample data should use fictional names only.

## Test

```sh
cd backend && mvn test
cd frontend && npm test && npm run build
cd frontend && E2E_BASE_URL=http://localhost:18090 npm run e2e   # against a running app; uses the installed Microsoft Edge locally
```

For local end-to-end runs, start the API with `AUTH_RATE_LIMIT_PER_MINUTE=200` and `SIGNUP_RATE_LIMIT_PER_HOUR=200`.

## Deployment

- [deploy/render/Dockerfile](deploy/render/Dockerfile): the single container behind the live demo on Render.
- [deploy/blue-green](deploy/blue-green/README.md): a self-hosted Docker Compose setup with two API slots behind Nginx, for releases without downtime and quick rollback.

How the project was modernized step by step is in [PROJECT_PROCESS.md](PROJECT_PROCESS.md).
