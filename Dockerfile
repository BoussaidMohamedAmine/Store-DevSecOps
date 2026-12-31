# Etape 1 : construction
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -q -B package -DskipTests

# Etape 2 : image distroless, sans shell ni gestionnaire de paquets, utilisateur non root
FROM gcr.io/distroless/java21-debian13:nonroot
WORKDIR /app
COPY --from=build /build/target/shop.jar shop.jar
USER nonroot
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "shop.jar"]
