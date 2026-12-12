FROM eclipse-temurin:27-jdk AS build
WORKDIR /workspace
COPY . .
RUN sh mvnw -B -DskipTests package

FROM eclipse-temurin:27-jre
WORKDIR /app
COPY --from=build /workspace/target/barbearias-backend-0.1.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
