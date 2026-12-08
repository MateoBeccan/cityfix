# CityFix · Entorno de demostración

## Estrategia de aislamiento

El perfil `demo` usa una base PostgreSQL dedicada, aprovisionada con un nombre y una marca explícitos. Se valida su destino antes de ejecutar Flyway. Las tablas de práctica se agrupan en un esquema propio con claves y referencias compuestas por sesión. Los catálogos de estados, textos y ubicaciones son sintéticos y de solo lectura. La disponibilidad de categorías pertenece a cada sesión. El feed público de la demo proviene de una muestra fija.

Spring Security delimita las rutas y la audiencia de JWT de práctica. La perspectiva vigente se resuelve en PostgreSQL y sus capacidades se evalúan dentro de la transacción de cada operación. Una fila por sesión coordina revocaciones, escrituras y cuotas. Una fila de admisión coordina el cupo global. Esta estructura permite usar un solo pool pequeño, limita el volumen por sesión y permite purgar por lotes sin crear bases, pools ni esquemas por visitante.

## Persistencia y aislamiento

| Datos | Ámbito | Restricción |
| --- | --- | --- |
| Sesiones y actor activo | Sesión | UUID aleatorio, creación, vencimiento, cierre, perspectiva, generación JWT y contadores acumulados. El estado se deriva como activo, vencido o cerrado. |
| Identidades ficticias | Sesión | Cuatro filas por escenario. Las identidades de práctica carecen de credenciales y sus nombres y perfiles son plantillas fijas. |
| Categorías de práctica | Sesión | Seis categorías por sesión. Administración puede pausar o activar el uso en altas y ediciones. La pausa conserva los reclamos existentes. |
| Reclamos, comentarios, reacciones, historial y notificaciones | Sesión | Claves o referencias compuestas por `session_id`. La reacción es única por actor y reclamo. Los borrados descartan las dependencias del mismo ámbito por cascada. |
| Estados, plantillas, comentarios, observaciones y ubicaciones elegibles | Global de solo lectura | Listas cerradas de la aplicación con restricciones SQL de valores persistidos. El escenario cubre luminaria, bache, residuos, vereda, plaza y señalización. |
| Comunidad pública del perfil demo | Global de solo lectura | Proyección de la muestra fija del servidor. No contiene identificadores de reclamos de práctica ni consulta sus tablas. |

La migración [V4](src/main/resources/db/demo/V4__create_demo_sandbox.sql) crea las tablas, índices y restricciones en `cityfix_demo`. El perfil demo carga V1–V4 y el convencional carga V1–V3. Las operaciones de práctica usan JDBC con transacciones de Spring y las convencionales conservan Hibernate con `ddl-auto=validate`. Los UPDATE y DELETE de un reclamo de práctica exigen su versión. El cambio de estado comprueba la versión, actualiza el reclamo, agrega historial y notifica a su titular en una transacción. Repetir el mismo estado con la versión vigente no genera una transición.

La marca de base se comprueba antes de migrar y se vuelve a verificar sobre la conexión usada por la aplicación. Se exige el prefijo `cityfix_demo_`, el comentario exacto `CityFix demo sandbox only` y tablas convencionales de usuarios y reclamos vacías cuando existen. Usá una base y credenciales destinadas explícitamente a la demo. El esquema de práctica se consulta con nombres calificados. Las restricciones compuestas complementan los predicados de sesión de JDBC. El rol PostgreSQL de la aplicación es de confianza y puede administrar los datos a los que se le concedieron permisos.

## Ciclo de vida

1. La creación recibe solamente una perspectiva. PostgreSQL serializa la admisión, cuenta las sesiones activas y deja creado el escenario completo o revierte toda la operación.
2. El JWT de práctica tiene emisor `cityfix-demo`, audiencia `cityfix-demo-api` y una clave de entorno propia. Su sujeto identifica la sesión y `jti` identifica su generación. Spring Security solo asigna `DEMO_SESSION`. La ruta obtiene la perspectiva de la fila bloqueada y verifica el vencimiento del JWT y de la sesión con el reloj de PostgreSQL.
3. Cambiar de perspectiva mantiene los datos y rota el JWT. El cliente renueva el JWT antes de su vencimiento con el mismo Bearer aún vigente. La renovación y el reinicio también rotan la generación. El vencimiento máximo de la sesión sigue siendo el original. El cliente conserva el token en memoria y el servidor entrega las respuestas con `Cache-Control: no-store`.
4. Reiniciar vuelve a crear el escenario en una única transacción. Conserva perspectiva, tiempo restante y cuotas acumuladas. Finalizar marca el cierre en la base y revoca el acceso de inmediato. Cerrar la pestaña o recargar pierde el token en memoria. PostgreSQL conserva el escenario anterior hasta que venza o se limpie.
5. La limpieza se ejecuta al arrancar, periódicamente y antes de admitir nuevas sesiones. Cada ejecución purga hasta 20 filas cerradas o vencidas con `FOR UPDATE SKIP LOCKED` y PostgreSQL elimina sus dependencias. Un apagado demora la purga física. La autorización aplica el vencimiento aunque el proceso de limpieza esté detenido.

