# Security configuration

- IDs returned to clients are random UUIDs. Existing numeric primary keys remain internal so this migration preserves rows and existing relationships.
- Public registration always creates `USER`; request JSON cannot assign a role. APIs require a signed, one-hour bearer token. Only `/api/admin/**` requires `ADMIN`.
- To promote a verified account, use an authenticated database administrator connection and run `UPDATE app_users SET app_role='ADMIN' WHERE email=lower('account@example.test');`. Ask the account holder to sign in again so the new role is in its token. Never expose database credentials or add a public role-changing route.
- Passwords are BCrypt hashes. Auth inputs enforce email format and a 12–72 character password. Task fields have length limits and strip control characters; Angular renders values with interpolation (HTML-escaped) and the UI must not use `innerHTML` or bypass Angular sanitization.
- CORS accepts only `CORS_ALLOWED_ORIGINS`; set exact origins. A restrictive CSP and Spring Security's standard security headers are enabled. Use HTTPS in deployment.
- In-memory rate limits: 10 auth requests/minute and 120 other API requests/minute per IP and instance. Use a shared limiter before scaling. Do not trust caller-supplied forwarding headers at the app.
- Logs capture request ID, method, route, status, and elapsed time, never request bodies, credentials, JWTs, or password hashes. Health is at `/actuator/health`; alert on failed health checks, 5xx spikes, and repeated 429 responses.
- Blue/green deployment/rollback: `deploy/blue-green/README.md`. Keep `.env` local and out of Git.
