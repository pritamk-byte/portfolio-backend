# Stage 1: Build with pre-installed Maven, GCS Maven Central mirror + retries, and cached dependency layer
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

# Use Google Cloud Maven Central mirror to avoid HTTP 429 rate-limits on shared CI/cloud runners
RUN mkdir -p /root/.m2 && printf '<settings>\n  <mirrors>\n    <mirror>\n      <id>google-maven-central</id>\n      <name>GCS Maven Central Mirror</name>\n      <url>https://maven-central.storage-download.googleapis.com/maven2/</url>\n      <mirrorOf>central</mirrorOf>\n    </mirror>\n  </mirrors>\n</settings>\n' > /root/.m2/settings.xml

COPY pom.xml .
RUN mvn -B dependency:go-offline -Dmaven.resolver.transport=wagon -Dmaven.wagon.http.retryHandler.count=5 -Dmaven.artifact.threads=2 --fail-at-end \
  || (rm -f /root/.m2/settings.xml && mvn -B dependency:go-offline -Dmaven.resolver.transport=wagon -Dmaven.wagon.http.retryHandler.count=5 -Dmaven.artifact.threads=2 --fail-at-end)

COPY src ./src
RUN mvn -B clean package -DskipTests -Dmaven.resolver.transport=wagon -Dmaven.wagon.http.retryHandler.count=5 -Dmaven.artifact.threads=2

# Stage 2: Run the application
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /app/target/portfolio-api-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