## Permisos de demostración

| Operación | Anónimo | Ciudadano | Operador | Administrador |
| --- | --- | --- | --- | --- |
| Consultar configuración y comunidad, iniciar sesión si está habilitado | Sí | Sí | Sí | Sí |
| Consultar feed y detalle dentro de la sesión | — | Sí | Sí | Sí |
| Consultar historial | — | Reclamos propios | Sí | Sí |
| Crear o editar reclamos | — | Altas y edición de propios | — | — |
| Agregar comentario predefinido o reaccionar | — | Sí | — | — |
| Consultar y marcar notificaciones | — | Propias | — | — |
| Filtrar, cambiar estado y registrar observación | — | Filtros | Sí | Filtros |
| Consultar métricas | — | — | Sí | Sí |
| Consultar usuarios ficticios y estados | — | — | Estados aplicables | Sí |
| Activar o pausar categorías y eliminar reclamos de práctica | — | — | — | Sí |
| Cambiar perspectiva, renovar, reiniciar o finalizar | — | Sí | Sí | Sí |
| Acceder a rutas convencionales, gestionar identidades o roles globales | — | — | — | — |

Los usuarios ficticios y los estados se consultan desde Administración. Las escrituras admiten solo identificadores de opciones cerradas y no reciben direcciones, correos, texto libre, enlaces ni imágenes. La interfaz reutiliza el logo local, el resumen de reclamos, los filtros rápidos, las métricas, el diálogo y los estilos de CityFix.

## Configuración y cuotas

| Variable | Valor inicial o uso |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `demo` en local, `prod,demo` para exigir la política de orígenes HTTPS de producción. Sin `demo`, se habilita el modo convencional. |
| `CITYFIX_DEMO_ENABLED` | `false` por defecto. Con perfil demo se exige `true` para arrancar. |
| `CITYFIX_DEMO_CREATION_ENABLED` | `true`. Con `false`, la admisión responde 503 y las sesiones vigentes y la comunidad siguen disponibles. El cambio se aplica al reiniciar el servicio. |
| `CITYFIX_DEMO_DATABASE_URL`, `CITYFIX_DEMO_DATABASE_USERNAME`, `CITYFIX_DEMO_DATABASE_PASSWORD` | Conexión independiente a la base PostgreSQL marcada. |
| `CITYFIX_DEMO_JWT_SECRET` | Clave aleatoria exclusiva, de al menos 32 bytes. |
| `CITYFIX_DEMO_SESSION_TTL` / `CITYFIX_DEMO_TOKEN_TTL` | `30m` / `10m`. El JWT nunca se extiende más allá de la sesión. |
| `CITYFIX_DEMO_MAX_ACTIVE_SESSIONS` | `5` concurrentes. Cada sesión comienza con seis reclamos. |
| `CITYFIX_DEMO_MAX_CLAIMS` / `CITYFIX_DEMO_MAX_MUTATIONS` | `10` altas y `60` mutaciones por sesión. El cupo de mutaciones incluye altas, ediciones, comentarios, reacciones, transiciones, lecturas marcadas, borrados y cambios de catálogo. El escenario inicial no consume cupo. |
| `CITYFIX_DEMO_MAX_SWITCHES` / `CITYFIX_DEMO_MAX_RESETS` | `30` cambios de perspectiva y `3` reinicios por sesión. |
| `CITYFIX_DEMO_CLEANUP_INTERVAL` | `60s` entre ejecuciones. |
| `CITYFIX_CORS_ALLOWED_ORIGINS` | Lista explícita separada por comas. Local acepta por defecto `http://localhost:5173`. Prod exige HTTPS. |
| `VITE_API_BASE_URL` | URL del backend. En local, el frontend usa `http://localhost:8080` por defecto. |
| `CITYFIX_TEST_DATABASE_*`, `CITYFIX_TEST_JWT_SECRET`, `CITYFIX_DEMO_TEST_DATABASE_*`, `CITYFIX_DEMO_TEST_JWT_SECRET` | Variables de prueba. Se necesitan dos bases dedicadas y dos claves. Solo la base de pruebas demo lleva la marca. |

