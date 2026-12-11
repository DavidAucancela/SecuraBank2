# SecuraBank2 — Mini Core Cooperativo

## Arquitectura

```
                    ┌──────────────────────┐
                    │  frontend (Angular)  │  :4200
                    └──────────┬───────────┘
                               │ HTTP/REST + JWT
                    ┌──────────▼───────────┐
                    │  gateway  :8080      │  valida el JWT, límite de ingresos por IP
                    └──┬────────┬───────┬──┘
           ┌───────────┘        │       └────────────┐
           ▼                    ▼                    ▼
┌────────────────────┐ ┌────────────────────┐ ┌────────────────────┐
│  servicio-auth     │ │  servicio-socios   │ │  servicio-creditos │
│  :8083 (JWT, JWKS) │ │  :8081             │◄│  :8082             │
└─────────┬──────────┘ └─────────┬──────────┘ └─────────┬──────────┘
          ▼                      ▼   token SISTEMA      ▼
     MySQL: auth_db        MySQL: socios_db       MySQL: creditos_db
```

- Cada microservicio tiene **su propia base de datos** (no comparten tablas).
- Créditos consulta a Socios por REST (validar socio activo, saldo de ahorro, desembolso) con un token de sistema.
- Solo el gateway se publica en el host; los servicios validan además cada token por su cuenta.
- Todo se levanta con `docker compose up`.

## Estructura

