# Imagen del gateway que además sirve el frontend (un servicio menos que pagar). Contexto de construcción: la raíz del repositorio.
FROM node:24-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npx ng build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY gateway/pom.xml .
RUN mvn -q dependency:go-offline
COPY gateway/src src
# El gateway sirve lo que haya en static/ (ver FallbackSpa)
COPY --from=web /web/dist/frontend/browser src/main/resources/static
RUN mvn -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENV JAVA_OPTS="-XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
