# Security

Taskflow is a public demo, so it is built and tested as if it were exposed to the internet, because it is. This document covers what is protected, against whom, how, and what is deliberately left open.

## Reporting a vulnerability

Please open a [private security advisory](../../security/advisories/new) on this repository instead of a public issue. Do not include real personal data in reports.

## Threat model

**Assets:** user accounts (email and password hash), session tokens, task data, the signing secret (`JWT_SECRET`), database credentials, and availability of the free-tier deployment.

**Actors:** anonymous internet visitors and bots; signed-in users acting against other users' tasks; malicious websites the user visits while signed in; someone who obtains a copy of the logs; compromised dependencies or CI actions.

**Trust boundaries:** browser ↔ Render's HTTPS proxy ↔ Spring Boot app ↔ PostgreSQL. Only the app talks to the database. The browser is untrusted: every rule is enforced on the server, and the UI only mirrors it (e.g. hiding a delete button).

| Threat (STRIDE) | Example | Mitigation |
|---|---|---|
| Spoofing | Forged or tampered token, password guessing | Signed HS256 JWT checked for signature, issuer and expiry (Spring Security / Nimbus); BCrypt; lockout after 5 failures for 15 min; 10 sign-in requests per minute per IP |
| Tampering | Cross-site request forgery with the user's cookie | SameSite=Strict cookie **and** double-submit CSRF token (`XSRF-TOKEN` cookie → `X-XSRF-TOKEN` header) on every state-changing request |
| Tampering | A user edits or deletes someone else's task | Ownership check in the service layer: only the creator or an admin may edit or delete (403 otherwise) |
| Repudiation | "I didn't delete that" | Audit log of sign-ins, lockouts, denied access and task changes, with user id, client IP and request id |
| Information disclosure | Token theft through XSS | Token only in an HttpOnly cookie; strict nonce-based CSP without `unsafe-inline`; Angular escapes all interpolated text |
| Information disclosure | Account discovery | Same error and similar timing for "no such account" and "wrong password"; lockout gives the same message |
| Information disclosure | Error details, internal endpoints | Generic error bodies with a request id; only `/actuator/health` published; API docs off in production |
| Denial of service | Credential stuffing, sign-up floods, API hammering | Per-IP limits (sign-in, API, sign-ups per hour) using the real client IP from the trusted proxy; honeypot field and Cloudflare Turnstile against sign-up bots |
| Elevation of privilege | Self-assigning the admin role | Registration always creates `USER`; the role is only changeable in the database; `/api/admin/**` requires `ROLE_ADMIN` |

## Controls by OWASP Top 10 (2025)

A longer version, with the exact file, test and CI job behind each claim, is in [docs/security/owasp-top10.md](docs/security/owasp-top10.md).

