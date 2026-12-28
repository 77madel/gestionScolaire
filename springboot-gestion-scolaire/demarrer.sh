#!/bin/sh
# Démarre l'application dans son conteneur. Sur un petit hébergement (768 Mo ou moins), les réglages
# par défaut de Java laissent trop peu de place à l'application, qui s'arrête au démarrage.
LIMITE=$(cat /sys/fs/cgroup/memory.max 2>/dev/null || cat /sys/fs/cgroup/memory/memory.limit_in_bytes 2>/dev/null)
case "$LIMITE" in ''|*[!0-9]*) MO=99999 ;; *) MO=$((LIMITE / 1048576)) ;; esac

if [ "$MO" -le 768 ]; then
  echo "Petite mémoire ($MO Mo) : réglages économes."
  export MALLOC_ARENA_MAX=2
  export DB_POOL_MAX="${DB_POOL_MAX:-8}" DB_POOL_MIN_IDLE="${DB_POOL_MIN_IDLE:-2}"
  export TOMCAT_THREADS_MAX="${TOMCAT_THREADS_MAX:-40}" TOMCAT_THREADS_MIN_SPARE="${TOMCAT_THREADS_MIN_SPARE:-5}"
  export SPRING_DATA_JPA_REPOSITORIES_BOOTSTRAP_MODE="${SPRING_DATA_JPA_REPOSITORIES_BOOTSTRAP_MODE:-lazy}"
  set -- -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=64m -Xss512k "-Xmx$((MO * 37 / 100))m"
fi

exec java "$@" -jar "${APP_JAR:-/app/app.jar}"