```
SecuraBank2/
├── servicio-auth/        # Usuarios, sesiones y emisión de JWT
├── servicio-socios/      # Java 21 + Spring Boot 4 + MySQL
├── servicio-creditos/    # Java 21 + Spring Boot 4 + MySQL
├── gateway/              # Spring Cloud Gateway :8080
├── frontend/             # Angular 22
├── docker/mysql/         # esquemas y usuarios de MySQL (idempotente)
├── .env.example          # secretos de desarrollo: copiar a .env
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
9. **Fase 8 – Autenticación (backend) ✅**: `servicio-auth` con JWT RS256 y JWKS, sesiones renovables con rotación, bloqueo por intentos, roles y permisos por endpoint en el gateway y los servicios, token de sistema entre servicios.
10. **Fase 9 – Autenticación (frontend) ✅**: ingreso, cambio de contraseña con medidor, renovación transparente de la sesión, cierre por inactividad, guardas por rol, administración de usuarios y bitácora de accesos.
11. **Fase 10 – Auditoría y cuatro ojos ✅**: quién creó, aprobó y desembolsó cada crédito; quien solicita no aprueba; endpoints de resumen.
    **Modo invitado ✅** (solo lectura con datos de prueba) y **despliegue en Railway ✅** con consumo bajo: ver más abajo.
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
6. **Un contenedor MySQL con un esquema por servicio**, para simplificar. En producción cada servicio tendría su propia base de datos.
7. **Java 21, Spring Boot 4 y Angular 22.**
8. **Spring Cloud Gateway** (:8080): enruta, centraliza el CORS y exige un JWT válido en `/api`. El frontend solo habla con el gateway.

Tests prioritarios: cálculo de amortización y reglas de aprobación.

## Cómo levantar

```bash
cp .env.example .env                       # una vez: secretos de desarrollo (no se versiona)
docker compose up -d --build
curl localhost:8080/actuator/health        # gateway
cd frontend && npx ng serve                # http://localhost:4200
```

En desarrollo, `ng serve` reenvía `/api`, `/swagger-ui` y `/v3` al gateway (`frontend/proxy.conf.json`):
el navegador ve un solo origen, sin CORS, y la cookie de sesión funciona.

Primer ingreso en http://localhost:4200: usuario `admin` con la contraseña `ADMIN_CONTRASENA_INICIAL` de `.env`.
Es temporal: el sistema exige cambiarla antes de dejar hacer cualquier otra cosa. Después, desde
*Administración › Usuarios* se crean los asesores; cada uno recibe una contraseña temporal que se muestra una sola vez.

## Despliegue en Railway (consumo bajo)

Cinco servicios en un proyecto de Railway: **MySQL** (con volumen), `servicio-auth`, `servicio-socios`, `servicio-creditos` y el
**gateway, que además sirve el frontend** (un servicio menos que pagar). Solo el gateway tiene dominio público; los demás hablan por
la red privada (`*.railway.internal`). Todo está en `railway/` y se reproduce con el CLI (`railway login` antes):

**El demo vive apagado** (es un proyecto de portfolio): encendido consume ≈1,4 GB de RAM, del orden de 0,02 USD por hora, unos
14 USD al mes si se deja corriendo. Se enciende solo para mostrarlo:

```bash
bash railway/encender.sh   # reconstruye y sube los cinco servicios (4–5 min), espera al gateway; los datos siguen en el volumen
bash railway/apagar.sh     # quita los despliegues: no se cobra CPU ni memoria; quedan volumen, variables, secretos y dominio
```

```bash
bash railway/desplegar.sh              # primera vez: proyecto, servicios, volumen, variables y subida de los cinco
bash railway/desplegar.sh solo-subir gateway     # redespliegue de uno o varios servicios
python3 railway/sembrar_demo.py https://<dominio>   # datos de prueba (idempotente)
```

- **Secretos**: `railway/generar-secretos.sh` los crea en `railway/.secretos` y `railway/.clave-jwt.pem` (ignorados por git y por
  la subida; modo 600) y el script los pasa por entrada estándar, sin mostrarlos. Incluyen la clave RSA fija de los tokens
  (`AUTH_CLAVE_PRIVADA`), así que un reinicio no cierra las sesiones. Las contraseñas del administrador y de las cuentas demo
  quedan en `railway/.demo-usuarios.<destino>` (un archivo por destino).
- **Datos de prueba**: `AUTH_INVITADO=true` activa el botón de invitado y `REGLA_ANTIGUEDAD_MESES=0` deja aprobar socios recién
  creados. El sembrador crea 8 socios con cuenta, 3 créditos desembolsados (con pagos), 1 aprobado, 2 por aprobar (uno de
  ellos solicitado por el supervisor demo, para ver el «cuatro ojos») y 1 rechazado, con dos asesores demo.
  **No active el invitado ni siembre en un entorno con datos reales.**
- **Bajo consumo**: imágenes `jre-alpine`, GC serial, hilos y pool de conexiones pequeños, heap de 96 MB (72 MB el gateway) y
  `performance_schema` apagado en MySQL (139 MB en lugar de ~500 MB). Medido con el flujo completo: ~1,4 GB de RAM entre los cinco
  servicios en Railway, casi todo metadatos de clases de Spring Boot (un JVM por servicio); bajarlo más exige fusionar servicios.
  Con tarifas de lista, 1,4 GB las 24 h son del orden de 14 USD al mes (en la primera jornada se midieron ≈0,35 USD), por eso
  el demo se apaga con `apagar.sh`. *Settings › Serverless* (reposo sin tráfico) se descartó: cada visita despertaría cuatro JVM
  y tardaría ~40 s. Reducir más exigiría fusionar los servicios en un solo proceso (≈600 MB), a costa de la separación en
  microservicios. Railway permite además fijar un límite de gasto: `railway usage limit set`.
- **IP real detrás del proxy**: Railway antepone dos saltos, así que `GATEWAY_SALTOS_PROXY=2`; sin eso el límite de ingresos sería
  uno solo para todos los visitantes y la bitácora registraría la IP de Railway (pasó en la primera prueba). Se verificó que lo
  que escriba el cliente en `X-Forwarded-For` se ignora.
- **Imagen del gateway** (`railway/gateway-web.Dockerfile`): compila el frontend con Node, lo copia a `static/` del gateway y
  `FallbackSpa` devuelve `index.html` en las rutas de la aplicación (`/socios/3`), de modo que API y frontend comparten origen y la
  cookie de sesión (`SameSite=Strict`, `Secure`) funciona sin CORS.
- **MySQL**: `railway/mysql/` crea los tres esquemas y sus usuarios con contraseñas de variables de entorno, solo la primera vez
  (volumen vacío). Es un solo servidor con tres esquemas (ver «Antes de producción»).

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

## Autenticación y permisos

**Ingreso.** `POST /api/auth/login` devuelve un **token de acceso** (JWT firmado RS256, 10 min) en el cuerpo y deja
el **token de renovación** en una cookie `httpOnly; Secure; SameSite=Strict; Path=/api/auth`, que JavaScript no puede leer.
El frontend guarda el de acceso solo en memoria y lo envía como `Authorization: Bearer`.

| Endpoint | Para qué |
|---|---|
| `POST /api/auth/login` | Ingresar. 401 genérico si el usuario no existe o la contraseña falla; 423 con `minutos` si está bloqueado |
| `POST /api/auth/refresh` | Nuevo token de acceso. Rota la cookie; exige `X-Requested-With` |
| `POST /api/auth/logout` | Cierra la sesión (revoca la cookie); exige `X-Requested-With` |
| `GET /api/auth/yo` | Usuario actual |
| `PUT /api/auth/contrasena` | Cambiar la contraseña; cierra las demás sesiones y devuelve una nueva. Equivocarse en la actual cuenta como intento fallido |
| `GET /api/auth/politica-contrasena` | Parámetros de la política (mínimo, caracteres distintos, palabras previsibles) para avisar al escribir |
| `GET /api/auth/sesiones` | Sesiones abiertas del usuario en todos sus equipos (la actual, marcada) |
| `DELETE /api/auth/sesiones/{id}` · `DELETE /api/auth/sesiones` | Cerrar una sesión de otro equipo · cerrar todas menos la actual |
| `/api/usuarios`, `/api/accesos` | Administración de usuarios y bitácora de accesos (solo ADMIN) |

**Sesión.** Dura como máximo 8 h (un turno); renovar no la extiende. Cada renovación entrega una cookie nueva y la
anterior queda usada: si alguien presenta una ya usada (pasados 15 s de margen para pestañas simultáneas), se asume
robo y se cierra toda la sesión. Cambiar la contraseña, restablecerla o inactivar al usuario cierra sus sesiones.
El token de acceso lleva la sesión en el claim `sid`, para distinguir «este equipo» en la lista de sesiones abiertas.
Cada noche se borran los tokens de sesiones vencidas hace más de una semana (`auth.limpieza-cron`).

**Contraseñas.** Argon2id. Mínimo 12 caracteres, sin el nombre de usuario ni palabras previsibles, sin caducidad
periódica (NIST SP 800-63B). Las que asigna un administrador son temporales: con ellas el token no lleva roles y
solo sirve para cambiarla. Tras 5 fallos seguidos (al ingresar o al escribir mal la contraseña actual en un cambio)
la cuenta se bloquea 15 minutos y se cierran sus sesiones (un ADMIN puede desbloquearla);
el gateway además limita a 10 intentos de ingreso por minuto por IP (429).

**Roles y permisos.** Cada servicio valida el token (firma por JWKS, emisor, audiencia, vigencia) y aplica `@PreAuthorize`:

| Operación | ASESOR | ADMIN | SISTEMA |
|---|:-:|:-:|:-:|
| Consultar socios, cuentas, movimientos, créditos, productos | ✓ | ✓ | ✓ |
| Registrar y editar socios, abrir cuentas, depósitos y retiros | ✓ | ✓ | |
| Simular, solicitar, aprobar, rechazar, desembolsar, cobrar cuotas | ✓ | ✓ | |
| Inactivar o reactivar socios, cerrar cuentas | | ✓ | |
| Usuarios, desbloqueos, bitácora de accesos | | ✓ | |
| Movimientos de desembolso y pago de crédito, reversos | | | ✓ |

**Entre servicios.** Créditos pide a `servicio-auth` un token con rol SISTEMA (client credentials, `POST /oauth2/token`
con HTTP Basic) y lo reutiliza hasta que está por vencer. Socios solo acepta desembolsos, pagos y reversos con ese rol,
así que un asesor no puede saltarse la saga registrándolos a mano. El JWKS y `/oauth2/token` no pasan por el gateway.

Con la sesión del frontend o con un token en Swagger, el usuario se identifica en cada servicio por el claim `sub`
(es lo que la Fase 10 guarda como autor de cada operación, ver abajo).

### Modo invitado (solo lectura)
Un botón «Entrar como invitado» en el ingreso permite recorrer el sistema con los datos de prueba, sin credenciales.
- **Apagado por defecto** (`AUTH_INVITADO=false`). Con `AUTH_INVITADO=true`, `servicio-auth` crea el usuario `invitado`
  con el rol `INVITADO` y una contraseña aleatoria que nadie conoce: no se puede ingresar escribiendo credenciales, solo
  con el botón (`POST /api/auth/invitado`; `GET` informa al frontend si debe mostrarlo). El nombre queda reservado: si ya
  existía otro usuario `invitado`, se le quitan los demás roles.
- **Qué puede**: consultar socios, cuentas, movimientos y créditos, y simular o evaluar una solicitud (calculan sin guardar).
  **Qué no**: registrar o modificar nada, administrar usuarios, ver la bitácora ni cambiar contraseña (403 o 422).
  Las pantallas ocultan las acciones y un banner avisa del modo.
- **Sesión corta**: 30 min (`AUTH_INVITADO_TTL`), y la renovación no la extiende. Comparte con el ingreso el límite por IP del
  gateway, y cada entrada queda en la bitácora como `INGRESO_INVITADO`.
- **Riesgo**: el invitado ve cédulas, correos e ingresos de todos los socios. Úselo solo donde haya datos de prueba.

### Auditoría y «cuatro ojos» (Fase 10)
- **Quién hizo qué**, guardado en la base (migraciones `V3__auditoria_quien_hizo_que.sql`, `NULL` en lo anterior: no se
  inventa un autor): en créditos, `solicitadoPor`, `resueltoPor` (aprobó o rechazó), `desembolsadoPor` y, en cada pago,
  `registradoPor`; en socios, `creadoPor` y `modificadoPor` (socio), `abiertaPor` (cuenta) y `registradoPor` (movimiento).
  El detalle del crédito muestra el autor de cada paso del recorrido.
- **Quien solicita no aprueba**: aprobar un crédito que uno mismo solicitó responde 422, también a un ADMIN (el botón se
  deshabilita con la explicación). Rechazarlo sí, equivale a retirar la solicitud. Los créditos anteriores a la auditoría
  no tienen solicitante y no se restringen.
- **Los movimientos quedan a nombre de la persona**, no del servicio: al desembolsar o cobrar, `servicio-creditos` envía
  `X-Actor` con el usuario y socios solo lo acepta de un token con rol SISTEMA (un asesor no puede hacerse pasar por
  otro). Sin cabecera, p. ej. el reconciliador, el autor es el propio servicio.
- **Endpoints nuevos** (créditos): `POST /api/creditos/evaluacion` evalúa las reglas sin guardar nada (la solicitud lo usa
  para avisar antes de registrar) y `GET /api/creditos/resumen` entrega créditos por estado, cartera vigente, monto por
  decidir y pagos pendientes (los usa el inicio de la Fase 11).

**En el frontend** (`src/app/auth/`):
- El token de acceso vive **solo en memoria** (nunca en `localStorage`, donde un script inyectado podría leerlo).
  Al recargar la página, la sesión se recupera con la cookie de renovación antes de la primera navegación.
- El interceptor agrega `Authorization: Bearer` y `X-Requested-With` a cada llamada a `/api`. Ante un **401** renueva
  la sesión **una sola vez** aunque fallen varias peticiones a la vez (con rotación, dos renovaciones en paralelo
  parecerían un robo) y repite las peticiones; si la sesión ya no es válida, vuelve al ingreso recordando la página.
  El token se renueva solo un minuto antes de vencer, así que el 401 es la excepción. Si el token cambió mientras
  viajaba la petición, la repite con el nuevo sin volver a renovar.
- **Varias pestañas** comparten la cookie, así que se coordinan: renuevan de a una (Web Locks) y la que renueva pasa
  el token a las demás (`BroadcastChannel`); ingresar o salir en una se refleja en todas, y la actividad en cualquiera
  cuenta para la inactividad de todas.
- **Guardas**: sin sesión, al ingreso con `?volver=` (solo rutas internas, para no servir de redirección abierta);
  con contraseña temporal, solo la pantalla de cambio; las rutas de administración usan `canMatch` por rol, así que
  un asesor ni siquiera descarga su código y ve una página 403. Los botones de acciones de ADMIN se ocultan al asesor,
  pero quien decide es siempre el servidor.
- **Ingreso**: mensajes distintos para credenciales incorrectas, cuenta bloqueada (minutos restantes), demasiados
  intentos desde la red (cuenta regresiva de `Retry-After`) y servidor caído; aviso de Bloq Mayús.
- **Cambio de contraseña**: las reglas se leen del servidor (`/api/auth/politica-contrasena`) y se evalúan al escribir,
  con medidor de fuerza. Si se equivoca la actual, avisa cuántos intentos quedan; al bloquearse la cuenta, cierra la sesión.
- **Sesiones abiertas** (menú del usuario): los equipos con la sesión iniciada, con «este equipo» marcado; se puede
  cerrar uno o todos los demás.
- **Inactividad**: tras 14 min sin teclado ni clics aparece un aviso con cuenta regresiva de 60 s (WCAG 2.2.1);
  sin respuesta, la sesión se cierra.
- **Administración** (solo ADMIN): usuarios (crear, editar rol, restablecer contraseña, desbloquear, inactivar) y
  bitácora de accesos con filtros por usuario y tipo de evento.

## Documentación de la API

Swagger UI unificado en http://localhost:8080/swagger-ui.html (selector auth / socios / créditos).
Para probar: `POST /api/auth/login` desde la sección auth y pegar el `accessToken` en **Authorize**.
El gateway solo reenvía `/docs/<servicio>/v3/api-docs`; los puertos de los servicios no se publican en el host.

## Errores

Todas las respuestas de error siguen RFC 9457 (`application/problem+json`): `title`, `detail`, `status`
y, en validaciones, `errores` por campo. Los errores inesperados devuelven 500 genérico (el detalle queda en el log).
Si un servicio no responde, el gateway devuelve **503** (no conecta) o **504** (tiempo agotado tras 5 s, configurable con
`GATEWAY_RESPONSE_TIMEOUT`: resultado incierto, reintentar con el mismo `transaccionId`).
Seguridad: **401** sin token o con uno inválido (`WWW-Authenticate: Bearer`), **403** sin permiso para la operación,
**423** cuenta bloqueada, **429** demasiados ingresos desde la misma IP (`Retry-After`).

## Tests

```bash
# Backend (requiere Docker: los tests de integración levantan MySQL con Testcontainers)
cd servicio-auth && ./mvnw test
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

