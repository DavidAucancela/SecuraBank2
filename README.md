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

## Decisiones tomadas

1. **Aprobación semiautomática**: el sistema evalúa las reglas y el asesor aprueba o rechaza.
   Reglas (valores en `application.yml`, no en código): antigüedad mínima (3 meses), encaje del 10 % del monto en ahorros, cuota ≤ X % de los ingresos declarados.
   Estados: `SOLICITADO → APROBADO | RECHAZADO`, `APROBADO → DESEMBOLSADO → CANCELADO`.
2. **Productos de crédito** (consumo, microcrédito) en una tabla con su tasa. Amortización **francesa y alemana**, elegida al crear el crédito.
3. **Desembolso** a la cuenta de ahorro del socio.
4. **Pagos** debitados de la cuenta de ahorro. Operaciones **idempotentes** con `transaccionId`; si falla una de las dos partes, se aplica una compensación (reverso).
5. **Autenticación** después del MVP: JWT con roles ASESOR y ADMIN, validado en el gateway.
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

## Documentación de la API

Swagger UI unificado en http://localhost:8080/swagger-ui.html (selector socios / créditos).
Cada servicio expone además `/v3/api-docs` y `/swagger-ui.html` en su propio puerto.

## Errores

Todas las respuestas de error siguen RFC 9457 (`application/problem+json`): `title`, `detail`, `status`
y, en validaciones, `errores` por campo. Los errores inesperados devuelven 500 genérico (el detalle queda en el log).
Si un servicio no responde, el gateway devuelve **503** (no conecta) o **504** (tiempo agotado: resultado incierto,
reintentar con el mismo `transaccionId`).

## Tests

```bash
# Backend (requiere Docker: los tests de integración levantan MySQL con Testcontainers)
cd servicio-socios && ./mvnw test
cd servicio-creditos && ./mvnw test
cd gateway && ./mvnw test
# Frontend
cd frontend && npx ng test --watch=false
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

Detectados al cerrar la Fase 6; ordenados por prioridad.

### Defectos conocidos
- **Intervalo del reconciliador no configurable**: `ReconciliadorPagos` lee `servicios.reconciliacion.intervalo-ms`,
  pero `application.yml` lo define como `creditos.reconciliacion.intervalo-ms`. La variable
  `RECONCILIACION_INTERVALO_MS` se ignora y siempre corre cada 60 s. Unificar el nombre de la propiedad.
- **El gateway no tiene timeout de respuesta**: sin `spring.cloud.gateway.server.webflux.httpclient.response-timeout`
  una petición lenta queda colgada y el 504 de `ErrorServicioHandler` nunca se produce. Configurarlo
  (p. ej. 5 s, mayor que el timeout de 3 s entre créditos y socios).

### Funcionalidad
- **Autenticación** (decisión 5): JWT con roles ASESOR y ADMIN validado en el gateway; hoy la API es abierta.
  Aprobar, rechazar y desembolsar deberían exigir ASESOR, y quedar registrado quién lo hizo.
- **Reconciliador con varias instancias**: si se escala `servicio-creditos`, cada réplica ejecuta el reconciliador.
  Es seguro por la idempotencia, pero duplica trabajo; usar un bloqueo distribuido (ShedLock sobre MySQL).
- **Pagos PENDIENTES en el frontend**: se muestran, pero no hay una vista para que el asesor vea todos los pagos
  atascados ni para reintentarlos manualmente.

### Calidad y operación
- **CI**: no hay pipeline. Falta un workflow que ejecute `mvn test` (necesita Docker por Testcontainers)
  y `ng test`/`ng build` en cada PR.
- **Tests del frontend**: solo hay tests de lógica (`Transaccion`, cédula). Faltan tests de componentes y un e2e
  del flujo socio → cuenta → crédito → desembolso → pago.
- **Trazabilidad**: propagar un id de correlación desde el gateway a los servicios y a los logs
  (Micrometer Tracing) para seguir una saga de punta a punta.
- **Configuración del frontend**: la URL del gateway (`http://localhost:8080/api`) está fija en `core/api.ts`;
  moverla a `environment` o servirla con un proxy.
- **Java 21 local**: los tests requieren JDK 21; sin él, ejecutar Maven en el contenedor `maven:3.9-eclipse-temurin-21`.

### Antes de producción
- Credenciales de MySQL (`root/root`, `coop/coop`) en `docker-compose.yml`: moverlas a secretos.
- Una base de datos por servicio (decisión 6), no dos esquemas en el mismo servidor.
- Deshabilitar Swagger (`springdoc.api-docs.enabled=false`) o protegerlo detrás de la autenticación.
- `ALLOWED_ORIGINS` del gateway con el dominio real del frontend.
