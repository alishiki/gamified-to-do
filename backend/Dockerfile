FROM azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23 AS build

WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw
COPY src/ src/

RUN ./mvnw -B -DskipTests package

FROM azul-zulu:25.38-25.0.5-jre-headless-alpine3.23 AS runtime

WORKDIR /app

RUN addgroup -S app && adduser -S -G app app
COPY --from=build /workspace/target/gamified-to-do-1.0-SNAPSHOT.jar /app/app.jar

USER app
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
