# Taskflow: Team Task Management

A full-stack task board for small teams. A compact dashboard gives a project lead a quick view of open, active, and completed work. Team members can add tasks, assign owners, set priorities and due dates, search, filter by status, move tasks through the workflow, and delete completed or obsolete work.

## Stack

- Angular 22 frontend
- Java 17 and Spring Boot REST API
- H2 in-memory database

## Run locally

Start the API in one terminal:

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

## Test

```sh
cd backend && mvn test
cd frontend && npm test && npm run build
```

Sample records should use synthetic names only. This demo intentionally does not implement authentication or team-level authorization.