El filtro HTTP limita a 20 altas por minuto y dirección remota, 100 solicitudes generales por minuto y dirección remota, y 16 KiB de JSON por solicitud. La admisión o las cuotas agotadas devuelven 429 con `Retry-After` en segundos. La API devuelve 401 para bearer inválido o sesión inactiva, 403 por perspectiva incompatible, 404 por recurso fuera del ámbito visible y 409 para una versión obsoleta. El pool de demo tiene un máximo inicial de 4 conexiones con mínimo de 0 y espera de 5 s. Tomcat usa 16 hilos máximos y 2 de reserva. Son valores iniciales pendientes de medir en staging.

## Contrato y archivos

El [contrato OpenAPI estático](CITYFIX_OPENAPI.json) describe 51 operaciones convencionales y 18 operaciones de demo, con esquemas Bearer distintos. La tabla agrupa las rutas de práctica bajo `/api/demo`.

| Recurso | Operaciones |
| --- | --- |
| Configuración, comunidad y admisión | `GET /config`, `GET /community`, `POST /sessions` |
| Ciclo de vida | `PUT /session/perspective`, `POST /session/refresh`, `POST /session/reset`, `DELETE /session` |
| Datos del escenario | `GET /workspace`, `GET /claims`, `GET /claims/{id}` |
| Reclamos | `POST /claims`, `PUT /claims/{id}`, `DELETE /claims/{id}`, `PUT /claims/{id}/status` |
| Participación | `POST /claims/{id}/comments`, `PUT /claims/{id}/reaction`, `PUT /notifications/{id}/read` |
| Catálogo de práctica | `PUT /categories/{id}` |

- Backend en [demo](src/main/java/com/backend/cityfix/demo), con integración en [SecurityConfig](src/main/java/com/backend/cityfix/security/SecurityConfig.java), los beans de autenticación convencional, [ApiError](src/main/java/com/backend/cityfix/config/ApiError.java) y [ApiRequestLimitsFilter](src/main/java/com/backend/cityfix/config/ApiRequestLimitsFilter.java).
- Persistencia y configuración en [V4](src/main/resources/db/demo/V4__create_demo_sandbox.sql), [application-demo.properties](src/main/resources/application-demo.properties) y [.env.example](.env.example).
- Frontend en [demo](cityfix-frontend/src/demo), con conexión en [main.jsx](cityfix-frontend/src/main.jsx) y resumen visual compartido entre [ClaimCard](cityfix-frontend/src/ClaimCard.jsx) y [ClaimSummary](cityfix-frontend/src/components/ClaimSummary.jsx).
- Verificación en [DemoSandboxTests](src/test/java/com/backend/cityfix/demo/DemoSandboxTests.java), [SecurityAndIntegrityTests](src/test/java/com/backend/cityfix/SecurityAndIntegrityTests.java) y [demo.browser.cjs](cityfix-frontend/tests/demo.browser.cjs).

## Ejecutar localmente

Con Java 21, Maven, Node y PostgreSQL con ICU, creá una base vacía dedicada. Desde `psql`, con una cuenta de aprovisionamiento, usá una identidad PostgreSQL propia para el entorno.

```sql
CREATE ROLE cityfix_demo_local LOGIN;
\password cityfix_demo_local
CREATE DATABASE cityfix_demo_local OWNER cityfix_demo_local ENCODING 'UTF8' TEMPLATE template0;
COMMENT ON DATABASE cityfix_demo_local IS 'CityFix demo sandbox only';
```

Configurá el backend con estos comandos de PowerShell 7 desde la raíz del proyecto.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'demo'
$env:CITYFIX_DEMO_ENABLED = 'true'
$env:CITYFIX_DEMO_DATABASE_URL = 'jdbc:postgresql://localhost:5432/cityfix_demo_local'
$env:CITYFIX_DEMO_DATABASE_USERNAME = 'cityfix_demo_local'
$env:CITYFIX_DEMO_DATABASE_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Contraseña PostgreSQL de la demo' -AsSecureString)).Password
$env:CITYFIX_DEMO_JWT_SECRET = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
mvn.cmd spring-boot:run
```

Desde otra terminal en `cityfix-frontend`, ejecutá `npm ci` y `npm run dev`. Abrí `http://localhost:5173`. Para verificar con `mvn verify`, configurá las dos bases y claves de prueba indicadas en [.env.example](.env.example). Para reproducir la prueba de navegador, usá un servidor exclusivo con `CITYFIX_DEMO_SESSION_TTL=45s` y `CITYFIX_DEMO_TOKEN_TTL=8s`, Chromium instalado mediante Playwright y ejecutá `node cityfix-frontend/tests/demo.browser.cjs` desde la raíz. Si Playwright está instalado fuera del árbol del proyecto, indicá su ruta mediante `CITYFIX_PLAYWRIGHT_MODULE`. Las URLs se pueden sobrescribir con `CITYFIX_BROWSER_UI` y `CITYFIX_BROWSER_API`.

