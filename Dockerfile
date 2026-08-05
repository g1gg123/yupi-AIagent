# syntax=docker/dockerfile:1

# Runtime-only image. Build first with:
#   ./mvnw clean package -Pdocker -DskipTests
FROM eclipse-temurin:21-jre-alpine

ARG JAR_FILE=target/yu-ai-agent-0.0.1-SNAPSHOT.jar

WORKDIR /app

RUN addgroup -S app \
    && adduser -S -G app app \
    && mkdir -p /app/tmp \
    && chown -R app:app /app

COPY --chown=app:app ${JAR_FILE} /app/app.jar

USER app

ENV SPRING_PROFILES_ACTIVE="docker" \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8123
VOLUME ["/app/tmp"]

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:8123/api/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
