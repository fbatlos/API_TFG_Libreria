FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN bash ./gradlew dependencies --no-daemon -q > /dev/null
COPY src src
RUN bash ./gradlew bootWar --no-daemon -q

FROM eclipse-temurin:17-jre
RUN useradd --system app
COPY --from=build /src/build/libs/aplicacion-0.0.1-SNAPSHOT.war /app.war
USER app
CMD ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app.war"]
