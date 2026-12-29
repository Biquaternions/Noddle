FROM eclipse-temurin:25-jdk AS build
WORKDIR /src

# the wrapper and the build files first, so the dependency layer is reused until they change
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --no-daemon -q dependencies --configuration runtimeClasspath > /dev/null

COPY src src
RUN ./gradlew --no-daemon -q bootJar

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S noodle && adduser -S -G noodle noodle \
    && mkdir -p /app/data && chown noodle:noodle /app/data
WORKDIR /app
COPY --from=build /src/build/libs/Noodle-*.jar app.jar

USER noodle
EXPOSE 8080
# only used by the disk storage
VOLUME /app/data
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
