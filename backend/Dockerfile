# Stage 1: Build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S monoflexia && adduser -S monoflexia -G monoflexia
COPY --from=build /app/target/*.jar /app/app.jar
RUN chown monoflexia:monoflexia /app/app.jar
USER monoflexia
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