Actualizados al cerrar la Fase 9; ordenados por prioridad. Entre paréntesis, la fase que lo resuelve.

### Funcionalidad
- **Bitácora de cambios por entidad**: la autoría guarda solo el último autor de cada paso. Si hace falta el historial
  completo de cambios (qué valor cambió, quién y cuándo), añadir Hibernate Envers o una tabla de eventos.
- **Aprobación por monto**: la regla de cuatro ojos es la misma para cualquier monto; en producción suele exigirse un
  rol superior (o dos aprobadores) por encima de un umbral.
- **Reconciliador con varias instancias**: si se escala `servicio-creditos`, cada réplica ejecuta el reconciliador.
  Es seguro por la idempotencia, pero duplica trabajo; usar un bloqueo distribuido (ShedLock sobre MySQL).
- **Pagos PENDIENTES en el frontend** (Fase 11): se muestran, pero no hay una vista para que el asesor vea todos los pagos
  atascados ni para reintentarlos manualmente.
- **Pantalla de inicio** (Fase 11): la app abre en la lista de socios; falta un inicio con indicadores y la bandeja del asesor.
- **Tablas anchas en móvil** (Fase 11): movimientos, cuotas y créditos se desplazan en horizontal por debajo de 600 px.
- **Segundo factor para ADMIN**: TOTP (RFC 6238) en el ingreso de administradores.
- **Sesiones de otros usuarios**: un ADMIN puede cerrar todas las sesiones de alguien (inactivándolo o restableciendo
  su contraseña), pero no ver ni cerrar una sesión concreta de otra persona.

