FROM gradle:8.9.0-jdk17-alpine as build-api

WORKDIR /api

COPY . .

RUN gradle bootJar

FROM amazoncorretto:17

WORKDIR /api
COPY --from=build-api /api/build/libs/*.jar /api/app.jar

ENTRYPOINT ["java", "-Xmx2G", "-jar", "/api/app.jar"]

