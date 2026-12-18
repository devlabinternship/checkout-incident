# Build from the repository root: docker build -f payment-provider-sim/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY checkout-service/pom.xml checkout-service/
COPY payment-provider-sim/pom.xml payment-provider-sim/
RUN mvn -q -B -pl payment-provider-sim -am dependency:go-offline
COPY checkout-service/src checkout-service/src
COPY payment-provider-sim/src payment-provider-sim/src
RUN mvn -q -B -pl payment-provider-sim -am -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/payment-provider-sim/target/payment-provider-sim-*.jar app.jar
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
