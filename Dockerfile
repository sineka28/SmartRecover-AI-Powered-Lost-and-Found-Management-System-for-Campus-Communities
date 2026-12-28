# Stage 1: Build React frontend
FROM node:20-alpine AS frontend-builder

WORKDIR /frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY frontend/ ./
RUN npm run build


# Stage 2: Build Spring Boot backend
FROM eclipse-temurin:17-jdk AS backend-builder

WORKDIR /build

COPY mvnw pom.xml ./
COPY .mvn/ .mvn/

RUN chmod +x mvnw

COPY src/ src/

RUN rm -rf src/main/resources/static/*
COPY --from=frontend-builder /frontend/build/ src/main/resources/static/

RUN ./mvnw -B clean package -DskipTests


# Stage 3: Production runtime
FROM eclipse-temurin:17-jre AS runtime

WORKDIR /app

RUN mkdir -p /app/uploads \
    && chown -R 1000:0 /app

COPY --from=backend-builder --chown=1000:0 /build/target/*.jar /app/app.jar

USER 1000

ENV PORT=7860
ENV UPLOAD_DIR=/app/uploads

EXPOSE 7860

ENTRYPOINT ["sh", "-c", "java -Djava.security.egd=file:/dev/./urandom -Dserver.port=${PORT} -jar /app/app.jar"]
