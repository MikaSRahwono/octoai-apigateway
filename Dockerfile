# Use an official OpenJDK runtime as a parent image (compatible with arm64)
# Use openjdk:17-slim as it supports multiple platforms
FROM openjdk:17-slim

# Set the working directory
WORKDIR /app

# Copy the built jar file from the build/libs directory
COPY build/libs/octoai-apigateway-0.0.1-SNAPSHOT.jar app.jar

# Expose the default Spring Boot port
EXPOSE 8080

# Run the jar file
ENTRYPOINT ["java", "-jar", "app.jar"]
