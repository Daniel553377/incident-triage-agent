# Build context is the repository root (see docker-compose.yml).

# --- build stage ------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
# Copy the reactor poms first (better layer caching), then this module's sources.
COPY pom.xml ./
COPY llm-agent/pom.xml llm-agent/pom.xml
COPY orchestrator/pom.xml orchestrator/pom.xml
COPY llm-agent/src llm-agent/src
# retryHandler.count makes Maven retry transient artifact-download failures.
RUN mvn -q -pl llm-agent -am -DskipTests -Dmaven.wagon.http.retryHandler.count=3 clean package

# --- runtime stage ----------------------------------------------------------
FROM eclipse-temurin:17-jre AS runtime
# curl is used by the docker-compose healthcheck.
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/llm-agent/target/app-exec.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
