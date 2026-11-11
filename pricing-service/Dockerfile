# Build the jar first:  ./gradlew :pricing-service:bootJar
FROM eclipse-temurin:25.0.5_8-jre-alpine-3.24

RUN addgroup -S pricing && adduser -S pricing -G pricing
USER pricing

COPY build/libs/pricing-service.jar /app/pricing-service.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/pricing-service.jar"]
