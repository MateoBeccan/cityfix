# CityFix · Seguridad e integridad transaccional

3 de diciembre de 2026 · Java 21, Spring Boot 3.5.7 y PostgreSQL 17.6.

**GO para comenzar la etapa 3 en local.** El cambio de estado confirmó una sola transición bajo concurrencia. Pasaron las 16 pruebas de Maven, el build del frontend y los recorridos en Chromium. La publicación de la demo queda condicionada al aislamiento de sesiones y a las verificaciones de staging.

## Diagnóstico inicial y correcciones

| Hallazgo | Cambio |
| --- | --- |
| Estado, historial y notificación se escribían por separado. Las ediciones podían pisarse. | Una transacción cubre las tres escrituras y Hibernate comprueba la versión. El cliente envía la versión observada y recarga el listado ante un conflicto. |
| El JWT se parseaba varias veces y la autorización confiaba en el rol emitido originalmente. | Firma, emisor, audiencia y expiración se verifican en un parseo. El sujeto es el ID de la cuenta y PostgreSQL aporta el rol vigente en cada solicitud autenticada. |
| El alta administrativa directa podía guardar una contraseña sin hash. | Las dos rutas administrativas validan DTOs y comparten la creación con BCrypt. El registro público asigna CIUDADANO. |
| La API recibía o devolvía entidades y podía incluir mensajes internos en los errores. | Los DTOs limitan campos de escritura y lectura. Se rechazan propiedades JSON desconocidas. Los errores usan un cuerpo estable y seguro. |
| Había dos políticas CORS y el limitador confiaba en `X-Forwarded-For`. | Spring Security centraliza CORS. El limitador toma la dirección remota del socket y conserva un máximo de 4096 registros. |
| El frontend recuperaba su rol del JWT y mantenía rutas de administración para cualquier cuenta. | La sesión de React consulta el rol actual, se actualiza en un 403 y se limpia en un 401. Las rutas montadas siguen el rol vigente. |
| Swagger estaba accesible por reglas generales. | Swagger UI y la generación dinámica quedan habilitados en local y test, y deshabilitados en prod. [OpenAPI estático revisado](CITYFIX_OPENAPI.json) |

## Matriz de permisos

“Propio” exige la titularidad. Los reclamos y notificaciones fuera del ámbito visible devuelven 404. Los comentarios ajenos solo pueden ser moderados por ADMIN.

| Endpoint o grupo | Anónimo | CIUDADANO | OPERADOR | ADMIN |
| --- | --- | --- | --- | --- |
| `POST /api/auth/register`, `POST /api/auth/login` | Sí | Sí | Sí | Sí |
| `GET /api/claims/feed`, `GET /api/claims/feed/stats` | Sí | Sí | Sí | Sí |
| `GET /api/claims/{id}/comments` | Sí | Sí | Sí | Sí |
| `POST /api/claims`, `GET /api/claims/my-claims` | — | Propio | — | — |
| `GET /api/claims` | — | — | Sí | Sí |
| `GET /api/claims/filter` | — | — | Sí | — |
| `GET /api/claims/{id}`, `GET /api/claims/{id}/history` | — | Propio | Sí | Sí |
| `PUT /api/claims/{id}` | — | Propio | — | Propio |
| `PUT /api/claims/{id}/status` | — | — | Sí | Sí |
| `DELETE /api/claims/{id}` | — | Propio | — | — |
| `DELETE /api/claims/operator/{id}` | — | — | Sí | — |
| `DELETE /api/claims/admin/{id}` | — | — | — | Sí |
| `POST /api/claims/{id}/like`, `POST /api/claims/{id}/comments` | — | Sí | Sí | Sí |
| `PUT/DELETE /api/comments/{id}` | — | Propio | Propio | Sí |
| `GET /api/users/me`, `PUT /api/users/update-profile` | — | Propio | Propio | Propio |
| `GET/POST /api/users`, `GET/PUT/DELETE /api/users/{id}`, `POST /api/users/create-with-role` | — | — | — | Sí |
| `GET /api/categories` y por ID | — | Sí | Sí | Sí |
| Altas, cambios y bajas de `/api/categories` | — | — | — | Sí |
| `GET /api/statuses` y por ID | — | — | Sí | Sí |
| Altas, cambios y bajas de `/api/statuses` | — | — | — | Sí |
| Consultas, altas, cambios y bajas de `/api/roles` | — | — | — | Sí |
| `GET /api/notifications`, `/paged`, `/unread`, `/unread-count`, `/{id}` | — | Propio | Propio | Propio |
| `POST /api/notifications/mark-all-read`, `/clear`, `/{id}/read` | — | Propio | Propio | Propio |
| `/api/auth/init` | — | — | — | — |
| Swagger UI y documentos dinámicos | Local/test | Local/test | Local/test | Local/test |

