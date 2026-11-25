# Built with the project's Gradle wrapper, so the Gradle version comes from gradle-wrapper.properties alone.
FROM eclipse-temurin:25-jdk-alpine AS build

WORKDIR /gateway
COPY . .

# The cache mount keeps Gradle and its downloads between local builds without putting them in the image.
RUN --mount=type=cache,target=/root/.gradle ./gradlew bootJar --no-daemon

# The jar needs only a JRE, and runs as an unprivileged user.
FROM eclipse-temurin:25-jre-alpine

RUN addgroup -S yum && adduser -S -D -H -G yum yum

WORKDIR /gateway
COPY --from=build /gateway/build/libs/*.jar /gateway/app.jar

USER yum
EXPOSE 9000

# Healthy once the gateway is ready for traffic (Boot's readiness group), whether or not the api is up. Alpine's busybox has wget.
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --start-interval=2s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:9000/actuator/health/readiness || exit 1

# The heap takes up to 75% of the container's memory limit instead of a fixed size; JAVA_TOOL_OPTIONS adds or overrides flags.
# An OutOfMemoryError ends the JVM, so restart: always starts a fresh one rather than leaving a broken one running.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "/gateway/app.jar"]
