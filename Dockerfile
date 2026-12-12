# syntax=docker/dockerfile:1

# ---- Build-Stage ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests \
 && mvn -q -B dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib

# ---- Runtime-Stage ----
FROM eclipse-temurin:17-jre
WORKDIR /app

# Nicht als root laufen; /app/data ist das Volume fuer data/watched.db
RUN useradd -r -u 1001 -d /app tracker \
 && mkdir -p /app/data /app/config \
 && chown -R tracker /app

COPY --from=build /build/target/jellyfin-progress-tracker-0.1.0.jar /app/app.jar
COPY --from=build /build/target/lib /app/lib

ENV WEB_PORT=8080
USER tracker
VOLUME /app/data
EXPOSE 8080

# Hinweis: Die mainClass im pom.xml (de.mammouth.jellyfinprogress.Main) passt nicht
# zum tatsaechlichen Paket (jellyfinprogress.Main). Deshalb Start per Classpath.
# Ohne config/application.properties werden Defaults bzw. Umgebungsvariablen genutzt.
ENTRYPOINT ["java", "-cp", "/app/app.jar:/app/lib/*", "jellyfinprogress.Main"]
