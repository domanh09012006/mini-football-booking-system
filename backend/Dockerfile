# Multi-stage Dockerfile for Spring Boot backend (Java 21 + Gradle)
FROM eclipse-temurin:21-jdk AS builder

WORKDIR /app

# Copy Gradle wrapper and build descriptors first to cache dependencies
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle

# Guard against Windows CRLF line endings on gradlew
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew dependencies --no-daemon

# Copy application source and package executable boot jar only (exclude *-plain.jar)
COPY src ./src
RUN ./gradlew bootJar -x test --no-daemon \
    && mkdir -p /app/dist \
    && find build/libs -maxdepth 1 -type f -name '*.jar' ! -name '*-plain.jar' -exec cp {} /app/dist/app.jar \; \
    && test -f /app/dist/app.jar

# Runtime stage: slim JRE 21 running as non-root user
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd --system app && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app

COPY --from=builder --chown=app:app /app/dist/app.jar /app/app.jar

USER app

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
