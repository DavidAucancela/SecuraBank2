# SecuraBank2 — Mini Core Cooperativo

## Arquitectura

```
                ┌──────────────────────┐
                │  frontend (Angular)  │  :4200
                └─────────┬────────────┘
                          │ HTTP/REST
          ┌───────────────┴───────────────┐
          ▼                               ▼
┌─────────────────────┐   REST   ┌─────────────────────┐
│  servicio-socios    │◄─────────│  servicio-creditos  │
│  Spring Boot :8081  │          │  Spring Boot :8082  │
└─────────┬───────────┘          └─────────┬───────────┘
          ▼                                ▼
   MySQL: socios_db                 MySQL: creditos_db
```

- Cada microservicio tiene **su propia base de datos** (no comparten tablas).
- Créditos consulta a Socios por REST (validar socio activo, saldo de ahorro, desembolso).
- Todo se levanta con `docker compose up`.

## Estructura

```
SecuraBank2/
├── servicio-socios/      # Java 21 + Spring Boot 4 + MySQL
├── servicio-creditos/    # Java 21 + Spring Boot 4 + MySQL
├── gateway/              # Spring Cloud Gateway :8080
├── frontend/             # Angular 22
├── docker/mysql/         # scripts init (crea socios_db y creditos_db)
└── docker-compose.yml
```

## Dominio inicial

### Servicio de socios y cuentas de ahorro
| Entidad | Campos clave |
|---|---|
| Socio | id, cedula (única), nombres, apellidos, email, telefono, fechaIngreso, estado (ACTIVO/INACTIVO) |
| CuentaAhorro | id, numeroCuenta (único), socioId, saldo, estado, fechaApertura |
| Movimiento | id, cuentaId, tipo (DEPOSITO/RETIRO/DESEMBOLSO), monto, saldoResultante, fecha |

Endpoints: `/api/socios` (CRUD), `/api/cuentas` (abrir, consultar), `/api/cuentas/{id}/depositos`, `/api/cuentas/{id}/retiros`, `/api/cuentas/{id}/movimientos`.

### Servicio de créditos
| Entidad | Campos clave |
|---|---|
| Credito | id, socioId, cuentaDesembolsoId, monto, tasaAnual, plazoMeses, estado (SOLICITADO/APROBADO/RECHAZADO/DESEMBOLSADO/CANCELADO), fechaSolicitud |
| Cuota | id, creditoId, numero, fechaVencimiento, capital, interes, total, estado (PENDIENTE/PAGADA) |

Endpoints: `/api/creditos` (solicitar, listar), `/api/creditos/{id}/aprobar`, `/rechazar`, `/desembolsar`, `/api/creditos/{id}/tabla-amortizacion`, `/api/creditos/{id}/pagos`.

## Hoja de ruta

1. **Fase 0 – Base ✅**: estructura, docker-compose con MySQL, proyectos Spring Boot vacíos con health check.
2. **Fase 1 – Socios ✅**: CRUD de socios + validaciones (cédula ecuatoriana, unicidad).
3. **Fase 2 – Cuentas ✅**: apertura, depósitos, retiros, movimientos (transaccional, sin saldo negativo).
4. **Fase 3 – Créditos ✅**: solicitud, reglas de aprobación, tabla de amortización (método francés).
5. **Fase 4 – Integración ✅**: créditos ↔ socios (validar socio, desembolso a cuenta).
6. **Fase 5 – Frontend ✅**: Angular con módulos socios, cuentas, créditos (simulación, decisión del asesor, desembolso y pagos idempotentes).
7. **Fase 6 – Calidad ✅**: errores ProblemDetail en todas las capas (incluido el gateway), Swagger/OpenAPI unificado, tests de controlador e integración con Testcontainers, Flyway.
8. **Fase 7 – Sistema de diseño ✅**: tokens en tres capas, tema claro/oscuro, componentes propios sobre Angular CDK, layout con menú lateral y pantallas migradas.
9. **Fase 8 – Autenticación (backend)**: `servicio-auth` con JWT, roles y permisos por endpoint en el gateway y los servicios.
10. **Fase 9 – Auditoría y cuatro ojos**: quién creó, aprobó y desembolsó cada crédito; quien solicita no aprueba; endpoints de resumen.
11. **Fase 10 – Autenticación (frontend)**: login, cambio de contraseña, renovación de sesión, guardas por rol, administración de usuarios.
12. **Fase 11 – Rediseño de pantallas**: inicio con indicadores, ficha 360 del socio, solicitud por pasos, bandeja de pagos pendientes, búsqueda global.
13. **Fase 12 – Calidad del frontend**: e2e con Playwright por rol, auditoría de accesibilidad y CI en GitHub Actions.

