# Project process log

## Goal

Demonstrate a practical team workflow tool with a real Angular client and Spring Boot API.

## Work completed

1. Added a task model with title, description, assignee, due date, priority, and workflow status.
2. Added Spring Boot REST endpoints to list/filter, create, edit, change status, and delete tasks, backed by a dedicated local PostgreSQL database.
3. Added three synthetic starter tasks so the UI has a useful first-run state.
4. Built a responsive Angular dashboard with open/in-progress/completed counts, search, status filtering, priority labels, quick-add form, status cycling, and delete controls.
5. Configured the Angular dev server proxy for `/api` and wrote setup instructions.
6. Added backend integration tests and an Angular component test for task counts and filtering.
7. Replaced the visually similar green dashboard with a navy-and-coral Kanban board and a horizontal workspace bar.
8. Made Board, Activity, Settings, New Task, task status, delete confirmation, and refresh controls functional. Activity records actions for the current browser session, and settings toggle compact cards.

## Build and verification

- Backend: `mvn test` passed (2 tests, 0 failures, 0 errors).
- Frontend: Angular production build passed.
- Frontend: Vitest component suite passed (1 test, 0 failures).
- `npm audit` on the final lockfile reported 0 vulnerabilities.
- Frontend dependencies are pinned and recorded in `package-lock.json`; `npm ci --ignore-scripts` succeeded.
- Final frontend verification: `npm test` passed (1 test) and `npm run build` passed after the redesign and control updates.
- The first Angular 20 lockfile resolution reported 25 advisories, including 2 critical. No packages were installed from that lockfile. The app was moved to Angular 22.3.0 and Vitest 5.1.2; the refreshed lockfile audited cleanly before installation.

## Security and data choices

- Test and starter task names use synthetic demo data.
- Database passwords are generated locally and kept only in Git-ignored `.env` files.
- The PostgreSQL development cluster listens on loopback only at port 5433.
- Automated tests use a separate in-memory H2 database; test runs do not connect to or clear the persistent PostgreSQL database.
- No personal data was sent to external services.

## PostgreSQL persistence

- Installed PostgreSQL 18.7 from EnterpriseDB?s official distribution and verified its SHA-256 against the Windows package catalog.
- Created a workspace-owned PostgreSQL cluster with a separate `task_management` database and `task_app` role.
- Task changes survive API restarts; starter data is seeded only if the database is empty.
- Verified persistence by creating a synthetic task, restarting the API, confirming the task remained, and deleting the verification task. The database retains three synthetic starter tasks.
- Backend verification: `mvn test` passed (2 tests); PostgreSQL restart check passed.

## GitHub status

- Public repository: https://github.com/Ash-oezstzzf/task-management-app
- Latest PostgreSQL implementation commit pushed to `main`: `0fefcac`.
- Local `.env` credentials and PostgreSQL data are excluded from the repository.
