# Etapa 1: compilar el proyecto con Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
# Capa aparte: no se vuelven a descargar las dependencias si solo cambia el código
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

# Etapa 2: imagen final solo con el JAR
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S qatu && adduser -S qatu -G qatu
COPY --from=build /app/target/*.jar app.jar
USER qatu

EXPOSE 6060
ENTRYPOINT ["java", "-jar", "app.jar"]
