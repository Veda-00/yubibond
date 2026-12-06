# Multi-stage build: tests run during the image build (use --build-arg SKIP_TESTS=true to skip).
FROM maven:3.9.9-eclipse-temurin-21 AS build
ARG SKIP_TESTS=false
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests=${SKIP_TESTS}

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/bond-engine.jar /app/bond-engine.jar
EXPOSE 8080
# Default: REST API on :8080 (Swagger UI at /swagger-ui.html). Pass --demo to print sample valuations and exit.
ENTRYPOINT ["java", "-jar", "/app/bond-engine.jar"]
