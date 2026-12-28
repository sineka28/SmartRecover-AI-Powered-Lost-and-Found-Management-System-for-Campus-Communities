# ── Stage 1: Build React production frontend ──────────────────────────────────
FROM node:20-alpine AS frontend-builder
WORKDIR /frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY frontend/ ./
RUN npm run build

# ── Stage 2: Build Spring Boot backend (Java 17) with fresh frontend bundle ────
FROM eclipse-temurin:17-jdk AS backend-builder
WORKDIR /build

COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
RUN chmod +x mvnw

COPY src/ src/
# Replace any stale committed static bundle with the freshly built React app
RUN rm -rf src/main/resources/static/*
COPY --from=frontend-builder /frontend/build/ src/main/resources/static/

RUN ./mvnw -B clean package -DskipTests

# ── Stage 3: Minimal non-root Java 17 runtime (Hugging Face Spaces compatible) ─
FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app

# Create non-root user with UID 1000 (expected by Hugging Face Docker Spaces)
RUN useradd -m -u 1000 -s /bin/sh appuser \
    && mkdir -p /app/uploads \
    && chown -R appuser:appuser /app

COPY --from=backend-builder --chown=appuser:appuser /build/target/*.jar /app/app.jar

USER 1000

ENV PORT=7860 \
    UPLOAD_DIR=/app/uploads

EXPOSE 7860

ENTRYPOINT ["sh", "-c", "java -Djava.security.egd=file:/dev/./urandom -Dserver.port=${PORT} -jar /app/app.jar"]
