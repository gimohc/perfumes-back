# Stage 1: Build the application
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
COPY ruml-backend-core ./ruml-backend-core
COPY ruml-backend-presentation ./ruml-backend-presentation

# Build the application
RUN mvn clean package -DskipTests -B -pl ruml-backend-presentation/ruml-backend-presentation-controller-main -am

# Extract layers using Spring Boot's layertools
WORKDIR /app/ruml-backend-presentation/ruml-backend-presentation-controller-main/target
RUN java -Djarmode=layertools -jar ruml-backend-presentation-controller-main-1.0-SNAPSHOT.jar extract

# Stage 2: Create the runtime image
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Add a non-root user
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Copy extracted layers
COPY --from=builder /app/ruml-backend-presentation/ruml-backend-presentation-controller-main/target/dependencies/ ./
COPY --from=builder /app/ruml-backend-presentation/ruml-backend-presentation-controller-main/target/spring-boot-loader/ ./
COPY --from=builder /app/ruml-backend-presentation/ruml-backend-presentation-controller-main/target/snapshot-dependencies/ ./
COPY --from=builder /app/ruml-backend-presentation/ruml-backend-presentation-controller-main/target/application/ ./

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
EXPOSE 8080
