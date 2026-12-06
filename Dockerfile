# syntax=docker/dockerfile:1
# Arsenal - multi-stage build: React frontend -> Spring Boot jar -> small JRE image.

FROM node:24-alpine AS frontend
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.10.0-eclipse-temurin-27 AS backend
WORKDIR /build/backend
COPY backend/pom.xml ./
RUN mvn -B -q -DskipFrontend=true dependency:go-offline
COPY backend/src ./src
COPY --from=frontend /build/frontend/dist /build/frontend/dist
RUN mvn -B -q -DskipFrontend=true -DskipTests package

FROM eclipse-temurin:25-jre-alpine
# set by docker-build.sh and the release workflow from backend/pom.xml
ARG VERSION=unknown
LABEL org.opencontainers.image.title="Arsenal" \
      org.opencontainers.image.version="$VERSION" \
      org.opencontainers.image.description="Weapon and licence manager for Belgian sport shooters and shooting ranges" \
      org.opencontainers.image.licenses="GPL-3.0-or-later" \
      org.opencontainers.image.source="https://github.com/pleysje/arsenal"
RUN addgroup -S arsenal && adduser -S -G arsenal -h /app arsenal \
    && mkdir -p /data && chown arsenal:arsenal /data
WORKDIR /app
COPY --from=backend /build/backend/target/arsenal.jar /app/arsenal.jar
USER arsenal
ENV ARSENAL_DATA_DIR=/data \
    ARSENAL_PORT=8080 \
    TZ=Europe/Brussels \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
VOLUME ["/data"]
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/liveness >/dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/arsenal.jar"]