## Decisiones tomadas

1. **Aprobación semiautomática**: el sistema evalúa las reglas y el asesor aprueba o rechaza.
   Reglas (valores en `application.yml`, no en código): antigüedad mínima (3 meses), encaje del 10 % del monto en ahorros, cuota ≤ X % de los ingresos declarados.
   Estados: `SOLICITADO → APROBADO | RECHAZADO`, `APROBADO → DESEMBOLSADO → CANCELADO`.
2. **Productos de crédito** (consumo, microcrédito) en una tabla con su tasa. Amortización **francesa y alemana**, elegida al crear el crédito.
3. **Desembolso** a la cuenta de ahorro del socio.
4. **Pagos** debitados de la cuenta de ahorro. Operaciones **idempotentes** con `transaccionId`; si falla una de las dos partes, se aplica una compensación (reverso).
5. **Autenticación** con un servicio propio (`servicio-auth`) que emite JWT firmados (RS256, claves publicadas en JWKS).
   Roles: **ASESOR** (operación diaria), **ADMIN** (todo lo del asesor, más usuarios, inactivar socios y cerrar cuentas)
   y **SISTEMA** (llamadas entre servicios). No hay rol de cajero. Quien solicita un crédito no puede aprobarlo.
6. **Un contenedor MySQL con dos esquemas**, para simplificar. En producción cada servicio tendría su propia base de datos.
7. **Java 21, Spring Boot 4 y Angular 22.**
8. **Spring Cloud Gateway** (:8080): enruta y centraliza el CORS. El frontend solo habla con el gateway.

Tests prioritarios: cálculo de amortización y reglas de aprobación.

## Cómo levantar

```bash
docker compose up -d --build
curl localhost:8080/actuator/health        # gateway
cd frontend && npx ng serve                # http://localhost:4200
```

En desarrollo, `ng serve` reenvía `/api`, `/swagger-ui` y `/v3` al gateway (`frontend/proxy.conf.json`):
el navegador ve un solo origen, sin CORS. Así lo necesitará la cookie de sesión de la Fase 8.

## Frontend: sistema de diseño

- **Tokens** (`src/styles/_tokens.scss`) en tres capas: primitivos (paleta petróleo y pizarra), semánticos
  (`--superficie`, `--texto-suave`, `--accion`, `--peligro`…) y de componente. Las pantallas solo usan los semánticos.
- **Tema claro y oscuro**: sigue al sistema operativo y se puede fijar desde la barra superior (se recuerda en `localStorage`).
  El contraste AA de cada par texto/fondo, en ambos temas, se comprueba con `python3 frontend/scripts/verificar-contraste.py`.
- **Componentes** en `src/app/ui/`: botón, campo (etiqueta, ayuda y error enlazados para lectores de pantalla), chip de estado,
  KPI, alerta, avisos (toasts), confirmación (diálogo del CDK), paginador, esqueleto de carga, estado vacío, avatar, icono.
  Los formularios usan Signal Forms. Los iconos vienen de `lucide` (solo entran al bundle los que se importan en `ui/iconos.ts`).
- **Catálogo** en http://localhost:4200/diseno (solo en desarrollo) con todos los componentes y la paleta.
- **Accesibilidad**: enlace para saltar al contenido, foco al `<main>` al navegar, `aria-current` en el menú,
  avisos en regiones `aria-live`, diálogos con título asociado y retorno del foco, `prefers-reduced-motion`.
- Tipografía Inter servida desde el propio bundle (`@fontsource-variable/inter`), sin CDN.

## Documentación de la API

Swagger UI unificado en http://localhost:8080/swagger-ui.html (selector socios / créditos).
Cada servicio expone además `/v3/api-docs` y `/swagger-ui.html` en su propio puerto.

## Errores

Todas las respuestas de error siguen RFC 9457 (`application/problem+json`): `title`, `detail`, `status`
y, en validaciones, `errores` por campo. Los errores inesperados devuelven 500 genérico (el detalle queda en el log).
Si un servicio no responde, el gateway devuelve **503** (no conecta) o **504** (tiempo agotado tras 5 s, configurable con
`GATEWAY_RESPONSE_TIMEOUT`: resultado incierto, reintentar con el mismo `transaccionId`).

## Tests

