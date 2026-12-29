FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Los tests usan Testcontainers y corren en CI, no al armar la imagen.
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -D posada && mkdir -p /app/data/photos && chown -R posada /app/data
USER posada
COPY --from=build /app/target/posada-api.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
