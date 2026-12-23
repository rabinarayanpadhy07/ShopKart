# Stage 1: Build the Spring Boot backend
FROM maven:3.9.6-eclipse-temurin-17 AS backend-builder
WORKDIR /app

COPY pom.xml ./
RUN mvn dependency:go-offline -B

COPY src ./src/
RUN mvn package -DskipTests -B

# Stage 2: Run the Spring Boot application as non-root with proper SIGTERM forwarding
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=backend-builder --chown=spring:spring /app/target/shopkart-0.0.1-SNAPSHOT.jar app.jar
USER spring:spring
EXPOSE 9090
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget -qO- http://localhost:9090/api/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