| Category | What Taskflow does | Verified by |
|---|---|---|
| A01 Broken Access Control | Deny-by-default for `/api/**`; admin routes need `ROLE_ADMIN`; task ownership enforced server-side; random UUIDs instead of guessable ids | `TaskApiTests`, `security.e2e.ts` |
| A02 Security Misconfiguration | CSP with per-request nonce, HSTS (1 year), X-Frame-Options DENY, nosniff, Referrer-Policy, Permissions-Policy, COOP/CORP same-origin; actuator limited to health; Swagger UI off unless `API_DOCS_ENABLED=true`; exact CORS origins | `ExposureTests`, ZAP baseline |
| A03 Software Supply Chain Failures | Lockfiles; `npm audit` in CI; Dependabot for Maven, npm, Actions and Docker; Trivy scan of the production image; every GitHub Action pinned to a commit SHA | CI, `image-scan.yml` |
| A04 Cryptographic Failures | HTTPS only (HSTS); `Secure` + `__Host-` cookie; HS256 with a ≥256-bit secret from the environment; BCrypt for passwords | `AuthTokenTests` |
| A05 Injection | JPA with bound parameters only; Bean Validation on every request DTO; control characters stripped; no `innerHTML` in Angular; CSP as a second line against XSS | `TaskApiTests`, XSS e2e test, CodeQL |
| A06 Insecure Design | Threat model above; DTOs so clients cannot set internal fields (owner, role, ids); failure counts persist even when sign-in fails | Design review, tests |
| A07 Authentication Failures | 12–72 character passwords; lockout; rate limits; Turnstile human check on sign-up; one-hour tokens that the server can end early (sign-out ends that session; a password change or reset and "sign out everywhere" end all of them); passwords found in data breaches refused; stale cookies cannot block sign-in | `AuthTokenTests`, `auth.e2e.ts` |
| A08 Software or Data Integrity Failures | Signed tokens verified on every request (no `alg: none`); Flyway-versioned schema; images built from pinned base images in CI | `AuthTokenTests`, Testcontainers tests |
| A09 Security Logging and Alerting Failures | Request log with request id; separate `audit` logger; emails only as hashes in logs; no bodies, passwords, tokens or hashes logged; Micrometer counters for sign-ins, lockouts and task activity; one `alert event=LOGIN_FAILURE_SPIKE` line when failed sign-ins across all accounts pass a threshold (see [Watching failed sign-ins](#watching-failed-sign-ins)) | `FailedLoginAlarmTests` |
| A10 Mishandling of Exceptional Conditions | Central error handler: 4xx with a safe message, 5xx with only a request id; `/error` never shows stack traces | `ExposureTests` |

The checks follow the intent of the OWASP ASVS level 1 requirements for session management (V3), access control (V4) and input validation (V5).

## Automated checks

| Check | Where | Fails the build when |
|---|---|---|
| Unit, API and security tests (JUnit, MockMvc) | `ci.yml` → verify | any test fails |
| PostgreSQL integration tests (Testcontainers) | `ci.yml` → verify | migration, schema validation or API fails on real PostgreSQL |
| Dependency audit (`npm audit`) | `ci.yml` → verify | a high or critical advisory affects production dependencies |
| End-to-end and accessibility tests (Playwright, axe) | `ci.yml` → e2e | any test fails, including CSRF, cookie flags, forged tokens, stored XSS and CSP violations |
| OWASP ZAP baseline (passive DAST) | `ci.yml` → e2e | a rule marked FAIL in `.zap/rules.tsv` triggers |
| CodeQL (SAST, `security-extended`) | `codeql.yml` | results appear under Security → Code scanning |
| Trivy image scan | `image-scan.yml` | a fixable HIGH or CRITICAL vulnerability is in the image |
| Secret scanning (gitleaks, MIT) over the whole git history | `ci.yml` → secrets | a secret is found that is not an allowed fixture in `.gitleaks.toml` |
| Dependabot | `.github/dependabot.yml` | opens weekly update pull requests |

GitHub secret scanning is on for public repositories. Enabling **push protection** (Settings → Code security) additionally blocks pushes that contain secrets.

## Known limitations (accepted for a demo)

- **Rate limits and lockout are per instance and in memory.** A restart resets them, and several instances would each have their own limits. A shared store (e.g. Redis) would be needed to scale out.
- **Lockout can be abused to lock someone out for 15 minutes.** This is the usual trade-off against password guessing; the per-IP limit slows it down.
- **Session checks cost two database lookups per request.** Every token carries its own id and the account's session version; each request checks that the account still exists, that the version still matches and that the token was not signed out. Both are primary-key lookups. Ended tokens are kept only until they would have expired anyway (cleaned up hourly).
- **Email confirmation depends on a mail provider.** With `BREVO_API_KEY` and `MAIL_FROM` set, a new account cannot sign in until its owner types the 6-digit code we email (stored as a BCrypt hash, valid for 10 minutes and 5 guesses, at most one a minute and five an hour per account; unconfirmed sign-ups are deleted after a day). Throwaway-inbox domains (the open-source [disposable-email-domains](https://github.com/disposable-email-domains/disposable-email-domains) list) are always refused, and domains whose DNS says they take no mail are refused when codes are on. Without a provider, sign-up signs straight in. Codes and their emails are in English only.
- **The breached-password check depends on an outside service.** New passwords (sign-up, reset, change) are checked against [Pwned Passwords](https://haveibeenpwned.com/Passwords) with k-anonymity: only the first 5 of 40 hex characters of the password's SHA-1 hash are sent, with padding switched on. If the service cannot be reached within 3 seconds the password is allowed (the 12-character minimum still applies), so an outage elsewhere never blocks sign-ups. `BREACHED_PASSWORD_CHECK=false` turns it off.
- **Registration is open.** Sign-up needs a Cloudflare Turnstile token (verified on the server, failing closed if Cloudflare is unreachable), plus the honeypot and per-IP limits. Turnstile stops most automated sign-ups, not a determined person creating accounts by hand. It loads a script and a frame from `challenges.cloudflare.com` on the sign-up form only; the CSP admits exactly that origin, and only when the check is configured.
- **Everyone signed in sees and can move every task.** This is a shared team board by design; editing and deleting are restricted to owners.

## Operations

- Secrets (`JWT_SECRET`, database credentials) come from the environment: Render's settings in production, an untracked `.env` locally. `JWT_SECRET` must be at least 32 bytes; changing it signs everyone out.
- The human check is on when `TURNSTILE_SITE_KEY` and `TURNSTILE_SECRET_KEY` are both set (Cloudflare dashboard → Turnstile → widget for the site's hostname). Without them, sign-up works without it, as in tests and local development. The secret key belongs in the host's environment settings only. Cloudflare's [test keys](https://developers.cloudflare.com/turnstile/troubleshooting/testing/) let you try the flow locally.
- Email codes are on when `BREVO_API_KEY` and `MAIL_FROM` are both set (Brevo dashboard → SMTP & API → API keys; the sender address must be verified in Brevo). Email goes out over Brevo's HTTPS API because Render's free plan blocks SMTP ports. The free plan allows 300 emails a day; the per-account and per-IP limits keep one person from using that up. Reset and code requests answer the same whether or not an account exists, and unknown addresses cost the same hashing work.
- Changing `JWT_SECRET` signs everyone out. To end every session of one account (for example after a reported compromise), the account owner uses "Sign out everywhere"; an operator can run `UPDATE app_users SET session_version = session_version + 1 WHERE email = '...'`.
- `SESSION_COOKIE_SECURE` defaults to `true`. Only plain-HTTP test setups outside localhost may set it to `false`.
- To promote an account to admin, connect to the database as an administrator and run `UPDATE app_users SET app_role='ADMIN' WHERE email=lower('account@example.test');`. The user must sign in again for the role to be in the token. There is deliberately no API for changing roles.
- To unlock an account early: `UPDATE app_users SET locked_until=NULL, failed_logins=0 WHERE email=lower('account@example.test');`.
- Watch for failed health checks, 5xx spikes, repeated 429 responses and `audit event=ACCOUNT_LOCKED` lines.

### Watching failed sign-ins

Every failed sign-in leaves an `audit event=LOGIN_FAILED` line (with the account id, or a short email hash for unknown addresses, plus the client IP and request id), and a lockout leaves `audit event=ACCOUNT_LOCKED`. Per-account lockout and per-IP rate limits do the blocking on their own.

On top of that, `FailedLoginAlarm` counts failed sign-ins across all accounts in five-minute windows. The first time a window reaches `LOGIN_FAILURE_ALERT_THRESHOLD` (default 50), it writes one line at WARN to a separate `alert` logger:

```
alert event=LOGIN_FAILURE_SPIKE count=50 windowMinutes=5 since=2026-12-23T10:00:00Z
```

That pattern (many accounts, many IPs, each below its own limit) is what credential stuffing looks like. The line holds only counts, never emails or IPs.

How it is watched today: the demo runs on Render's free plan, which keeps recent logs but cannot send log alerts. So the check is a manual one: search the service's logs for `LOGIN_FAILURE_SPIKE` and `ACCOUNT_LOCKED` when looking at the app, and after any report of trouble. On a host with log-based alerts (or a log shipper such as Grafana Loki or Vector), alert on the `alert` logger at WARN; no code change is needed.

If a spike shows up, check the `audit` lines in that window for the IPs and accounts involved, unlock real users who were caught (see above), and lower `AUTH_RATE_LIMIT_PER_MINUTE` or turn on Turnstile if it continues.
- Blue/green deployment and rollback: [deploy/blue-green/README.md](deploy/blue-green/README.md).
