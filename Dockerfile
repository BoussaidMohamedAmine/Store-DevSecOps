# Étape 1 : construction depuis les sources (comportement local inchangé).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -q -B package -DskipTests

# Base runtime commune, distroless, sans shell ni gestionnaire de paquets.
FROM gcr.io/distroless/java21-debian13:nonroot AS runtime
WORKDIR /app
USER nonroot
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "shop.jar"]

# CI : le JAR provient exactement du job Maven ayant réussi les tests.
FROM runtime AS ci
COPY jar/shop.jar shop.jar

# Cible par défaut : construction locale depuis les sources.
FROM runtime AS final
COPY --from=build /build/target/shop.jar shop.jar