La edición general por ADMIN estaba permitida en el controlador, pero el servicio exigía titularidad. Se aplicó la regla de titularidad para ambos roles habilitados. OPERADOR conserva su ruta de borrado explícita. La edición y el borrado de comentarios ya tenían cliente y lógica de servicio. Las rutas incorporadas aplican las reglas de autor y moderación de la matriz. El estado inicial `Pendiente` y los tres roles base quedan protegidos frente a renombre o baja.

## Migración, transacciones y concurrencia

- [V3__add_claim_version.sql](src/main/resources/db/migration/V3__add_claim_version.sql) agrega `reclamos.version BIGINT NOT NULL DEFAULT 0`. Las filas anteriores empiezan en cero. V1 y V2 conservan sus checksums. Flyway administra el esquema y Hibernate usa `ddl-auto=validate`.
- `ClaimService.updateStatusByName` verifica la versión y resuelve el estado solicitado. Cuando hay transición, actualiza y hace flush del reclamo antes de insertar historial y notificación. El flush comprueba el bloqueo optimista dentro de la transacción. Un fallo revierte las tres escrituras. Repetir el mismo estado con la versión vigente devuelve el reclamo sin insertar filas ni aumentar la versión.
- `PUT /api/claims/{id}/status` y `PUT /api/claims/{id}` requieren `version` en JSON. Las tres rutas DELETE de reclamos la requieren como parámetro de consulta. Los DTOs de reclamos devuelven esa versión. La API identifica una versión obsoleta y los conflictos optimistas con `CLAIM_VERSION_CONFLICT`. Frente al conflicto, React cierra el editor y solicita el listado actualizado.
- El borrado adquiere un bloqueo sobre la fila, comprueba la versión y elimina dependencias y reclamo en la misma transacción. El alta de comentarios y la alternancia de likes incluyen la notificación correspondiente en su transacción. La restricción única de PostgreSQL protege las reacciones concurrentes. Las mutaciones de notificaciones tienen límites transaccionales en el servicio y usan la identidad de la cuenta autenticada.

## Contrato y configuración

| HTTP | Código estable | Caso |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | JSON, campos, parámetros, tamaño o paginación inválidos. La validación de campos puede incluir `details`. |
| 401 | `UNAUTHORIZED` | Autenticación ausente o inválida, cuenta eliminada o credenciales incorrectas. Incluye `WWW-Authenticate: Bearer`. |
| 403 | `FORBIDDEN` | Rol, moderación o solicitud CORS rechazados. |
| 404 | `NOT_FOUND` | Recurso inexistente o fuera del ámbito visible. |
| 409 | `CLAIM_VERSION_CONFLICT`, `CONFLICT` | Versión obsoleta o conflicto de datos. |
| 429 | `RATE_LIMITED` | Cuota agotada. Incluye `Retry-After`. |
| 500 | `INTERNAL_ERROR` | Falla inesperada. El cuerpo omite SQL, trazas y datos de conexión. |

