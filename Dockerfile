FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline

COPY src ./src

RUN mvn clean package dependency:copy-dependencies -DincludeScope=runtime

# Etapa 2: execução
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/scoreinvest-1.0-SNAPSHOT.jar app.jar
COPY --from=build /app/target/dependency ./dependency

CMD ["java", "-cp", "app.jar:dependency/*", "org.invest.Main"]
