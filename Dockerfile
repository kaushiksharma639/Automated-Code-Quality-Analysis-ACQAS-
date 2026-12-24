# Stage 1: Build the React + Vite frontend
FROM node:22-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Stage 2: Build the Spring Boot backend JAR with embedded frontend assets
FROM maven:3.9-eclipse-temurin-21-alpine AS backend-build
WORKDIR /app
COPY pom.xml ./
RUN mvn -B dependency:go-offline
COPY src ./src
COPY --from=frontend-build /app/src/main/resources/static ./src/main/resources/static
RUN mvn -B clean package -DskipTests \
    && mkdir -p /app/dist \
    && find target -maxdepth 1 -name "*.jar" ! -name "*original*" -exec cp {} /app/dist/app.jar \;

# Stage 3: Minimal non-root JRE runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S acqas && adduser -S acqas -G acqas
COPY --from=backend-build --chown=acqas:acqas /app/dist/app.jar /app/app.jar

USER acqas
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD wget -qO- http://localhost:8080/api/health >/dev/null 2>&1 || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
