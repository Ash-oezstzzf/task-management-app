# Blue/green deployment and rollback

This self-hosted Docker Compose setup runs the Angular site, PostgreSQL, and two API slots behind Nginx. Only Nginx exposes port 80; the database and APIs stay on the private Compose network.

1. Build the Angular site from the repository root with `frontend/node_modules/.bin/ng.cmd build`.
2. Copy `.env.example` to `deploy/blue-green/.env`; set a unique database password, a long random `JWT_SECRET`, and the exact HTTPS site origin for CORS. Keep `.env` private.
3. Start with `docker compose --env-file deploy/blue-green/.env -f deploy/blue-green/compose.yaml up -d --build db api-blue web`.
4. Deploy the inactive slot and switch only after its health endpoint passes: `powershell -ExecutionPolicy Bypass -File deploy/blue-green/switch.ps1 -Slot green` (alternate slots for releases).
5. Roll back by running the same script with the previously active slot. The script health-checks the candidate, validates Nginx, and restores the old upstream if reload fails.

Flyway adds public UUIDs, role data, and indexes without deleting existing numeric keys or records. Keep future schema changes backward-compatible while both slots share PostgreSQL and take a database backup before migrations. Configure TLS at the host or an HTTPS reverse proxy and monitor `/actuator/health`, HTTP 5xx, and sustained 429 responses. Limits are per API process; use shared rate-limit storage before scaling.