```bash
# Backend (requiere Docker: los tests de integración levantan MySQL con Testcontainers)
cd servicio-socios && ./mvnw test
cd servicio-creditos && ./mvnw test
cd gateway && ./mvnw test
# Frontend
cd frontend && npx ng test --watch=false
python3 frontend/scripts/verificar-contraste.py   # contraste WCAG AA de los tokens
```

## Consistencia entre servicios (saga)

Cada servicio tiene su propia base, así que no hay transacción distribuida. Cada paso es una transacción local
y los movimientos en cuentas son **idempotentes por `transaccionId`**: reintentar nunca cobra ni acredita dos veces.

**Desembolso** (`PATCH /api/creditos/{id}/desembolsar`)
1. Acreditar en la cuenta con el id fijo `CRED-{id}-DESEMBOLSO`.
2. Pasar el crédito a DESEMBOLSADO y generar las cuotas con la fecha real.

Si algo falla, el crédito sigue APROBADO y basta con reintentar.

**Pago de cuota** (`POST /api/creditos/{id}/pagos` con `transaccionId` del cliente)

| Paso | Si falla |
|---|---|
| 1. Registrar pago PENDIENTE (un pago en curso por crédito) | 409 si ya hay otro en curso |
| 2. Debitar la cuenta (`CRED-PAGO-{tx}`) | Saldo insuficiente → **FALLIDO**, no se movió dinero. Timeout/caída → sigue **PENDIENTE** (503) |
| 3. Confirmar: cuota PAGADA; si era la última, crédito CANCELADO | Error técnico → sigue PENDIENTE. Regla de negocio → **compensación**: reverso del débito, pago **REVERSADO** |

Un **reconciliador** programado (`ReconciliadorPagos`, cada 60 s) retoma los pagos PENDIENTES con más de 30 s
y los completa repitiendo los pasos 2 y 3. Es seguro porque el débito es idempotente (recuperación hacia adelante).

## Pendientes

Actualizados al cerrar la Fase 7; ordenados por prioridad. Entre paréntesis, la fase que lo resuelve.

### Funcionalidad
- **Autenticación** (decisión 5, Fases 8 y 10): hoy la API y el frontend son abiertos.
  Aprobar, rechazar y desembolsar deberían exigir un rol y quedar registrado quién lo hizo (Fase 9).
- **Reconciliador con varias instancias**: si se escala `servicio-creditos`, cada réplica ejecuta el reconciliador.
  Es seguro por la idempotencia, pero duplica trabajo; usar un bloqueo distribuido (ShedLock sobre MySQL).
- **Pagos PENDIENTES en el frontend** (Fase 11): se muestran, pero no hay una vista para que el asesor vea todos los pagos
  atascados ni para reintentarlos manualmente.
- **Pantalla de inicio** (Fase 11): la app abre en la lista de socios; falta un inicio con indicadores y la bandeja del asesor.
- **Tablas anchas en móvil**: movimientos, cuotas y créditos se desplazan en horizontal por debajo de 600 px.
  Funciona, pero en Fase 11 conviene mostrarlas como tarjetas apiladas en pantallas pequeñas.

### Calidad y operación
- **CI** (Fase 12): no hay pipeline. Falta un workflow que ejecute `mvn test` (necesita Docker por Testcontainers),
  `ng test`/`ng build` y el script de contraste en cada PR.
- **Tests del frontend** (Fase 12): hay tests de lógica y de los componentes base de `ui/` y el layout.
  Faltan tests de las pantallas, un e2e del flujo socio → cuenta → crédito → desembolso → pago y una auditoría con axe.
- **Trazabilidad**: propagar un id de correlación desde el gateway a los servicios y a los logs
  (Micrometer Tracing) para seguir una saga de punta a punta.
- **Java 21 local**: los tests requieren JDK 21; sin él, ejecutar Maven en el contenedor `maven:3.9-eclipse-temurin-21`.

### Antes de producción
- Credenciales de MySQL (`root/root`, `coop/coop`) en `docker-compose.yml`: moverlas a secretos.
- Una base de datos por servicio (decisión 6), no dos esquemas en el mismo servidor.
- Deshabilitar Swagger (`springdoc.api-docs.enabled=false`) o protegerlo detrás de la autenticación.
- `ALLOWED_ORIGINS` del gateway con el dominio real del frontend.
- Servir el frontend y la API bajo el mismo dominio con un proxy inverso (nginx o el propio gateway):
  el proxy de `ng serve` es solo de desarrollo y la cookie de sesión de la Fase 8 exige mismo origen.
