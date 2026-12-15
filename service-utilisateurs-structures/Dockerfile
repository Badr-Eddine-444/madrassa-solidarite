FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B dependency:go-offline || true

COPY src ./src
RUN mvn -B package -DskipTests && cp target/service-utilisateurs-structures-0.0.1-SNAPSHOT.jar target/app.jar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=build /app/target/app.jar app.jar
USER spring

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
