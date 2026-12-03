# Single-container image for Render: Angular UI served by the Spring Boot API (same origin, no CORS needed).
# Build context: repository root.
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --ignore-scripts
COPY frontend/ ./
RUN npm run build

FROM maven:3.10.0-eclipse-temurin-27-alpine AS build
WORKDIR /src
COPY backend/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
COPY --from=web /web/dist/task-management-dashboard/browser/ ./src/main/resources/static/
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-alpine
# Apply Alpine security fixes released after the base image was built (the image scan fails on fixable HIGH/CRITICAL).
RUN apk upgrade --no-cache && addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /src/target/task-management-api-1.0.0.jar app.jar
EXPOSE 8080
# Render supplies DATABASE_URL as postgresql://user:pass@host[:port]/db. Keep only host[:port]/db for the JDBC URL
# (credentials come from DB_USERNAME/DB_PASSWORD) and pin this app to its own schema.
ENTRYPOINT ["/bin/sh", "-c", "if [ -n \"$DATABASE_URL\" ]; then export DB_URL=\"jdbc:postgresql://${DATABASE_URL##*@}?currentSchema=${DB_SCHEMA:-public}\"; fi; exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar"]
