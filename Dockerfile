# Build stage
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /app

# Copy Maven wrapper and pom.xml
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Download dependencies (cache layer)
RUN ./mvnw dependency:go-offline -B -q

# Copy source code
COPY src ./src

# Build the application
RUN ./mvnw package -DskipTests -q

# Runtime stage
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Copy the fat JAR from builder
COPY --from=builder /app/target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar app.jar

# Create non-root user
RUN addgroup -g 1000 -S appgroup && \
    adduser -u 1000 -S appuser -G appgroup

USER appuser

# Default entrypoint
ENTRYPOINT ["java", "-jar", "app.jar"]
