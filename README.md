# Taskflow: Team Task Management

A full-stack task board for small teams. A three-column board gives a project lead a quick view of open, active, and completed work. Team members can add tasks, assign owners, set priorities and due dates, search, filter by status, move tasks through the workflow, and delete completed or obsolete work. A session activity view records board changes, while settings toggle compact task cards.

## Stack

- Angular 22 frontend
- Java 17 and Spring Boot 4.2 REST API (Spring Security with signed JWT sessions in HttpOnly cookies, CSRF protection, Flyway, JPA, Micrometer)
- PostgreSQL database (`task_management`) on the local server

## Run locally

Start the API from the `backend` directory in one terminal. Configure PostgreSQL at `localhost:5433`, create the `task_management` database owned by the `task_app` role, then put `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in an untracked `.env` file in `backend/`. On the development machine used for this portfolio, start the prepared local database from the workspace root with `powershell -ExecutionPolicy Bypass -File .tools/start-portfolio-postgres.ps1`. Board changes persist in PostgreSQL; tests use an isolated in-memory H2 database.

```sh
cd backend
mvn spring-boot:run
```

Start the UI in another terminal:

```sh
cd frontend
npm ci --ignore-scripts
npm start
```

The UI dev server needs an `/api` proxy to `http://localhost:8080`; see `proxy.conf.json`.

The board uses a distinct navy and coral theme, with task cards arranged by workflow status. Activity lists changes made during the current browser session; Settings toggles compact card spacing.

## Test

```sh
cd backend && mvn test
cd frontend && npm test && npm run build
```

Sample records should use synthetic names only. Set `JWT_SECRET` and exact `CORS_ALLOWED_ORIGINS` in an untracked `.env` before starting the backend. Sign-up is protected by Cloudflare Turnstile when `TURNSTILE_SITE_KEY` and `TURNSTILE_SECRET_KEY` are set; without them the check is off. The threat model, OWASP Top 10 mapping, security controls and known limitations are in [SECURITY.md](SECURITY.md); deployment and rollback in [deploy/blue-green/README.md](deploy/blue-green/README.md).

## Quality checks

| Layer | Tool | What it covers |
|---|---|---|
| Unit and component | Vitest (`npm test` in `frontend/`) | Signal store, auth interceptor, translations, and full-app flows bootstrapped like production |
| Backend | JUnit + MockMvc (`mvn test` in `backend/`) | API, validation, authorization, token checks (tampered, unsigned, expired), exposed endpoints, security headers, rate limiting, metrics |
| Database | Testcontainers PostgreSQL 18 | Flyway migration, schema validation and the API on real PostgreSQL (runs when Docker is available, always in CI) |
| End-to-end | Playwright (`npm run e2e` in `frontend/`) | Real stack (Angular + Spring Boot + PostgreSQL): sign-in, tasks, language switch, security checks (XSS, forged tokens, admin access) |
| Accessibility | axe-core in Playwright | WCAG 2.1 AA on every screen and dialog, in English and German |
| Security scanning | CodeQL, Trivy, OWASP ZAP baseline, Dependabot, `npm audit` | Code, container image, running app and dependencies; see [SECURITY.md](SECURITY.md) |

CI runs all of them on every push; the end-to-end job starts the app against a PostgreSQL container.

Run the end-to-end tests locally against a running app (default `http://localhost:18090`, uses the installed Microsoft Edge):

```sh
cd frontend
E2E_BASE_URL=http://localhost:18090 npm run e2e
```

For local end-to-end runs, start the backend with `AUTH_RATE_LIMIT_PER_MINUTE=200` and `SIGNUP_RATE_LIMIT_PER_HOUR=200`; production keeps the defaults of 10 sign-in attempts per minute and 5 new accounts per hour per client.

## Backend structure

The API is organised by feature under `backend/src/main/java/dev/portfolio/tasks`:

| Package | Contents |
|---|---|
| `task` | Board use cases: `TaskController` → `TaskService` → `TaskRepository`, with `TaskRequest`/`TaskResponse` DTOs (entities never leave the service) |
| `account` | Sign-up and sign-in (`AuthService`: BCrypt, lockout, honeypot), token issuing (`TokenIssuer`), admin account list |
| `security` | HTTP security rules and headers, session cookie and CSRF, JWT signing/verification with Spring's Nimbus support (HS256, issuer and expiry checked), `CurrentUser`, per-client rate limits |
| `web` | JSON error handling, request ids and audit log, nonce-based CSP and the Angular app shell, OpenAPI description |

API documentation (OpenAPI 3.1 and Swagger UI at `/swagger-ui/index.html`) is generated from the code but only served when `API_DOCS_ENABLED=true`; production keeps it off. Business metrics (`taskflow.tasks.*`, `taskflow.auth.*`) are recorded with Micrometer; only `/actuator/health` is published.

## Languages and accessibility

The interface is available in English and German (switch in the top bar or in Settings; the choice is remembered). Translations are typed: a missing German text fails the build. Keyboard users get a skip link, visible focus, and dialogs that trap focus, close with Escape and return focus; all text meets WCAG 2.1 AA contrast.