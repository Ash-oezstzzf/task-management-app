# Blue/green deployment and rollback

This self-hosted Docker Compose setup runs the Angular site, PostgreSQL, and two API slots behind Nginx. Only Nginx exposes port 80; the database and APIs stay on the private Compose network.

1. Copy `.env.example` to `deploy/blue-green/.env`; set a unique database password, a long random `JWT_SECRET`, and the exact HTTPS site origin for CORS. Keep `.env` private.
2. Start with `docker compose --env-file deploy/blue-green/.env -f deploy/blue-green/compose.yaml up -d --build db api-blue web`.
3. Deploy the inactive slot and switch only after its health endpoint passes: `powershell -ExecutionPolicy Bypass -File deploy/blue-green/switch.ps1 -Slot green` (alternate slots for releases).
4. Roll back by running the same script with the previously active slot. The script health-checks the candidate, validates Nginx, and restores the old upstream if reload fails.

Flyway adds public UUIDs, role data, and indexes without deleting existing numeric keys or records. Keep future schema changes backward-compatible while both slots share PostgreSQL and take a database backup before migrations. Configure TLS at the host or an HTTPS reverse proxy and monitor `/actuator/health`, HTTP 5xx, and sustained 429 responses. Limits are per API process; use shared rate-limit storage before scaling.

Both images build the Angular app themselves. Nginx serves the hashed scripts, styles and assets; the app shell (`/` and the page routes) comes from the active API slot, which adds a fresh CSP nonce and the security headers to every page.
