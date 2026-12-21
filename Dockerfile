# syntax=docker/dockerfile:1.7
FROM eclipse-temurin:21-jdk-alpine@sha256:c07bb82e004a166b5d3d63b84ad70e2e822f228505e2e0c0b8dfdc2890d22f13 AS builder

WORKDIR /workspace

COPY gradle gradle
COPY gradlew gradlew
COPY gradlew.bat gradlew.bat
COPY build.gradle settings.gradle gradle.properties ./
RUN chmod +x gradlew

COPY src src
RUN --mount=type=cache,target=/root/.gradle \
  sh -c 'for attempt in 1 2 3; do \
    ./gradlew clean bootJar --no-daemon --console=plain && exit 0; \
    echo "Gradle dependency resolution failed (attempt ${attempt}/3); retrying"; \
    sleep $((attempt * 15)); \
  done; exit 1'

FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70 AS runtime

RUN addgroup -S fincore && adduser -S fincore -G fincore

WORKDIR /app

COPY --from=builder --chown=fincore:fincore /workspace/build/libs/fincore-*.jar app.jar

USER fincore
EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -Dfile.encoding=UTF-8"

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

CMD ["java", "-jar", "/app/app.jar"]

