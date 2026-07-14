# Build context is the repository root (see docker-compose.yml).

# --- build stage ------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY llm-agent/pom.xml llm-agent/pom.xml
COPY orchestrator/pom.xml orchestrator/pom.xml
COPY orchestrator/src orchestrator/src
# retryHandler.count makes Maven retry transient artifact-download failures.
RUN mvn -q -pl orchestrator -am -DskipTests -Dmaven.wagon.http.retryHandler.count=3 clean package

# --- runtime stage ----------------------------------------------------------
FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app
COPY --from=build /workspace/orchestrator/target/app-exec.jar /app/app.jar
# The CLI reads the incident from --text / --file / stdin, passed as container args.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