## Verificación de API y PostgreSQL

| Comprobación | Resultado |
| --- | --- |
| `mvn verify` con PostgreSQL 17.6 | 26 pruebas, 0 fallas, 0 errores, 0 omitidas. Incluye las 16 originales, la prueba adicional de separación del JWT convencional y 9 pruebas del perfil demo. El JAR ejecutable se empaquetó correctamente. |
| Aislamiento y permisos | Dos sesiones simultáneas. API y consultas independientes comprobaron rechazo de lecturas, edición, borrado, comentarios, reacciones, transiciones y lecturas de notificación fuera de sesión. También se comprobaron el aislamiento de categorías y la ausencia de cuentas convencionales creadas por la demo. |
| Integridad y cuotas | Se rechazaron referencias cruzadas en comentarios, reacciones, historial y notificaciones. De 8 admisiones simultáneas entraron 5. De 14 altas concurrentes en una misma sesión se confirmaron 10. Dos cambios concurrentes con la misma versión produjeron un 200, un 409, un historial y una notificación. Una restricción temporal de PostgreSQL comprobó el rollback de estado, historial, notificación y cuota. |
| Ciclo de vida | Se comprobaron JWT de perfil incorrecto, firma alterada, vencimiento, rotación, cierre, reset, cuotas y vencimiento de sesión con JWT todavía vigente. La purga periódica eliminó del entorno de navegador ambas sesiones, sus reclamos y su historial. |
| Arranque en `prod,demo` | La base sin marca se rechazó antes de Flyway y quedó sin esquema demo ni historial Flyway. En una base marcada, con admisión pausada, se observaron seis reclamos sintéticos, 503 al intentar iniciar y 401 al intentar iniciar sesión convencional. |
| Flyway y OpenAPI | Se compararon los checksums de V1–V3 en las dos bases. V4 se aplicó solo en demo. Las 492 referencias locales del contrato estático resolvieron. |

## Verificación de frontend y Chromium

- `npm run lint` y `npm run build` finalizaron correctamente. Vite informó avisos sobre datos de compatibilidad de navegadores desactualizados.
- Chromium probó dos contextos independientes, a 1440 px y 390 px. Cubrió bienvenida, comunidad anónima, inicio, las tres perspectivas, alta de reclamo, filtros, cambio de estado, historial, aviso al ciudadano, comentario, catálogo administrativo, reinicio, cierre, renovación, expiración y acceso restringido. También se verificaron el estado de carga, un error de admisión simulado, la ausencia de almacenamiento del Bearer y la ausencia de excepciones JavaScript. El script guarda capturas en `target/demo-browser`.
- Con el perfil convencional en otro puerto, Chromium comprobó la portada, recuperó reclamos del feed y redirigió al inicio de sesión al abrir el panel sin autenticación. La búsqueda en el bundle de producción no encontró referencias a las variables de clave de demo ni de contraseña de PostgreSQL.
- Se aplicó Impeccable sobre el diseño existente y se revisaron las capturas de bienvenida, notificaciones y operación. UI/UX Pro Max no estaba disponible en las habilidades instaladas.

## Límites y trabajo de staging

- El control de red usa la dirección del socket y un contador por proceso. Un proxy puede agrupar visitantes bajo una misma cuota. Hay que validar la topología y medir el impacto en Render antes de publicar.
- Quedan por medir arranque en frío, memoria total de JVM y contenedor, latencia, espera de conexiones, cuota de almacenamiento y crecimiento físico de PostgreSQL con sesiones que se crean y eliminan. El borrado de filas deja la recuperación de espacio a PostgreSQL.
- Las rutas de escritura generan el resultado dentro de una transacción. Un corte de red después de confirmar puede ocultar el resultado al cliente. Las altas no tienen clave de idempotencia. Si se pierde la respuesta de un cambio de generación, el navegador debe iniciar otra sesión.
- La demo muestra reclamos con texto y ubicaciones ficticios. No incorpora imágenes de reclamos, cuentas editables ni cambios sobre estados del catálogo. El control de imágenes se resuelve con ausencia de entradas y de cargas externas.
- Staging necesita comprobar CORS, TLS con nombre verificado, permisos de migración y runtime, health, recuperación del pool tras una suspensión, reescrituras de SPA y ensayos de carga.

**GO para comenzar la etapa 4 de empaquetado y staging. NO-GO para publicar** hasta medir el consumo real y completar las comprobaciones de infraestructura.
