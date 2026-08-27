# =============================================================================
# Multi-stage build.
#
# Stage 1 ("build") has Maven and the full JDK and produces the jar.
# Stage 2 keeps only a JRE and that jar. Nothing from stage 1 is carried over
# except the artefact explicitly copied, so the source, the Maven cache and the
# compiler are all absent from the shipped image.
#
# The result is roughly 200 MB instead of roughly 700 MB, and the running
# container has no build tooling in it for an attacker to use.
# =============================================================================

# ------------------------------- Stage 1: build ------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /build

# Copy the POM alone first and pre-download the dependencies.
#
# Docker caches each layer and invalidates it only when its inputs change. Because
# pom.xml changes far less often than the source does, this layer is reused on
# almost every rebuild, and a code-only change does not re-download the internet.
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Now the source, which changes on every commit.
COPY src ./src

# -DskipTests because the tests already ran in CI before the image is built;
# running them here would make every deployment slower for no extra assurance.
RUN mvn -B clean package -DskipTests

# ------------------------------ Stage 2: runtime -----------------------------
FROM eclipse-temurin:17-jre-alpine AS runtime

WORKDIR /app

# Run as an unprivileged user. A process that is root inside the container is one
# container-escape bug away from being root on the host.
RUN addgroup -S spring && adduser -S spring -G spring

COPY --from=build /build/target/*.jar app.jar

RUN chown spring:spring /app/app.jar
USER spring

EXPOSE 8080

# Reports the container as unhealthy if the application stops responding, so an
# orchestrator can restart or replace it rather than routing traffic into a dead process.
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health || exit 1

# -XX:MaxRAMPercentage tells the JVM to size its heap from the container's memory
# limit rather than from the host's total memory, which is what causes a container
# to be killed for exceeding its limit under load.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
