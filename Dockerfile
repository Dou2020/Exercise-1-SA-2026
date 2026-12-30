# syntax=docker/dockerfile:1
# Imagen de la API (E5):  docker build -t doueduar2020/academic-api:1.0.0 .
# Ningún secreto entra a la imagen: la base, JWT_SECRET y las cuentas llegan por variables de entorno al ejecutarla.

# Etapa 1: compilar con JDK y Maven Wrapper. Nada de esta etapa viaja a la imagen final.
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Capa de dependencias: se reutiliza de la caché mientras pom.xml no cambie. sed quita los fines de línea de Windows.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src/main/ src/main/
# El pom.xml empaqueta el contrato escrito: Swagger UI lo pide en /openapi.yaml.
COPY docs/openapi.yaml docs/openapi.yaml
# Las pruebas usan Testcontainers y se ejecutan antes, fuera de la imagen: ./mvnw test.
RUN ./mvnw -q -B -Dmaven.test.skip=true package

# Etapa 2: solo el JRE y el JAR, con un usuario sin privilegios.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S -G app app
COPY --from=build --chown=app:app /src/target/*.jar app.jar
USER app
EXPOSE 8080
# Perfil por defecto de cualquier contenedor: log en JSON. Se sobrescribe al ejecutar.
ENV SPRING_PROFILES_ACTIVE=docker \
    JAVA_OPTS="-XX:MaxRAMPercentage=75.0"
# Docker marca el contenedor healthy o unhealthy según la readiness, que incluye la base (Alpine trae wget, no curl).
HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=6 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness > /dev/null || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
