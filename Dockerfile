# Build stage
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Runtime stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S helvetia && adduser -S helvetia -G helvetia
COPY --from=build /app/target/*.jar app.jar
USER helvetia
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]