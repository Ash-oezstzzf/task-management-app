# OWASP Top 10 (2025): Taskflow's evidence

Each category below lists what Taskflow does and where to check it: the code, the configuration, the test that fails if it breaks, and the CI job that runs that test. Paths are relative to the repository root. [SECURITY.md](../../SECURITY.md) has the threat model, the known limits and the runbook.

Backend code lives under `backend/src/main/java/dev/portfolio/tasks/` (written `…/` below), and backend tests under `backend/src/test/java/dev/portfolio/tasks/` (written `test/…`).

## A01 Broken Access Control

- **Deny by default.** `/api/**` needs a signed-in session; `/api/admin/**` needs `ROLE_ADMIN`; only `/api/auth/**`, `/actuator/health` and `/error` are open. Code: `…/security/SecurityConfig.java` (the `authorizeHttpRequests` block).
- **Ownership is checked on the server.** Only a task's creator, or an admin, may edit or delete it; anyone else gets 403 (`TaskNotYoursException`). Code: `…/task/TaskService.java`.
- **No guessable ids.** Tasks and users use random UUIDs.
- **Roles can't be self-assigned.** Sign-up always creates `USER`, and no API changes a role.
- **Evidence:** `test/TaskApiTests.java` (another user's task is 403; anonymous requests are 401) and `frontend/e2e/security.e2e.ts`. CI: `ci.yml` → `verify` and `e2e`.

## A02 Security Misconfiguration

- **Headers:** a strict Content-Security-Policy with a fresh nonce on every request, so no `unsafe-inline` scripts (`…/web/ContentSecurityPolicyFilter.java`); HSTS for one year with subdomains, Referrer-Policy, X-Frame-Options DENY, nosniff, Permissions-Policy and COOP/CORP same-origin (`…/security/SecurityConfig.java`).
- **Nothing extra exposed:** actuator shows only `health`, with discovery off; OpenAPI and Swagger UI are off unless `API_DOCS_ENABLED=true` (`backend/src/main/resources/application.properties`). CORS allows exact origins only.
- **Evidence:** `test/ExposureTests.java` (headers, hidden actuator and docs, no stack traces) and the OWASP ZAP baseline scan in `ci.yml` → `e2e`, with its rules in `.zap/rules.tsv`.

## A03 Software Supply Chain Failures

- **Locked dependencies:** lockfiles for npm and pinned versions for Maven.
- **Pinned CI:** every GitHub Action is pinned to a commit SHA, and the gitleaks binary is checked against its published SHA-256 before it runs.
- **Updates and scans:** Dependabot covers Maven, npm, Actions and Docker (`.github/dependabot.yml`), and Trivy scans the production image.
- **Evidence:**
  - `npm audit --omit=dev --audit-level=high` in `ci.yml` → `verify`.
  - Trivy in `image-scan.yml`, which fails on fixable HIGH or CRITICAL issues.
  - CodeQL in `codeql.yml`.

## A04 Cryptographic Failures

- **Transport:** HTTPS only, enforced by HSTS.
- **Session cookie:** an HttpOnly, `Secure`, `__Host-` cookie with SameSite=Strict (`…/security/SessionCookie.java`).
- **Tokens:** HS256 tokens signed with a secret of at least 32 bytes, read from the environment and never committed (`…/account/TokenIssuer.java`).
- **Passwords and codes:** passwords are hashed with BCrypt, and email codes are stored as BCrypt hashes.
- **Evidence:** `test/account/AuthTokenTests.java` and `frontend/e2e/security.e2e.ts` (cookie flags). The gitleaks job in `ci.yml` → `secrets` scans the whole history for committed secrets (config: `.gitleaks.toml`).

## A05 Injection

- **SQL:** JPA with bound parameters only, so no SQL is built from strings.
- **Input:** Bean Validation on every request DTO (`…/task/TaskRequest.java`), and control characters stripped from text (`…/task/PlainText.java`).
- **XSS:** Angular escapes everything it interpolates, no `innerHTML` is used, and the CSP is a second line of defence.
- **Evidence:** `test/TaskApiTests.java` (validation and stored text) and the stored-XSS test in `frontend/e2e/security.e2e.ts`. CodeQL `security-extended` runs in `codeql.yml`.

## A06 Insecure Design

- **Threat model:** STRIDE, written up in SECURITY.md.
- **DTOs at the edge:** clients cannot set the owner, role or ids.
- **Failure counts stick:** a failed sign-in still saves its count, even though the request ends in an error (`@Transactional(noRollbackFor = …)` in `…/account/AuthService.java`).
- **Same answer for unknown accounts:** the error and the hashing work are the same whether or not the account exists.
- **Evidence:** `test/account/AuthTokenTests.java` and `test/account/AccountSessionTests.java`.

## A07 Identification and Authentication Failures

- **Passwords:** 12 to 72 characters, and passwords found in known breaches are refused through the Pwned Passwords range API (k-anonymity) (`…/account/PasswordBreaches.java`).
- **Guessing limits:** after 5 failures an account is locked for 15 minutes, and each IP is rate-limited separately for sign-in, sign-up and the API (`…/security/RateLimitFilter.java`).
- **Bots:** sign-up has a honeypot field and an optional Cloudflare Turnstile check (`…/account/HumanCheck.java`).
- **Sessions:** one-hour tokens that the server can end early (sign-out, a password change, "sign out everywhere") (`…/account/SessionCheck.java`).
- **Evidence:**
  - Backend tests: `test/account/AuthTokenTests.java`, `test/account/AccountSessionTests.java`, `test/account/PasswordBreachesTests.java`, `test/account/HumanCheckTests.java`.
  - Browser tests: `frontend/e2e/auth.e2e.ts` and `frontend/e2e/account.e2e.ts`.
- **Gap:** on the live demo Turnstile is off until its keys are set in the host's environment (see SECURITY.md → Operations).

## A08 Software or Data Integrity Failures

- **Tokens:** the signature, issuer and expiry are checked on every request, and `alg: none` is refused.
- **Schema:** versioned with Flyway (`backend/src/main/resources/db/migration`) and validated at start-up.
- **Images:** built in CI from pinned base images.
- **Evidence:** `test/account/AuthTokenTests.java` (forged and tampered tokens) and `test/PostgresIntegrationTests.java` (migrations on real PostgreSQL with Testcontainers).

## A09 Security Logging and Alerting Failures

- **Audit log:** sign-ins, failed sign-ins, lockouts, denied access and task changes go to a dedicated `audit` logger, with user id, client IP and request id. A typed email appears only as a short one-way hash (`…/web/AuditLog.java`).
- **Request log:** every request is logged with a request id (`…/web/RequestLogFilter.java`). Bodies, passwords, tokens and hashes are never logged.
- **Metrics:** Micrometer counters for sign-ins by outcome, lockouts, registrations and password changes.
- **Alerting:** when failed sign-ins across all accounts reach a threshold within five minutes (default 50, set with `LOGIN_FAILURE_ALERT_THRESHOLD`), one WARN line `alert event=LOGIN_FAILURE_SPIKE` goes to a separate `alert` logger. This is how credential stuffing from many IPs shows up, even when no single IP hits its limit (`…/web/FailedLoginAlarm.java`). SECURITY.md → "Watching failed sign-ins" explains how the line is watched.
- **Evidence:** `test/web/FailedLoginAlarmTests.java`.

## A10 Mishandling of Exceptional Conditions

- **Central error handler:** expected errors return a 4xx with a safe message; anything else returns a 5xx with only a request id to quote (`…/web/ApiErrorHandler.java`).
- **No stack traces:** `/error` never shows one (`…/web/AppErrorController.java`).
- **Fails closed:** Turnstile verification fails closed when Cloudflare can't be reached. The breached-password check is the one deliberate exception: it fails open, so another service's outage can't block sign-ups (see SECURITY.md → Known limitations).
- **Evidence:** `test/ExposureTests.java` and `test/account/HumanCheckTests.java`.
