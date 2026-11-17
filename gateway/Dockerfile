FROM gradle:9.9.1-jdk25-alpine AS build-gateway

WORKDIR /gateway

COPY . .

RUN gradle bootJar

FROM amazoncorretto:25

WORKDIR /gateway
COPY --from=build-gateway /gateway/build/libs/*.jar /gateway/app.jar

ENTRYPOINT ["java", "-Xmx2G", "-jar", "/gateway/app.jar"]

