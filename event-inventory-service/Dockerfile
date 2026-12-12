# Build context = repo root (see docker-compose.yml "context: .")
# ---- Build stage ----
FROM maven:3.9.14-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
COPY eureka-server/pom.xml eureka-server/pom.xml
COPY config-server/pom.xml config-server/pom.xml
COPY gateway/pom.xml gateway/pom.xml
COPY auth-service/pom.xml auth-service/pom.xml
COPY event-inventory-service/pom.xml event-inventory-service/pom.xml
COPY waiting-room-service/pom.xml waiting-room-service/pom.xml
COPY order-service/pom.xml order-service/pom.xml
COPY payment-service/pom.xml payment-service/pom.xml
COPY notification-service/pom.xml notification-service/pom.xml
# Cache dependency resolution across builds
RUN mvn -q -pl event-inventory-service -am dependency:go-offline

COPY event-inventory-service/src event-inventory-service/src
RUN mvn -q -pl event-inventory-service -am clean package -DskipTests

# ---- Runtime stage ----
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /workspace/event-inventory-service/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
