# Etape 1 : construction
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -q -B package -DskipTests

# Etape 2 : image finale avec le JRE et le JAR uniquement, sans Maven ni sources
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/target/shop.jar shop.jar
USER app
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=30s \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/api/products || exit 1
ENTRYPOINT ["java", "-jar", "shop.jar"]