### Seguridad y operación
- **Revocación inmediata**: un token de acceso sigue valiendo hasta 10 min después de cerrar sesión o inactivar
  al usuario (los servicios no consultan a `servicio-auth`). Si hiciera falta, lista de `jti` revocados o vigencia menor.
- **Rotación de la clave de firma**: hoy hay una sola clave. Para rotar sin cortar sesiones, publicar dos en el JWKS
  (la nueva firma, la anterior solo valida) durante al menos 10 min.
- **Límite de ingresos por IP en memoria**: con varias instancias del gateway cada una cuenta aparte (usar Redis con
  `RequestRateLimiter`). Detrás de un proxy (Railway) la conexión es la del proxy: `GATEWAY_SALTOS_PROXY=1` hace que el
  gateway tome la IP real de `X-Forwarded-For` (la que agregó el proxy) para el límite y la bitácora. Con otra cantidad de
  proxies en cadena hay que ajustar ese número; en conexión directa debe quedar en 0 (la cabecera sería falsificable).
- **Retención de la bitácora**: `evento_acceso` crece sin límite (los tokens vencidos ya se borran cada noche).
  Definir cuánto tiempo se conserva y archivar lo anterior; con varias instancias, la limpieza nocturna corre en
  todas (es idempotente).
- **Contraseñas filtradas**: comparar contra una lista de contraseñas comprometidas (p. ej. Pwned Passwords con k-anonimato).
- **Lógica de la política en dos lugares**: los parámetros vienen del servidor, pero la forma de evaluarlos está en
  `PoliticaContrasena.java` y en `politica-contrasena.ts`; una regla nueva hay que agregarla en los dos.
