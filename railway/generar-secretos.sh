#!/bin/bash
# Genera los secretos del despliegue en railway/.secretos (solo el propietario puede leerlo). No imprime ningún valor.
# No sobrescribe: para rotar los secretos, borre el archivo y vuelva a ejecutar (y reinicie MySQL con un volumen nuevo).
set -euo pipefail
cd "$(dirname "$0")"
if [ -f .secretos ]; then echo ".secretos ya existe; no se sobrescribe."; exit 0; fi
umask 077
clave() { python3 -c 'import secrets; print(secrets.token_urlsafe(24))'; }
{
  echo "MYSQL_ROOT_PASSWORD=$(clave)"
  echo "AUTH_DB_PASSWORD=$(clave)"
  echo "COOP_DB_PASSWORD=$(clave)"
  echo "CREDITOS_CLIENT_SECRET=$(clave)"
  # Contraseña temporal del administrador: se cambia en el primer ingreso (la pide el sistema)
  echo "ADMIN_CONTRASENA_INICIAL=$(clave)"
} > .secretos
# Clave RSA de firma de tokens (PKCS#8). Va aparte porque ocupa varias líneas.
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 2>/dev/null > .clave-jwt.pem
echo "Secretos generados en railway/.secretos y railway/.clave-jwt.pem"
