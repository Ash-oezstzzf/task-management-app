# Project process log

## Goal

Demonstrate a practical team workflow tool with a real Angular client and Spring Boot API.

## Work completed

1. Added a task model with title, description, assignee, due date, priority, and workflow status.
2. Added Spring Boot REST endpoints to list/filter, create, edit, change status, and delete tasks, backed by H2.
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

- Test and sample task names are synthetic.
- No authentication, analytics, or real user/team data is included.
- Dependencies were obtained from the official npm registry and install lifecycle scripts were skipped.

## GitHub status

The project is isolated in its own local Git repository folder. No GitHub remote is configured and no code has been uploaded yet.
