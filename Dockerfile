# Builds the web app and the server, then runs them with the system FFmpeg.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY server/pom.xml server/
COPY web/ web/
COPY server/src server/src
RUN mvn -B -q -f server/pom.xml package -DskipTests

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /src/server/target/homecinema-server-*.jar home-cinema.jar
ENV HOMECINEMA_FFMPEG=ffmpeg \
    HOMECINEMA_FFPROBE=ffprobe \
    HOMECINEMA_MOVIES_PATH=/media/movies \
    HOMECINEMA_SERIES_PATH=/media/series \
    HOMECINEMA_INCOMING_PATH=/media/incoming \
    HOMECINEMA_DB_PATH=/app/data/homecinema.db \
    HOMECINEMA_HLS_CACHE=/app/cache/hls \
    HOMECINEMA_POSTER_CACHE=/app/cache/posters
EXPOSE 8090
CMD ["java", "-jar", "home-cinema.jar"]