- JWT funciona sin sesiones HTTP. `JWT_SECRET` proviene del entorno y requiere una clave aleatoria de al menos 32 bytes. `JWT_ISSUER` y `JWT_AUDIENCE` delimitan el contexto de emisión. Los tokens anteriores al cambio requieren volver a iniciar sesión. Cada solicitud nueva ve las rebajas de rol confirmadas.
- `CITYFIX_CORS_ALLOWED_ORIGINS` admite una lista separada por comas. Local acepta localhost en 5173 y 3000 por defecto. Test usa un origen HTTPS ficticio. Prod exige dominios HTTPS explícitos y rechaza localhost e IPs directas. Prod también necesita URL JDBC, usuario, contraseña y clave JWT. CORS limita métodos y encabezados y opera sin credenciales de navegador.
- Las cuotas son 100 solicitudes generales y 20 llamadas combinadas de login y registro por minuto por dirección remota. Las entradas expiran al renovarse la ventana con nuevo tráfico. Los cuerpos JSON admiten hasta 16 KiB. El máximo por página es 100 y el mayor índice es 1000. El feed agrupa los conteos de participación y los likes del usuario en consultas por lote. Los listados cargan las asociaciones necesarias para evitar consultas por fila.
- El frontend resuelve la API con `VITE_API_BASE_URL`. Los reclamos de seguimiento muestran el nombre del autor y omiten su correo. El perfil usa la identidad de la cuenta y limita los cambios a sus propios campos. La actualización de la cuenta bloquea la fila para conservar cambios simultáneos de rol y perfil.

## Pruebas y criterios de aceptación

| Verificación | Resultado observado |
| --- | --- |
| `mvn verify` | BUILD SUCCESS con JAR ejecutable. 16 pruebas, 0 fallas, 0 errores y 0 omitidas. Incluye las seis pruebas existentes con expectativas ajustadas al contrato. |
| Commit y rollback en PostgreSQL | Cambio exitoso, mismo estado sin escrituras y fallas de PostgreSQL inducidas al escribir reclamo, historial y notificación. Una falla inesperada confirmó rollback y un 500 saneado. Cada comprobación leyó la base por fuera de la transacción del servicio. |
| Concurrencia real | Dos UPDATE llegaron a PostgreSQL con la misma versión y esperaron sobre la fila. Una solicitud respondió 200 y la otra 409. Quedaron versión 1, un historial y una notificación de la transición ganadora. |
| Seguridad API | JWT válido, mal firmado, vencido, con emisor o audiencia incorrectos y de cuenta eliminada. Cambio de rol con el JWT anterior, titularidad, campos no admitidos, BCrypt en las dos altas, errores saneados, CORS, paginación y 429 con encabezados reenviados ignorados. |
| Migración de datos de etapa 1 | El JAR arrancó sobre una copia de PostgreSQL con V1 y V2. Flyway aplicó V3. Antes y después había 10 usuarios, 3 reclamos, 9 categorías, 0 historiales y 0 notificaciones. Los 3 reclamos existentes empezaron con versión 0. |
| Perfil prod | El JAR sirvió el feed con HTTP 200, bloqueó cuatro rutas Swagger, aceptó CORS desde el origen HTTPS configurado y rechazó localhost. El proceso abortó el arranque sin la variable de orígenes. |
| `npm run lint` y `npm run build` | Código 0 en ambos. Vite informó avisos por datos desactualizados de compatibilidad de navegadores. |
| Chromium | Registro, login, protección de rutas, alta de reclamo, feed anónimo, dos editores con la misma versión, 409 con recarga, historial y notificación. También se comprobó 403 tras rebajar el rol, limpieza de React ante 401 y mensaje 429 en login. Sin excepciones JavaScript ni fallas de transporte de la API. Una consulta independiente confirmó versión 1, un historial y una notificación. |
| OpenAPI estático | 51 operaciones. Se verificaron las referencias locales y se retiraron URL del servidor local y ejemplos de credenciales o JWT. |

