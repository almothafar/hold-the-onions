FROM gradle:9.9.1-jdk25-alpine AS build-api

WORKDIR /api

COPY . .

RUN gradle bootJar

FROM amazoncorretto:25

WORKDIR /api
COPY --from=build-api /api/build/libs/*.jar /api/app.jar

ENTRYPOINT ["java", "-Xmx2G", "-jar", "/api/app.jar"]

