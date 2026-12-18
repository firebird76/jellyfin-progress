# syntax=docker/dockerfile:1

# ---- Build-Stage ----
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
# Das maven-dependency-plugin in der pom.xml kopiert die Laufzeit-Abhaengigkeiten
# waehrend "package" nach target/lib; ein extra Aufruf ist nicht noetig.
RUN mvn -q -B package -DskipTests

# ---- Runtime-Stage ----
FROM eclipse-temurin:25-jre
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

# Start per Classpath: JAR plus alle Abhaengigkeiten aus /app/lib.
# Ohne config/application.properties werden Defaults bzw. Umgebungsvariablen genutzt.
ENTRYPOINT ["java", "-cp", "/app/app.jar:/app/lib/*", "jellyfinprogress.Main"]
