# --- Etapa 1: Compilación ---
FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app

# 1. Primero solo pom.xml para cachear las dependencias
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 2. Después el código fuente
COPY src ./src
RUN mvn clean package -DskipTests -B

# --- Etapa 2: Ejecución (imagen final ligera) ---
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /app/target/*.jar app.jar
RUN chown appuser:appgroup app.jar

USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]