#!/bin/bash
# Enciende el demo: reconstruye y sube los cinco servicios (4–5 min) y espera a que el gateway responda.
# El volumen de MySQL conserva los datos, así que no hace falta volver a sembrar. Apagar: railway/apagar.sh
# Encendido cuesta del orden de 0,02 USD por hora (≈1,4 GB de RAM). No lo deje encendido sin necesidad.
set -euo pipefail
cd "$(dirname "$0")/.."
bash railway/desplegar.sh solo-subir mysql servicio-auth servicio-socios servicio-creditos gateway > /dev/null
DOMINIO=$(railway domain list --service gateway 2>/dev/null | grep -o '[a-z0-9-]*\.up\.railway\.app' | head -1)
echo "esperando al gateway en https://$DOMINIO ..."
for i in $(seq 1 40); do
  if [ "$(curl -s -m 10 -o /dev/null -w '%{http_code}' "https://$DOMINIO/api/auth/invitado")" = "200" ]; then
    echo "listo: https://$DOMINIO  (acuérdese de ejecutar railway/apagar.sh al terminar)"; exit 0
  fi
  sleep 6
done
echo "El gateway no respondió a tiempo; revise: railway logs --service gateway" >&2; exit 1
