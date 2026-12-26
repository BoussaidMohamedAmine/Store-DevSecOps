# FAILLES : execution en root, image de build complete (JDK + Maven + sources) livree en production
FROM maven:3.9-eclipse-temurin-21
WORKDIR /app
COPY . .
RUN mvn -q -B package -DskipTests
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
CMD ["java", "-jar", "target/shop.jar"]
