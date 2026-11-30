# Taskflow: Team Task Management

A full-stack task board for small teams. A three-column board gives a project lead a quick view of open, active, and completed work. Team members can add tasks, assign owners, set priorities and due dates, search, filter by status, move tasks through the workflow, and delete completed or obsolete work. A session activity view records board changes, while settings toggle compact task cards.

## Stack

- Angular 22 frontend
- Java 17 and Spring Boot REST API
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

Sample records should use synthetic names only. This demo intentionally does not implement authentication or team-level authorization.
