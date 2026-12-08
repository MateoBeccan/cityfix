# syntax=docker/dockerfile:1.7
FROM maven:3.9.13-eclipse-temurin-21-noble AS build
WORKDIR /build
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:go-offline
COPY src/main ./src/main
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/target/cityfix-*.jar /app/cityfix.jar
ENV JAVA_TOOL_OPTIONS="-Xms64m -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=1"
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/cityfix.jar"]
