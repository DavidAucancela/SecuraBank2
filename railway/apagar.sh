#!/bin/bash
# Apaga los cinco servicios (quita su despliegue activo): dejan de consumir CPU y memoria y no se cobra por ellos.
# Se conservan el volumen de MySQL (datos de prueba), las variables, los secretos y el dominio. Para volver: railway/encender.sh
set -uo pipefail
cd "$(dirname "$0")/.."
for s in gateway servicio-creditos servicio-socios servicio-auth mysql; do
  railway down --service "$s" --yes >/dev/null 2>&1 && echo "apagado: $s" || echo "sin despliegue activo: $s"
done
railway usage 2>/dev/null | grep -E "Current usage|Estimated bill"
