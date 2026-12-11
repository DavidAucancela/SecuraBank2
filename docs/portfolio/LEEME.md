# SecuraBank 2 en el portfolio

Material listo para la sección `#dev` de https://davidaucancela-portfolio.vercel.app/ (repositorio `DavidAucancela/Portfolio`).

- `ficha-securabank2.json`: entrada bilingüe (es/en) con el mismo esquema de `data/dev-projects.json`.
- `imagenes/`: cinco capturas WebP (≈1500 px, 25–50 KB). Orden en la ficha: trazabilidad del crédito (portada), ingreso con el botón
  de invitado, evaluación previa de reglas, lista de créditos y lista de socios.

## Cómo integrarlo
1. Copiar `imagenes/*.webp` a `public/images/projects/securabank2/` del portfolio.
2. Agregar el objeto de `ficha-securabank2.json` al arreglo de `data/dev-projects.json`. El id (`project-022`) era el siguiente libre
   al preparar la ficha; vuelva a comprobarlo si el portfolio cambió.
3. `npm run build` en el portfolio y revisar la tarjeta en `#dev`.

## Decisiones
- **Entrada nueva, no reemplazo**: la ficha `securabank` existente es el proyecto original (Node/Express + PostgreSQL, otro repositorio).
- **`liveUrl: null`**: el demo de Railway vive apagado para no generar costo (`railway/encender.sh` lo levanta en 4–5 min). Así no queda un
  enlace roto. Si se enciende para una entrevista, basta con ejecutar el script y poner el dominio mientras dure.
- **Métricas**: 259 pruebas = gateway 17 + auth 30 + socios 57 + créditos 75 + frontend 80 (últimas ejecuciones locales); 1,4 GB medido en
  Railway con los cinco servicios.
- Las capturas salen de una copia local con datos sembrados por `railway/sembrar_demo.py` (nombres y cédulas ficticios).

## Antes de publicar el enlace al repositorio
`repoUrl` apunta a `main`, que aún no tiene las fases 8–10, el invitado ni el despliegue: hay que fusionar los PR #6, #7, #8 y #9 en ese orden.