Maven resolvió las dependencias de empaquetado usando el almacén de confianza de Windows, con verificación TLS activa. Maven y Chromium usaron bases dedicadas diferentes. La prueba de migración usó una copia independiente de la base de validación de la etapa 1.

## Archivos modificados

- **Configuración:** `.env.example`, los cuatro archivos `application*.properties` y `config/{ApiError,ApiRequestLimitsFilter,GlobalExceptionHandler,OpenApiConfig,PageLimits}.java`. Se retiró `config/RateLimitConfig.java`.
- **Autenticación:** `security/{AccountIdentity,AuthController,AuthService,CustomUserDetailsService,JwtAuthenticationFilter,JwtService,Passwords,SecurityConfig}.java` y `security/model/{AuthRequest,RegisterRequest}.java`.
- **API y persistencia:** controladores y servicios de categorías, reclamos, comentarios, notificaciones, roles, estados y usuarios. DTOs `AccountView`, `CatalogRequests`, `CatalogView`, `ClaimDTO`, `ClaimEditRequest`, `ClaimRequestDTO`, `ClaimView`, `CommentRequestDTO`, `PageView`, `StatusUpdateRequest`, `UpdateProfileDTO` y `UserRequests`. Modelo `Claim`, V3, repositorios de reclamos, historial, comentarios, likes, notificaciones y usuarios, y proyección `ClaimCount`.
- **Pruebas:** [CityfixApplicationTests.java](src/test/java/com/backend/cityfix/CityfixApplicationTests.java) y [SecurityAndIntegrityTests.java](src/test/java/com/backend/cityfix/SecurityAndIntegrityTests.java).
- **Frontend:** `App.jsx`, `AuthContext.jsx`, `axios.js`, `AdminClaims.jsx`, `AdminStatuses.jsx`, `AdminUsers.jsx`, `ClaimCard.jsx`, `ClaimHistory.jsx`, `Claims.jsx`, `Dashboard.jsx`, `DashboardCitizen.jsx`, `DashboardOperator.jsx`, `LoginPage.jsx`, `NewClaim.jsx`, `ProfileEdit.jsx`, `RegisterPage.jsx`, `components/ListPagination.jsx` y `pages/Feed.jsx`.

## Limitaciones y riesgos pendientes

- El modelo carece de un campo persistido de inhabilitación. El cierre de sesión limpia el cliente. Un JWT válido sigue vigente hasta su expiración o la rotación de la clave. El uso de `localStorage` conserva el riesgo de lectura ante XSS.
- El limitador es local a cada proceso. Tras un proxy sin identificación de cliente validada, varios visitantes pueden compartir cuota. Quedan por verificar la topología de proxy, recursos del entorno de staging y cuotas por sesión de la demo.
- El feed público expone contenido de reclamos y nombres de autor. La interfaz puede cargar imágenes externas. La demo pública requiere datos ficticios, aislamiento entre visitantes y una política de imágenes.
- Las vistas administrativas filtran los datos de la página cargada. El panel de operador indica el alcance de sus contadores. Los listados de catálogos, comentarios e historial admiten paginación en la API.
- La copia recibida carece de metadatos Git para auditar secretos históricos. El plan anterior registra la necesidad de rotación. Revisar el historial de `src/main/resources/application.properties`, los perfiles y los scripts de configuración en el repositorio original. Rotar toda clave JWT o credencial de base anteriormente expuesta o reutilizada antes de publicar.
- Quedan pendientes TLS y red en staging, pruebas de carga y comprobación de aislamiento. Esta etapa se verificó en Windows sobre PostgreSQL local.

**Recomendación.** Comenzar la etapa 3 con el contrato versionado y las reglas de acceso actuales. Mantener en espera la publicación hasta verificar el aislamiento de sesiones, los secretos y el entorno de staging.