- **CI** (Fase 12): no hay pipeline. Falta un workflow que ejecute `mvn test` (necesita Docker por Testcontainers),
  `ng test`/`ng build` y el script de contraste en cada PR.
- **Tests del frontend** (Fase 12): hay tests de lógica, de los componentes base de `ui/`, del layout y de la
  autenticación (sesión, pestañas, interceptor, guardas, inactividad, cambio de contraseña, sesiones abiertas).
  Faltan tests del resto de las pantallas, un e2e del flujo socio → cuenta → crédito → desembolso → pago y una auditoría con axe.
- **Trazabilidad**: propagar un id de correlación desde el gateway a los servicios y a los logs
  (Micrometer Tracing) para seguir una saga de punta a punta.
- **Java 21 local**: los tests requieren JDK 21; sin él, ejecutar Maven en el contenedor `maven:3.9-eclipse-temurin-21`.

### Antes de producción
- Secretos de `.env` y credenciales de MySQL (`root/root`, `coop/coop`, `auth/auth`) en un gestor de secretos.
- **Clave de firma fija** (`AUTH_CLAVE_PRIVADA`); sin ella se genera una al arrancar y cada reinicio invalida los tokens de acceso
  (el despliegue en Railway ya la fija).
- **HTTPS** de punta a punta: la cookie de sesión es `Secure` (en desarrollo funciona porque `localhost` cuenta como seguro; en
  Railway lo da el dominio público). Entre servicios, la red privada de Railway va sin TLS.
- No publicar el puerto 3306 de MySQL.
- Una base de datos por servicio (decisión 6), no varios esquemas en el mismo servidor; y un usuario de MySQL por servicio
  (hoy socios y créditos comparten `coop`).
- Deshabilitar Swagger (`springdoc.api-docs.enabled=false`) o dejarlo solo en la red interna.
- `ALLOWED_ORIGINS` del gateway con el dominio real del frontend.
- Servir el frontend y la API bajo el mismo dominio: resuelto en el despliegue, donde el gateway sirve el frontend; el proxy de
  `ng serve` es solo de desarrollo.
