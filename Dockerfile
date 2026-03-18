# ---- Stage 1: Build ----
FROM maven:3.9.9-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy full project
COPY . .

# Build the application
RUN mvn clean package -DskipTests


# ---- Stage 2: Run ----
FROM eclipse-temurin:17-jdk-jammy

WORKDIR /app

# Copy built JAR (auto-detect version using wildcard)
COPY --from=builder /app/target/*.jar app.jar

# Expose port
EXPOSE 8080

# Run with dynamic port support (important for cloud)
ENTRYPOINT ["sh", "-c", "java -jar app.jar --server.port=${PORT:-8080}"]