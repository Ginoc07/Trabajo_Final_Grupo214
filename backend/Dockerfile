# ---------- Etapa 1: compilación ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Se omite la compilación/ejecución de tests para acelerar el despliegue
RUN mvn -B -q clean package -Dmaven.test.skip=true

# ---------- Etapa 2: ejecución ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/inventario.jar app.jar
ENV PORT=8080
EXPOSE 8080
# Memoria acotada para planes gratuitos (512 MB)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
