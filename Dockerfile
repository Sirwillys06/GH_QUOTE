FROM node:22-alpine AS frontend
WORKDIR /work
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ .
RUN npm run build

FROM maven:3.9.11-eclipse-temurin-21 AS backend
WORKDIR /work
COPY backend/pom.xml .
COPY backend/src ./src
COPY --from=frontend /work/dist ./src/main/resources/static
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /work/target/gh-quote-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
