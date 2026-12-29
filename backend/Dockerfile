FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app
COPY pom.xml ./
COPY docker-maven-settings.xml /tmp/settings.xml
RUN mvn -B -q -s /tmp/settings.xml dependency:go-offline
COPY src ./src
RUN mvn -B -q -s /tmp/settings.xml package -DskipTests

FROM amazoncorretto:17-alpine

RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/target/ordering-backend-*.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
