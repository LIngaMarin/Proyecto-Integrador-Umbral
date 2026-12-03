# Etapa 1: compilar el jar (Java 25 + Maven wrapper del proyecto)
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY pom.xml mvnw ./
COPY .mvn .mvn
RUN sh mvnw -q -DskipTests dependency:go-offline || true
COPY src src
COPY scripts/practicas-demo-postgresql.sql scripts/practicas-demo-postgresql.sql
RUN sh mvnw -q -DskipTests package && cp target/umbral-backend-*.jar app.jar

# Etapa 2: imagen liviana para ejecutar
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/app.jar app.jar
ENV SPRING_PROFILES_ACTIVE=integrado
# Render free tiene 512 MB: se limita el heap. PORT lo define Render.
CMD ["sh", "-c", "java -Duser.timezone=America/Lima -Xmx300m -XX:+UseSerialGC -Dserver.port=${PORT:-8080} -jar app.jar"]
