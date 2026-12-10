#!/bin/bash
# Despliegue de SecuraBank en Railway con poco consumo: MySQL + servicio-auth + servicio-socios + servicio-creditos +
# gateway (que también sirve el frontend). Solo el gateway tiene dominio público; el resto habla por la red privada.
#
# Requisitos: Railway CLI con sesión iniciada (`railway login`), Docker no hace falta (Railway construye las imágenes).
# Uso:  bash railway/desplegar.sh [nombre-del-proyecto]     (primera vez)
#       bash railway/desplegar.sh solo-subir [servicio...]   (redespliegue de uno o varios servicios)
# Los secretos salen de railway/.secretos y railway/.clave-jwt.pem (ver generar-secretos.sh) y nunca se imprimen.
set -euo pipefail
cd "$(dirname "$0")/.."

SERVICIOS=(mysql servicio-auth servicio-socios servicio-creditos gateway)
# Memoria de cada JVM (medida en local con el flujo completo; ver README). Metaspace es solo un tope.
JVM_BASE="-XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError -Xms16m -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=25 -XX:MaxDirectMemorySize=16m -XX:ReservedCodeCacheSize=24m"
JVM_NEGOCIO="$JVM_BASE -Xmx96m -XX:MaxMetaspaceSize=192m"
JVM_GATEWAY="$JVM_BASE -Xmx72m -XX:MaxMetaspaceSize=128m"
# Pool de conexiones y hilos pequeños: aquí no hay concurrencia que lo justifique
AJUSTES_NEGOCIO=(SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=3 SERVER_TOMCAT_THREADS_MAX=10)

fijar() { local servicio=$1; shift; railway variable set --service "$servicio" --skip-deploys "$@" >/dev/null; }
# Valor secreto desde un archivo, por la entrada estándar: no aparece en argumentos ni en pantalla
secreto() { local servicio=$1 clave=$2; grep "^$clave=" railway/.secretos | cut -d= -f2- | railway variable set "$clave" --stdin --service "$servicio" --skip-deploys >/dev/null; }
subir() { echo "→ subiendo $1"; case "$1" in
    mysql) railway up railway/mysql --path-as-root --service mysql --ci ;;
    gateway) railway up --service gateway --ci ;;   # contexto: la raíz (necesita frontend/ y gateway/)
    *) railway up "$1" --path-as-root --service "$1" --ci ;;
  esac; }

if [ "${1:-}" = "solo-subir" ]; then
  shift; for s in "${@:-${SERVICIOS[@]}}"; do subir "$s"; done; exit 0
fi

[ -f railway/.secretos ] && [ -f railway/.clave-jwt.pem ] || bash railway/generar-secretos.sh
railway status >/dev/null 2>&1 || railway init --name "${1:-securabank}"

echo "→ creando servicios"
for s in "${SERVICIOS[@]}"; do railway add --service "$s" >/dev/null 2>&1 || echo "  (ya existía: $s)"; done

echo "→ MySQL (volumen y secretos)"
# Sin volumen los datos se perderían en cada reinicio. El CLI exige tener el servicio enlazado para crearlo.
railway service link mysql >/dev/null
railway volume add --mount-path /var/lib/mysql >/dev/null || { echo "No se pudo crear el volumen de MySQL (¿ya existe?). Revíselo antes de seguir."; exit 1; }
for k in MYSQL_ROOT_PASSWORD AUTH_DB_PASSWORD COOP_DB_PASSWORD; do secreto mysql $k; done

echo "→ servicio-auth"
fijar servicio-auth DB_HOST='${{mysql.RAILWAY_PRIVATE_DOMAIN}}' DB_USER=auth DB_PASSWORD='${{mysql.AUTH_DB_PASSWORD}}' \
  AUTH_INVITADO=true AUTH_COOKIE_SEGURA=true JAVA_OPTS="$JVM_NEGOCIO" "${AJUSTES_NEGOCIO[@]}"
secreto servicio-auth CREDITOS_CLIENT_SECRET
secreto servicio-auth ADMIN_CONTRASENA_INICIAL
railway variable set AUTH_CLAVE_PRIVADA --stdin --service servicio-auth --skip-deploys < railway/.clave-jwt.pem >/dev/null

JWKS='http://${{servicio-auth.RAILWAY_PRIVATE_DOMAIN}}:8083/.well-known/jwks.json'
echo "→ servicio-socios y servicio-creditos"
fijar servicio-socios DB_HOST='${{mysql.RAILWAY_PRIVATE_DOMAIN}}' DB_USER=coop DB_PASSWORD='${{mysql.COOP_DB_PASSWORD}}' \
  AUTH_JWKS_URI="$JWKS" JAVA_OPTS="$JVM_NEGOCIO" "${AJUSTES_NEGOCIO[@]}"
fijar servicio-creditos DB_HOST='${{mysql.RAILWAY_PRIVATE_DOMAIN}}' DB_USER=coop DB_PASSWORD='${{mysql.COOP_DB_PASSWORD}}' \
  AUTH_JWKS_URI="$JWKS" JAVA_OPTS="$JVM_NEGOCIO" "${AJUSTES_NEGOCIO[@]}" \
  SOCIOS_URL='http://${{servicio-socios.RAILWAY_PRIVATE_DOMAIN}}:8081' \
  AUTH_TOKEN_URI='http://${{servicio-auth.RAILWAY_PRIVATE_DOMAIN}}:8083/oauth2/token' \
  CREDITOS_CLIENT_SECRET='${{servicio-auth.CREDITOS_CLIENT_SECRET}}' \
  REGLA_ANTIGUEDAD_MESES=0   # demostración: los socios de prueba son nuevos

echo "→ gateway (con el frontend)"
fijar gateway AUTH_URL='http://${{servicio-auth.RAILWAY_PRIVATE_DOMAIN}}:8083' AUTH_JWKS_URI="$JWKS" \
  SOCIOS_URL='http://${{servicio-socios.RAILWAY_PRIVATE_DOMAIN}}:8081' \
  CREDITOS_URL='http://${{servicio-creditos.RAILWAY_PRIVATE_DOMAIN}}:8082' \
  RAILWAY_DOCKERFILE_PATH=railway/gateway-web.Dockerfile JAVA_OPTS="$JVM_GATEWAY" \
  GATEWAY_SALTOS_PROXY=2 LOGIN_MAXIMO_POR_MINUTO=30

for s in "${SERVICIOS[@]}"; do subir "$s"; done

echo "→ dominio público del gateway"
railway domain --service gateway
echo "Listo. Siembre los datos de prueba con: bash railway/sembrar-demo.sh https://<dominio>"
