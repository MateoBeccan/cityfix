# CityFix · Auditoría y plan de despliegue

**Fecha:** 3 de diciembre de 2026 · **Alcance:** copia local, revisión de código, compilación y pruebas disponibles.
**Arquitectura definitiva:** React + Vite en **Vercel Hobby**, Java 21 + Spring Boot en **Render Free mediante Docker**, **PostgreSQL en Neon Free** y **Flyway**. Aiven deshabilitó la creación de MySQL Free el 6 de noviembre de 2026 y eliminará las instancias gratuitas restantes, sus datos y sus copias de seguridad el 21 de diciembre de 2026. [Aviso oficial de Aiven](https://aiven.io/docs/products/mysql/howto/mysql-free-tier-migration-options)

**Estado:** la etapa 1 cubre la migración y validación local de la persistencia. La publicación requiere completar autorización JWT, atomicidad de cambios de estado, conexión frontend–API pública y aislamiento de recorridos. La publicación prevista es una demo de portfolio. [Informe de la migración](CITYFIX_POSTGRESQL_MIGRATION.md)

## 1. Diagnóstico del repositorio

| Área | Evidencia y efecto | Prioridad |
| --- | --- | --- |
| Arquitectura | Monorepo con API REST Spring Boot 3.5.7, Java 21, Maven, Spring Security, JPA/Hibernate y Springdoc. El módulo `cityfix-frontend/` usa React 19, Vite, React Router y Axios. El backend tiene capas de controladores, servicios, repositorios y modelos. Algunos controladores operan directamente con entidades y `UserService` depende de tipos del controlador. Los despliegues pueden separarse conservando la arquitectura actual. | P1 |
| Perfiles y secretos | Perfiles `local`, `test` y `prod`, credenciales externas y exclusión de archivos locales. Antes de publicar, revisar el historial y rotar los valores previamente reutilizados. Esta copia carece de metadatos Git. | P0 para publicación |
| Base de datos | Flyway crea las nueve tablas PostgreSQL, incluidas `claim_history`, `comentarios`, `likes` y `notification`. Hibernate valida el esquema al arrancar. | Etapa 1 |
| Migraciones y semillas | Flyway carga roles, estados y categorías iniciales. Se retiraron los inicializadores y la ruta `/api/auth/init`. Los escenarios ficticios quedan para la etapa de práctica aislada. | Etapa 1 |
| Contenedores y operación | En el árbol entregado no aparecen `Dockerfile`, Compose, `.dockerignore`, `render.yaml`, `vercel.json` ni CI. El POM tampoco incorpora Actuator. No hay imagen, arranque Linux, salud HTTP ni límites de contenedor validados. | P0 |
| CORS | [`SecurityConfig.java`](src/main/java/com/backend/cityfix/security/SecurityConfig.java#L93) permite únicamente `localhost:5173` y `localhost:3000` con credenciales habilitadas. Varios controladores declaran `@CrossOrigin("*")`. La cadena de seguridad aplica su fuente CORS antes de MVC. La configuración duplicada es ambigua y el origen de Vercel falta en la lista efectiva. | P0 |
| Autenticación y JWT | Registro público asigna `CIUDADANO`, login usa BCrypt y el filtro valida la firma y expiración. [`JwtAuthenticationFilter.java`](src/main/java/com/backend/cityfix/security/JwtAuthenticationFilter.java#L68) recarga al usuario pero autoriza con el rol firmado al emitir el JWT. Un cambio de rol necesita efecto inmediato en permisos y logout local no revoca el token. El filtro vuelve a parsear el token varias veces, captura excepciones de forma amplia y emite stack traces. | P0 |
| Roles y objetos | Ciudadano crea reclamos y accede a sus detalles e historial mediante checks de propiedad. Operador y admin leen el listado y cambian estados. Operador tiene una ruta de borrado de reclamos. Admin administra usuarios, roles, categorías y estados. La edición de reclamos habilita ADMIN en el controlador, pero el servicio exige ser dueño. El POST de usuarios oculto recibe una entidad e invoca `save` directo, mientras una ruta alternativa aplica BCrypt. Eliminar el camino redundante o usar el mismo servicio con DTO, validación y hash. Verificar acciones de cada rol, propiedad y errores de contrato. | P0 |
| Errores y datos en respuestas | `GlobalExceptionHandler` devuelve `ex.getMessage()` como 400 para `RuntimeException`, lo que puede filtrar detalles internos y clasificar fallas de base como entrada inválida. Hay manejos locales con respuestas de texto y JSON. `User.password` es de escritura exclusiva en Jackson. Se devuelven entidades en varias rutas y el feed público entrega nombre/ID del autor, ubicación, texto y URL de imagen. Los DTO públicos y de administración deben enumerar campos permitidos. | P0 |
| Swagger/OpenAPI | UI, JSON y YAML públicos por regla expresa. Springdoc documenta Bearer, excluye operaciones `@Hidden` y la suite verifica la documentación. `@Hidden` solo afecta lo que se documenta. Para la demo apagar UI y generación de OpenAPI, retirar excepciones públicas. Documentación opcional mediante un snapshot revisado, sin ejecución contra la demo. | P0 |
| Imágenes | `Claim.imagenUrl` guarda una URL. El frontend renderiza la imagen desde esa URL y puede abrirla en otra pestaña. Hay validación de formato en `NewClaim.jsx`, pero el DTO de backend carece de validación efectiva de esquema/origen. No se encontró carga multipart, lectura de imágenes por el backend ni almacenamiento local. Las URLs arbitrarias en el feed pueden generar tráfico a terceros y romper contenido bajo HTTPS. | P0 |
| Frontend | [`axios.js`](cityfix-frontend/src/axios.js#L3) fija `http://localhost:8080` y almacena el JWT a través de `AuthContext` en `localStorage`. El interceptor limpia storage en 401 sin sincronizar el estado React en ese punto. `App.jsx` elige el dashboard según rol, pero las rutas `/admin/*` se montan para cualquier usuario autenticado. Las guardas del frontend sirven para navegación y el backend sigue siendo la autoridad. Los enlaces profundos requieren un rewrite de la SPA. | P0 |
| Carga y abuso | El feed pagina pero acepta `size` sin tope explícito; el mapeo hace recuentos por reclamo y consultas adicionales si hay usuario. Hay listados sin paginar. `RateLimitConfig` usa dos mapas sin expulsión por IP y toma directamente el primer valor de `X-Forwarded-For`, cuya confiabilidad debe verificarse detrás del proxy. Los órdenes `likes` y `comentados` son placeholders que ordenan por ID. Spring reportó Open Session in View activo. | P0 para límites y memoria, P1 para ordenamiento |
| Pruebas | Integración con PostgreSQL y MockMvc. El frontend incluye build y lint. Las pruebas de salida se detallan en la sección 8. | P0 para cobertura de salida |

P0 bloquea la publicación. P1 puede abordarse en paralelo o quedar para después si los criterios de salida se cumplen. Para el producto existente, decidir si ADMIN puede editar reclamos de terceros y si OPERADOR debe poder borrarlos. Para la demo, ambas acciones quedan limitadas a datos de práctica del visitante, según la matriz de la sección 5.

## 2. Atomicidad del cambio de estado

[`ClaimController`](src/main/java/com/backend/cityfix/controller/ClaimController.java#L119) llama a [`ClaimService.updateStatusByName`](src/main/java/com/backend/cityfix/service/ClaimService.java#L278). El servicio resuelve el reclamo, el nuevo estado y el actor. Luego guarda el historial (línea 298), guarda el estado del reclamo (301) y persiste una notificación a través de `NotificationService` (303). El método y su clase carecen de `@Transactional`, y el controlador tampoco establece la transacción. Las operaciones `save` pueden confirmar de forma independiente. Una falla al escribir el reclamo puede dejar un historial de cambio inexistente. Una falla al notificar puede devolver error con el estado y el historial ya persistidos. El manejo de errores en el controlador no revierte escrituras que ya se confirmaron.

1. Poner `@Transactional` en el método público del servicio invocado desde el controlador. Mantener historial, estado y notificación persistida dentro de la misma transacción y del mismo `DataSource`. Dejar propagar fallas de persistencia. Con excepciones checked que deban revertir, declarar explícitamente la política de rollback. Si aparece un envío externo en el futuro, persistir un evento en una outbox dentro de la transacción y enviarlo después del commit.
2. Incorporar control de concurrencia con `@Version` en `Claim` y su migración. Validar la transición sobre la versión leída. Mapear el conflicto de versión a 409 y devolver la versión actual al recargar. Definir qué ocurre ante un cambio al mismo estado y una repetición del mismo request. Para la demo, el mismo estado es una operación sin efectos secundarios. Si se requiere reintento de escrituras después de un timeout, usar clave de idempotencia persistida y acotada a sesión y operación.
3. Definir el contenido del historial de forma estable. Registrar actor, fecha y motivo y considerar guardar identificadores estables y una instantánea de los estados anterior y nuevo para preservar significado si se renombran catálogos. Proteger estados requeridos y referencias existentes. Revisar también `ClaimService.delete`, que ejecuta varias escrituras sin una transacción de servicio, y `toggleLike`, que separa cambios y notificación.
4. Probar en PostgreSQL real con el endpoint o bean transaccional y con lecturas en una transacción nueva después de la llamada. Cubrir éxito, falla en historial, falla después de insertar historial, falla al notificar y dos cambios concurrentes sobre la misma versión. En un rollback, estado, historial y notificaciones conservan los valores iniciales. Con dos cambios simultáneos sobre una versión, solo uno confirma y deja exactamente un historial y una notificación. Las pruebas de integración deben observar commits reales fuera de una transacción global de test.

## 3. Arquitectura definitiva

```text
Visitante → Vercel Hobby (SPA React + Vite)
Navegador → HTTPS → Render Free (Web Service Docker, Java 21 + Spring Boot)
Render → JDBC con TLS verificado → Neon Free (PostgreSQL)
Flyway → conexión directa → Neon PostgreSQL
```

El navegador llama al origen público de Render. Los previews usan un entorno de prueba separado. La primera publicación usa las URLs gratuitas de cada plataforma y datos ficticios generados para la demo.

Una futura transferencia de datos desde MySQL requiere una copia aislada, verificación de conteos y FKs, ajuste de secuencias si se conservan IDs y un plan de corte y reversión.

## 4. Configuración por plataforma y variables

### Spring Boot, PostgreSQL y Flyway

- La etapa 1 incorpora los perfiles `local`, `test` y `prod`. Las credenciales se suministran por ambiente. Flyway ejecuta las migraciones antes de que Hibernate valide. El modo `demo` se agrega en una etapa posterior.
- Usar conexión directa a Neon para Flyway y TLS con verificación de CA y hostname. Antes de publicar, separar la identidad de migración con DDL de la identidad de aplicación con permisos DML. Ejecutar Flyway desde un paso controlado y desactivarlo en la API si se adopta esa separación. Medir el pool de conexiones y probar la verificación TLS desde Render. [pgJDBC y SSL](https://jdbc.postgresql.org/documentation/ssl/) · [Spring Boot y Flyway](https://docs.spring.io/spring-boot/3.5/how-to/data-initialization.html)
- Cargar los escenarios ficticios mediante un proceso explícito y versionado, con identidades generadas y BCrypt para las cuentas que requieran contraseña.

### Render y Docker

- Web Service en modo Docker con el contexto del repo raíz, región cercana a la base y despliegue manual en la primera publicación. Crear build multietapa que compile con Maven y Java 21 y copie únicamente el JAR a una imagen JRE mantenida. Fijar bases por versión o digest, ejecutar como usuario sin privilegios, usar `ENTRYPOINT` en formato exec y excluir frontend, archivos locales, credenciales, volcados y artefactos vía `.dockerignore`. Dejar Compose para entorno local con PostgreSQL comparable al administrado y perfil de integración. [Render Web Services](https://render.com/docs/web-services)
- Configurar `server.address=0.0.0.0` y `server.port=${PORT:8080}`. Usar Actuator con una comprobación HTTP mínima, por ejemplo `/actuator/health/readiness`, que devuelva disponibilidad y valide la base con un timeout corto. Incluir explícitamente el indicador `db` en el grupo de readiness y medir el efecto de una desconexión transitoria. Autorizar solo esa ruta de salud y ocultar detalles. Separar liveness de fallas transitorias de base y evitar que los probes mantengan activo un servicio gratuito con solicitudes externas periódicas. Usar apagado ordenado. [Render Health Checks](https://render.com/docs/health-checks)
- Centralizar CORS en Spring Security con allowlist exacta del origen HTTPS de Vercel. Con Bearer mediante encabezado y sin cookies, quitar `allowCredentials=true` y limitar métodos y encabezados a los usados. Retirar anotaciones con comodín. Restringir de igual modo los orígenes en staging. La autorización debe pasar aunque el cliente sea ajeno al navegador y no aplique CORS.

### Vercel

- Root Directory `cityfix-frontend`, preset Vite, Node 24 LTS compatible con el lockfile, instalación `npm ci`, build `npm run build`, salida `dist`. Declarar la versión de Node y usar el lockfile de ese módulo. Agregar rewrite SPA a `/index.html` para rutas de React Router y verificar también la entrega de estáticos. Aplicar CSP tras validar la app, con `connect-src` limitado a la API esperada e imágenes del catálogo controlado. [Vite en Vercel](https://vercel.com/docs/frameworks/frontend/vite)
- Reemplazar el literal en Axios por `import.meta.env.VITE_API_BASE_URL` y conservar el fallback localhost solo en desarrollo. Configurar el origen HTTPS de Render sin `/api` final porque los clientes ya incluyen ese prefijo. Validar al compilar y volver a desplegar tras cambios de variable. Cualquier `VITE_` es público en el bundle. Manejar arranque frío, timeout y errores de red en la UI, con reintento acotado de lecturas y confirmación explícita antes de reintentar operaciones de escritura. [Variables de Vercel](https://vercel.com/docs/environment-variables)

### Inventario propuesto

El inventario combina propiedades incorporadas en la etapa 1 y ajustes previstos para la publicación.

| Variable o ajuste | Ubicación | Valor o uso |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Render | `prod,demo` para la publicación de portfolio. |
| `PORT` | Render | Puerto provisto por plataforma, en general `10000`. El perfil publicado lo lee. |
| `SPRING_DATASOURCE_URL` | Render | `jdbc:postgresql://<host>:5432/<db>?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory`, con confianza configurada en Java. Usuario y contraseña se suministran por separado. |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Secretos de Render | Identidad de aplicación con permisos limitados. |
| `JWT_SECRET` | Secreto de cada ambiente | Clave aleatoria de al menos 32 bytes UTF-8. El TTL vigente es de 24 horas. El ajuste para la demo queda en la etapa de seguridad. |
| `APP_CORS_ALLOWED_ORIGINS` | Render | Lista exacta de orígenes aprobados. Configuración a incorporar. |
| `APP_DEMO_ENABLED`, `APP_DEMO_SESSION_TTL_MINUTES`, `APP_DEMO_MAX_ACTIVE_SESSIONS` | Render | Controles del modo demo. Valores iniciales de 30 minutos y tope de sesiones ajustado por carga. La app falla al arrancar si el modo demo apunta a una base sin el esquema de demo esperado. |
| `JAVA_TOOL_OPTIONS` | Render | Límites JVM para la primera medición, descritos abajo. |
| `SPRING_JPA_HIBERNATE_DDL_AUTO`, `SPRING_JPA_OPEN_IN_VIEW` | Perfil publicado | `validate` y `false` tras ajustar los límites de lectura y la serialización. |
| `SPRINGDOC_API_DOCS_ENABLED`, `SPRINGDOC_SWAGGER_UI_ENABLED` | Perfil publicado | `false` ambos. |
| `SPRING_FLYWAY_ENABLED` | Perfil publicado | `false` durante la ejecución de la API si la migración se realiza externamente. Verificación del esquema al iniciar. |
| `FLYWAY_URL`, `FLYWAY_USER`, `FLYWAY_PASSWORD` | Futura migración externa | Conexión JDBC directa a Neon con TLS verificado y credenciales DDL exclusivas. Variables de la CLI de Flyway. |
| `VITE_API_BASE_URL` | Vercel | Origen HTTPS público de API, separado por ambiente. |

## 5. Demo pública con datos exclusivamente ficticios

**Propuesta:** feed público de referencia, inmutable y generado desde un catálogo sintético, más un entorno de práctica aislado por sesión en la misma base dedicada a la demo. Al entrar, un endpoint específico propone un escenario prefabricado y crea una sesión aleatoria, de duración y tamaño acotados. Se puede cambiar de perspectiva con controles en la interfaz. El backend emite un token temporal solo para la sesión vigente, con audiencias/permisos de demo. Los roles de práctica pueden reutilizar pantallas y servicios de dominio, con capacidades de servidor acotadas a la sesión. Nunca entregar una contraseña compartida ni emitir un token que obtenga `ROLE_ADMIN` o `ROLE_OPERADOR` global.

| Perspectiva | Recorrido que se puede probar | Alcance de escritura |
| --- | --- | --- |
| Ciudadano | Elegir un reclamo ficticio, crearlo, editarlo, comentar, reaccionar y consultar su historial/notificaciones. | Casos y comentarios de práctica de su sesión. Entrada por opciones predefinidas y recursos controlados. |
| Operador | Ver cola y filtros, cambiar estado y constatar historial y notificación desde la perspectiva ciudadana. | Reclamos de la sesión y transiciones admitidas. Borrado de práctica acotado si se incluye en el recorrido. |
| Administrador | Explorar panel, métricas y gestión de catálogos. Ver usuarios sintéticos y simular su administración sobre un conjunto descartable. | Solo entidades locales de la sesión. Si se muestra edición de rol, usar actores ficticios sin acceso de plataforma y roles de práctica. Bloquear gestión de roles globales, credenciales, bootstrap y borrados globales desde las rutas de servidor. |

- Aplicar el ámbito en todas las consultas sensibles y mutaciones, incluidas relaciones. Resolver el identificador de sesión desde la autenticación validada, nunca desde el body. Usar filtros por sesión en repositorios y restricciones de integridad que impidan referencias cruzadas donde corresponda. Incluir historial, notificaciones, likes, comentarios, catálogos y métricas. Mantener semillas compartidas de solo lectura para el servicio y separar permisos de administración operativa. Una sesión expirada se invalida incluso si el JWT todavía no venció.
- Usar nombres inventados, emails no entregables bajo `.example`, calles y localidades ficticias, comentarios de catálogo e ilustraciones propias o sintéticas. Deshabilitar registro convencional, texto libre y enlaces/cargas externas en el perfil demo. Usar campos de selección y plantillas para que el visitante pueda completar el flujo sin ingresar nombres, correos, direcciones ni imágenes reales. Ningún contenido de práctica pasa al feed compartido. Hacer reset creando o reconstruyendo solo el escenario de la sesión y purgar sesiones expiradas en lotes acotados al iniciar y de forma periódica mientras el servicio esté activo. No depender del filesystem local ni de un cron gratuito externo para cumplir el aislamiento.
- Reservar el ámbito de la sesión y fijar cuotas antes de escribir. Limitar creación de sesiones, cambios de perspectiva y mutaciones por sesión y por cliente detrás de un proxy confiable. Definir máximos de registros, tamaño de request y tamaño de página. Usar un limitador con TTL, tamaño máximo y actualización atómica o un mecanismo administrado apropiado. Responder 429 con `Retry-After`; hacer limpieza idempotente bajo concurrencia y reinicio. Añadir un aviso claro de que es una simulación y un comando operativo para desactivar el inicio de nuevas sesiones.
- En JWT, validar una sola vez firma, expiración, emisor y audiencia. Para cuentas convencionales, usar identidad estable, autoridades vigentes de la base y comprobación de estado/versionado de sesión. Para la demo, resolver capacidades desde sesión vigente y perspectiva autorizada. Bearer en memoria con expiración corta, borrado de estado React al expirar o perder autenticación y cierre explícito de sesión. Si se adopta cookie en el futuro, revisar CSRF, atributos y CORS conforme al nuevo mecanismo. Usar `Cache-Control: no-store` para tokens y respuestas de sesión. Proteger claves y separar ambientes.
- Para la primera versión, usar recursos estáticos de Vercel y almacenar un identificador de imagen aprobado. Fijar `img-src` al catálogo y permitir solo ese catálogo también en backend. Si se incorpora carga en otra etapa, usar almacenamiento de objetos separado, URLs controladas, límites de tamaño y tipo verificados en servidor, eliminación de metadatos, autorización de lectura/escritura y ciclo de limpieza.

## 6. Memoria, errores y operación

- **512 MB todavía sin validar.** Render Free asigna 512 MB y 0,1 CPU. Como punto de partida, medir con Java 21 y `JAVA_TOOL_OPTIONS=-Xms64m -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=1`. Los 192 MiB son solo heap. Medir también metaspace, stacks, buffers directos, memoria nativa y memoria total del cgroup. Ajustar desde mediciones. El plan Starter mejora CPU y evita suspensión por inactividad, con el mismo límite de RAM. [Capacidad Free de Render](https://render.com/articles/from-side-project-to-production-scaling-your-first-app) · [Render Docker Hosting](https://render.com/hosting/docker)
- Comenzar con Hikari máximo 4 conexiones y mínimo 0, timeout de adquisición acotado, Tomcat con 16 hilos máximos y 2 mínimos, límites de solicitudes y paginación máxima de 50 ítems. Revisar el comportamiento del pool tras hibernación y medir consultas por página. Consolidar conteos de likes/comentarios por lote, recuperar autor/categoría/estado con proyecciones o carga explícita y paginar listados de administración. Desactivar Open Session in View tras probar retornos y DTOs. Indexar FKs y rutas de listado con planes de consulta revisados. Deshabilitar devtools en runtime y Swagger en demo.
- Unificar errores JSON con códigos estables y un identificador de solicitud. Usar 400 para entrada inválida, 401 para autenticación, 403 para autorización, 404 para recurso fuera del ámbito visible, 409 para conflicto de estado, 429 para cuota y 5xx para fallas operativas. Mantener respuestas genéricas de login e incorporar validación de DTO y longitudes en servidor. Evitar secretos, JWT, SQL, cuerpos y trazas en respuestas. Registrar en stdout con niveles y correlación, sin tokens, datos de conexión o contenido de visitantes. Medir RSS/cgroup, latencia p95, 5xx, reinicios, timeouts de pool, 429, sesiones activas y tamaño de base. Configurar retención mínima y alertas disponibles en el plan.

## 7. Plan por etapas

| Etapa | Entregable | Condición de avance |
| --- | --- | --- |
| 0. Decisión | Vercel Hobby, Render Free mediante Docker, Neon Free y Flyway. | Arquitectura definida. |
| 1. Migración a PostgreSQL | Driver, perfiles, secretos externos, esquema y catálogos en Flyway. | PostgreSQL real parte vacío, Hibernate valida y la suite comprueba persistencia y contrato. |
| 2. Seguridad e integridad | Atomicidad, DTO, JWT y permisos, CORS, saneamiento de errores, límites y Swagger apagado en demo. | Pruebas de rollback, concurrencia, autorización y límites. |
| 3. Práctica aislada | Sesiones descartables, escenario sintético, catálogo de imágenes y flujos de los tres roles, con cuotas y limpieza. | Una sesión no puede consultar ni modificar datos de otra. El feed base queda intacto y no se ingresan datos reales. |
| 4. Empaquetado y staging | Docker/Compose, CI de Java y frontend, configuración Vercel/Render, API health y staging con secretos y datos dedicados. | Pruebas de contenedor, navegador y compatibilidad con 512 MB. Si el límite falla, ajustar y repetir o seleccionar instancia de mayor memoria antes de publicar. |
| 5. Publicación | Aplicar migraciones, sembrar demo, desplegar API, validar readiness, desplegar SPA y ejecutar smoke tests. | Las URLs, recorridos, aislamiento, métricas y rollback pasan verificación. Documentar cold start visible y revisar consumo tras las primeras visitas. |

Para volver atrás, conservar el último JAR y build de frontend aprobados. Las migraciones de cambios incompatibles deben usar pasos de expansión y contracción para admitir la versión anterior durante un despliegue. Si hay incidente, suspender la creación de sesiones, restaurar las versiones compatibles y reconstruir los datos de referencia desde las semillas. Ensayar también restauración de base en un entorno separado.

## 8. Pruebas y criterios de aceptación

| Verificación de salida | Resultado esperado |
| --- | --- |
| Build reproducible | CI ejecuta Maven con Java 21 y `npm ci`, `npm run lint`, `npm run build` desde el frontend, con bases de imagen revisadas y revisión en línea de dependencias, secretos e imagen. La imagen arranca con usuario sin privilegios y variables de publicación. |
| Persistencia PostgreSQL | Flyway crea las nueve tablas desde vacío y una segunda ejecución conserva esquema y catálogos. Hibernate valida los mapeos. Para publicación se verifica TLS y se restringe la identidad de runtime a DML. |
| Estado e historial | Las pruebas de la sección 2 cubren éxito, rollback, repetición y concurrencia. Una transición exitosa mantiene estado, historial y notificación coherentes. |
| Seguridad | Verificar la matriz de roles, propiedad y ámbito desde API y navegador. JWT vencido/inválido devuelve 401 en rutas protegidas y reducción de rol o vencimiento de sesión revoca permisos. Swagger y bootstrap quedan inaccesibles. Preflight de Vercel correcto y origen ajeno rechazado por CORS. Los errores del backend conservan el contrato y omiten detalles internos. |
| Demo | Dos sesiones simultáneas y un navegador anónimo ven datos según su ámbito. El feed compartido es estable tras cambios y resets. El recorrido ciudadano → operador → ciudadano muestra el nuevo estado, historial y notificación. La perspectiva administrativa modifica solo objetos descartables. Se verifica expiración, reinicio, limpieza, cuota y ausencia de credenciales en bundle, respuestas y logs. |
| Navegador | Carga inicial, navegación y recarga de `/feed`, `/dashboard`, `/notifications` y `/admin/users` según el rol esperado. Assets válidos, API HTTPS, estados de arranque/reintento claros y manejo coherente de sesión expirada. |
| Capacidad | Contenedor Linux con límite de 512 MB y CPU de 0,1 vCPU para aproximar Free. Medir 10 arranques, 30 minutos de carga con cinco sesiones concurrentes y ráfagas representativas. Objetivo inicial de memoria del cgroup por debajo de 430 MiB en pico, cero OOM/reinicios y p95 de API caliente de hasta 2 s. Medir en Render de nuevo y aceptar arranque frío hasta 120 s como criterio inicial del portfolio, con UI de espera y health operativo. Ajustar objetivos con tráfico real antes de ampliar público. |

### Verificaciones de la auditoría original

Los resultados de la etapa 1 están en el [informe de migración](CITYFIX_POSTGRESQL_MIGRATION.md).

- **Backend:** 3 pruebas aprobadas, 0 fallas, 0 errores y 0 omitidas, sobre H2. El primer intento con `mvn.cmd -o -B test` quedó detenido tras un error de adjunción del agente de Mockito en Windows. Se canceló y se repitió con `mvn.cmd -o -B -DforkCount=0 test`, cargando explícitamente `mockito-core-5.17.0.jar` como `-javaagent` en `MAVEN_OPTS`. La repetición terminó con `BUILD SUCCESS`.
- `npm.cmd run lint` terminó con código 0. `npm.cmd run build` terminó con código 0 usando Node 24 y las dependencias locales instaladas. El JS principal pesó 457 kB (147 kB gzip) y el logo principal, 790 kB. Optimizar el logo y medir la carga móvil como mejora P1.
- `npm.cmd audit --offline --json` devolvió cero registros. El modo offline no permite concluir ausencia de vulnerabilidades vigentes. Pendientes la revisión en línea de Maven, npm e imagen y la instalación limpia en CI.
- La copia no tiene `.git` utilizable ni comando Docker disponible. La auditoría original se limitó a la copia local. Las pruebas de hosting y capacidad quedan para staging.

## 9. Costos estimados y riesgos

Estimaciones en USD por mes al 3 de diciembre de 2026, antes de impuestos, dominio, excesos y opciones pagas. Validar las cuotas y precios en la cuenta antes de activar un recurso.

| Escenario | Estimación | Riesgo y decisión |
| --- | ---: | --- |
| Vercel Hobby + Render Free + Neon Free | **USD 0** dentro de cuotas | Vercel Hobby está destinado al uso personal y no comercial. Render suspende tras 15 minutos sin tráfico, ofrece 750 horas mensuales de instancia gratuita por workspace y usa un sistema de archivos efímero. Neon Free publica 1 GB y 100 CU-horas mensuales por proyecto. Medir el arranque en frío y ensayar la restauración. [Vercel Hobby](https://vercel.com/docs/plans/hobby) · [Render Free](https://render.com/docs/free) · [Neon Pricing](https://neon.com/pricing) |

Los riesgos de salida más importantes son cambios parciales de estado, privilegios fuera del ámbito de práctica, datos introducidos en campos abiertos, agotamiento de RAM/conexiones y latencia en frío. Ante presión de recursos, bajar cuotas o deshabilitar nuevas sesiones mientras continúe disponible el feed sintético. Si la combinación gratuita no sostiene la experiencia, subir primero el componente que las mediciones identifiquen y revisar el presupuesto antes de activar facturación.
