# ---------- Etape 1 : build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Copie du pom d'abord pour profiter du cache Docker sur les dépendances
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- Etape 2 : exécution ----------
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

# pg_dump/pg_restore version 16 (identique au service "db" de docker-compose.yml) via le dépôt
# officiel PGDG - le paquet Ubuntu par défaut (v14) n'offre aucune garantie de compatibilité
# avec un serveur v16, inacceptable pour une fonctionnalité de sauvegarde/restauration.
# curl est conservé dans l'image finale (pas purgé) : utilisé aussi par le healthcheck Docker
# (docker-compose.yml) pour interroger /actuator/health.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl ca-certificates gnupg \
    && install -d /usr/share/postgresql-common/pgdg \
    && curl -o /usr/share/postgresql-common/pgdg/apt.postgresql.org.asc --fail \
         https://www.postgresql.org/media/keys/ACCC4CF8.asc \
    && echo "deb [signed-by=/usr/share/postgresql-common/pgdg/apt.postgresql.org.asc] https://apt.postgresql.org/pub/repos/apt jammy-pgdg main" \
         > /etc/apt/sources.list.d/pgdg.list \
    && apt-get update \
    && apt-get install -y --no-install-recommends postgresql-client-16 \
    && apt-get purge -y gnupg \
    && apt-get autoremove -y \
    && rm -rf /var/lib/apt/lists/*

RUN useradd --no-create-home --shell /usr/sbin/nologin appuser
COPY --from=build /build/target/*.jar app.jar
# Les fins de ligne Windows empêcheraient le script de démarrer.
COPY demarrer.sh demarrer.sh
RUN sed -i 's/\r$//' demarrer.sh && chmod 755 demarrer.sh
RUN mkdir -p /app/backups /app/storage \
    && chown appuser:appuser app.jar /app/backups /app/storage
USER appuser

EXPOSE 8080

ENTRYPOINT ["/app/demarrer.sh"]
