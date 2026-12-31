# Java side of the Multi-Model OCR System.
#
#   docker compose up                                   web demo on :8080
#   docker compose run --rm ocr-batch <file>.ip1        batch run

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Dependencies first, so a source change does not re-download Spring Boot.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies || true

COPY src ./src
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app

# The built-in Java recogniser draws its reference characters with AWT, so the
# image needs real fonts. Without these the templates come out blank and the
# OFFLINE mode recognises nothing.
RUN apt-get update \
    && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core fonts-liberation \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build /build/build/libs/*.jar /app/app.jar
COPY jobs ./jobs
COPY samples ./samples

ENV JAVA_TOOL_OPTIONS="-Djava.awt.headless=true"
EXPOSE 8080

# No argument starts the web application; an .ip file name runs that batch job.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
