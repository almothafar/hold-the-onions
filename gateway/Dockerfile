FROM gradle:8.9.0-jdk17-alpine as build-gateway

WORKDIR /gateway

COPY . .

RUN gradle bootJar

FROM amazoncorretto:17

WORKDIR /gateway
COPY --from=build-gateway /gateway/build/libs/*.jar /gateway/app.jar

ENTRYPOINT ["java", "-Xmx2G", "-jar", "/gateway/app.jar"]

