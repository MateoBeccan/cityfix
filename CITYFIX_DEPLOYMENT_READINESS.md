# CityFix · Etapa 4A de preparación para staging

Evaluación del 4 de diciembre de 2026. **GO para preparar la integración y el aprovisionamiento. NO-GO para desplegar en staging** hasta que CI valide el historial, la imagen y las dependencias Java, y el ensayo Linux cumpla los objetivos. El aprovisionamiento real y la prueba con los proveedores quedan pendientes de autorización.

## Arquitectura

Vercel Hobby sirve el frontend estático Vite. El navegador accede por HTTPS al backend Spring Boot de Render Free. Render usa una conexión JDBC directa y autenticada por TLS hacia una base exclusiva de demo en Neon Free. El backend arranca con `prod,demo` y admisión pausada. CI verifica el mismo código que se va a desplegar de manera manual. La aplicación convencional queda fuera de la exposición pública de staging.

| Componente | Configuración |
| --- | --- |
| Backend | Docker multietapa con Maven 3.9.13 y Java 21, JRE Temurin 21.0.13.1_2, UID/GID 10001, JAR único, `ENTRYPOINT` exec. BuildKit conserva las dependencias Maven entre builds. La imagen de ejecución recibe el JAR, y el contexto admite únicamente el POM y fuentes de producción. |
| Render | Web Service Docker, raíz del repositorio, plan `free` sujeto a disponibilidad, `PORT` inyectado por Render, `autoDeployTrigger: 'off'` y 30 s de espera ante SIGTERM. El health check del proveedor usa liveness para tolerar una caída transitoria de Neon. Readiness se comprueba antes de habilitar tráfico de prueba. [Blueprint](https://render.com/docs/blueprint-spec) · [Puertos](https://render.com/docs/web-services) · [Planes](https://render.com/docs/compute-plans) · [Sondas](https://render.com/docs/health-checks) |
| PostgreSQL | PostgreSQL 17.12 Bookworm con ICU en Compose y CI. Neon ofrece PostgreSQL 17 y colaciones ICU personalizadas. El minor efectivo lo administra Neon. [Compatibilidad](https://neon.com/docs/reference/compatibility) · [Versiones](https://neon.com/blog/category/changelog) |
| Vercel | Proyecto separado de staging, Root Directory `cityfix-frontend`, framework Vite, Node 24.x, `npm ci`, `npm run build`, salida `dist`. Se desactivan despliegues Git y se define la reescritura SPA. [Configuración](https://vercel.com/docs/project-configuration/vercel-json) · [Node.js](https://vercel.com/docs/functions/runtimes/node-js/node-js-versions) · [Git](https://vercel.com/docs/project-configuration/git-configuration) |

## Variables de entorno

| Ámbito | Variables y valores |
| --- | --- |
| Render | `SPRING_PROFILES_ACTIVE=prod,demo`, `CITYFIX_DEMO_ENABLED=true`, `CITYFIX_DEMO_CREATION_ENABLED=false`, `CITYFIX_DEMO_MIGRATE_ON_STARTUP=false`. Render asigna `PORT`. |
| Render y operación de migración | `CITYFIX_DEMO_DATABASE_URL` con el endpoint directo y parámetros TLS. `CITYFIX_DEMO_DATABASE_USERNAME` y `CITYFIX_DEMO_DATABASE_PASSWORD` se inyectan por separado. La operación de migración recibe credenciales del dueño y Render recibe las de `cityfix_demo_runtime`. |
| Solo Render | `CITYFIX_DEMO_JWT_SECRET` aleatorio y exclusivo del entorno, de al menos 32 bytes. `CITYFIX_CORS_ALLOWED_ORIGINS` contiene el origen HTTPS exacto del frontend, sin ruta ni barra final. |
| Vercel | `VITE_API_BASE_URL=https://cityfix-demo-staging.onrender.com` o el origen asignado por Render. Vite publica esta variable en el bundle. |
| Compose | `CITYFIX_COMPOSE_DB_PASSWORD` y `CITYFIX_DEMO_JWT_SECRET` son obligatorias. `CITYFIX_COMPOSE_PORT`, `CITYFIX_BACKEND_CPUS`, `CITYFIX_BACKEND_MEMORY`, `CITYFIX_BACKEND_SWAP_LIMIT`, `CITYFIX_DB_CPUS` y `CITYFIX_DB_MEMORY` permiten ajustar recursos. |
| Ensayo | `CITYFIX_CAPACITY_METRICS=true` habilita registros de recursos sin publicar métricas. `CITYFIX_JAVA_TOOL_OPTIONS` en Compose o `JAVA_TOOL_OPTIONS` en Render permite ajustar la JVM. |

La imagen usa `-Xms64m -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=1`. En la demo Hikari usa máximo 4 conexiones, mínimo 0, espera de adquisición de 5 s, validación de 2 s y vida máxima de 10 min. Tomcat admite hasta 16 hilos y Spring concede 20 s por fase de apagado. Se conservan cinco sesiones activas, TTL de sesión de 30 min, TTL JWT de 10 min, limpieza cada 60 s y las cuotas existentes de 10 altas, 60 mutaciones, 30 cambios de perspectiva y 3 reinicios por sesión.

## Docker Compose local

Desde la raíz, exportá una contraseña y una clave JWT exclusivas de la demo local o guardalas en un `.env` ignorado. Levantá un proyecto dedicado y consultá ambas sondas.

```sh
docker compose -p cityfix-stage4a config --quiet
docker compose -p cityfix-stage4a up --build -d --wait
curl -fsS http://127.0.0.1:8080/actuator/health/liveness
curl -fsS http://127.0.0.1:8080/actuator/health/readiness
docker compose -p cityfix-stage4a down
```

Compose conserva el volumen. PostgreSQL queda en una red interna y el puerto del backend se publica en loopback. El init de PostgreSQL aplica el comentario al volumen nuevo. La verificación Java vuelve a comprobar nombre, marca y ausencia de datos convencionales antes de Flyway. Compose usa el dueño de la base descartable para su arranque automático. CI prueba además el camino separado de migración y runtime que se usará en Neon. Para un frontend local HTTP, usá `CITYFIX_COMPOSE_PROFILES=demo` y `CITYFIX_CORS_ALLOWED_ORIGINS=http://localhost:5173`. Para probar admisión, asigná `CITYFIX_DEMO_CREATION_ENABLED=true` antes de levantar el backend local.

## Aprovisionamiento Neon y migración controlada

1. En un proyecto y rama exclusivos de staging seleccioná PostgreSQL 17. Usá la conexión **Direct** que muestra Neon al desactivar el pooler. Conservá el hostname tal cual lo entrega el proveedor. [Conexiones Neon](https://neon.com/docs/connect/connect-from-any-app)
2. Con el dueño de la base, creá y marcá el destino vacío. Ejecutá `CREATE DATABASE` fuera de una transacción. PostgreSQL puede usar el proveedor de locales por defecto de Neon para la base, ya que V1 crea explícitamente su colación ICU.

   ```sql
   CREATE DATABASE cityfix_demo_staging;
   COMMENT ON DATABASE cityfix_demo_staging IS 'CityFix demo sandbox only';
   CREATE ROLE cityfix_demo_runtime LOGIN;
   ```

   Desde `psql`, asigná la contraseña por el prompt de `\password cityfix_demo_runtime`. Guardala en el gestor de secretos. Los roles creados por SQL carecen de la membresía `neon_superuser` concedida por defecto a roles de consola. [Roles de Neon](https://neon.com/docs/manage/roles)
3. Conectate a la base nueva y comprobá el destino antes de migrar. El dueño necesita `CONNECT`, capacidad de crear el esquema `cityfix_demo` y de crear y administrar tablas, colación e historial en `public`. Usá `psql` con `sslmode=verify-full` y un almacén de CA de confianza, por ejemplo `sslrootcert=system` con libpq 17.

   ```sql
   SELECT current_database(), version();
   SELECT shobj_description(oid, 'pg_database')
     FROM pg_database WHERE datname = current_database();
   SELECT count(*) FROM pg_collation WHERE collprovider = 'i';
   SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid();
   ```
4. Inyectá las credenciales del dueño en una shell controlada para ejecutar el JAR del SHA aprobado con `java -jar target/cityfix-0.0.1-SNAPSHOT.jar --migrate-demo`. JDBC debe usar el formato siguiente. La opción del proveedor TLS utiliza las CA de la JVM y pgJDBC valida el hostname.

   ```text
   jdbc:postgresql://HOST_DIRECTO:5432/cityfix_demo_staging?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory&connectTimeout=5&socketTimeout=15
   ```

   Este comando comparte la comprobación Java del arranque demo, se detiene ante destino incorrecto o datos convencionales, aplica V1–V4 con validación de checksums y termina sin abrir un servidor HTTP. Revisá el historial con `SELECT version, success FROM public.flyway_schema_history ORDER BY installed_rank;`. Confirmá la colación `cityfix_ci_ai` en `pg_collation`. Usá un hostname que no coincida o una CA de ensayo que no confíe en el servidor para validar el rechazo TLS antes de abrir admisión. [pgJDBC y TLS](https://jdbc.postgresql.org/documentation/ssl/)
5. Aún como dueño, aplicá `psql -v ON_ERROR_STOP=1 -f infra/postgres/grant-demo-runtime.sql` con la conexión TLS directa al destino marcado. El script revoca el acceso público a esa base y otorga al runtime solo conexión, uso de los esquemas, lectura de los dos centinelas convencionales, operaciones demo y uso de secuencias. Comprobá con el rol de runtime que puede acceder a la demo y carece de permisos para crear tablas, escribir en `public` o modificar el historial Flyway. Revisá que la identidad no tenga membresías elevadas ni datos convencionales accesibles en el proyecto.
6. Retirá las credenciales de dueño de la shell y cargá las de runtime en Render. `CITYFIX_DEMO_MIGRATE_ON_STARTUP=false` deja Flyway fuera del arranque del servicio. El runtime comprueba igualmente la marca, los centinelas vacíos y la tabla de admisión. Tras una suspensión de Neon, probá la primera consulta, el tiempo de recuperación de readiness y la primera operación autenticada. El pool puede descartar conexiones inválidas y abrir nuevas dentro del presupuesto por intento. [Scale to Zero](https://neon.com/docs/introduction/scale-to-zero)

## Observabilidad y frontend

- Solo las rutas GET `/actuator/health/liveness` y `/actuator/health/readiness` se habilitan para acceso anónimo. Responden con estado, sin desglose de componentes. Liveness usa el estado del proceso. Readiness incorpora una consulta breve a PostgreSQL y devuelve 503 si falla. Se bloquean el índice de Actuator y los accesos a información de entorno, métricas y heap dumps.
- Producción usa INFO y un `X-Request-Id` aleatorio que se devuelve al cliente y acompaña los logs durante la solicitud. No se registran cabeceras, cuerpos ni JWT. Los mensajes genéricos de error y tareas programadas conservan el tipo de fallo sin volcar la excepción. La migración controlada registra el número de migraciones sin el URL de conexión.
- La CSP permite scripts y fuentes locales, estilos en línea usados por la interfaz, imágenes locales y `data:`, y conexiones al origen de Render configurado. También se bloquean iframes y objetos y se limitan cámara, micrófono y geolocalización. Si Render asigna otro hostname, cambiá `connect-src` y `VITE_API_BASE_URL` juntos antes del build.
- La demo ofrece un segundo intento automático para GET ante fallos de red o 502/503/504 transitorios sin `Retry-After`, y queda disponible el botón de reintento. 429 muestra la espera informada, 503 de admisión muestra el estado de pausa y 401/vencimiento permite iniciar una sesión nueva. Cada escritura requiere una acción explícita, incluida una repetición tras un resultado incierto. La renovación automática conserva un intento por token.

## Git y auditoría de secretos

- En la auditoría de etapa 4A, la copia de origen carecía de `.git`. Consultá el [informe de integración](CITYFIX_GIT_INTEGRATION.md) para el estado del clon. `git rev-parse` y `git remote -v` no pudieron vincularla a un remoto. El [repositorio indicado](https://github.com/MateoBeccan/cityfix) existe. La autoría, el SHA de partida y el historial de la copia siguen sin verificar.
- La copia local contiene `.cityfix-postgresql/password`, los datos de ese clúster, logs y artefactos de etapas previas. Tratá ese archivo de contraseña y los archivos históricos como material local. Están fuera de Git por las reglas de la copia y fuera del contexto Docker por la lista de inclusión.
- Se revisaron la plantilla `.env.example`, propiedades, documentación y scripts con patrones de contraseñas, claves privadas y JWT. La plantilla usa campos de credenciales vacíos. No apareció un `.env` efectivo ni claves de base o JWT en el bundle de staging. El JAR contiene propiedades con referencias a variables y migraciones V1–V4. Esta revisión local tiene alcance limitado a los artefactos disponibles y se complementa con el escaneo Gitleaks del historial y Trivy de la imagen.
- Se actualizaron dependencias npm dentro de los rangos existentes. El lockfile inicial tenía 24 avisos, uno crítico y 16 altos. La auditoría final conserva tres moderados de herramientas de build `glob`, `minimatch` y la dependencia de `sucrase`. `npm audit --audit-level=high` pasó. Las dependencias Java empaquetadas quedan pendientes del escáner de la imagen.

Para integrar, cloná el remoto original en un directorio hermano y verificá `origin` y el SHA de partida. Creá una rama de integración allí. Compará por archivo la copia de trabajo contra ese checkout con `git diff --no-index` e integrá los cambios de etapas 1–4A que falten. Incluí explícitamente los archivos nuevos y preservá los originales que correspondan al upstream. Dejá fuera `.env*` con valores, bases, logs, artefactos, cachés y capturas. Revisá el diff, los checksums V1–V4 y ejecutá el escaneo del árbol y de todas las referencias Git. El commit y push requieren una acción posterior autorizada.

Para rotar credenciales previamente expuestas o reutilizadas, inventariá los entornos donde se usaron. Generá claves independientes para JWT convencional, JWT demo y cada entorno de pruebas. Rotá por separado las contraseñas de dueño, runtime y bases locales o CI reutilizadas. Actualizá los consumidores desde el gestor de secretos, mantené la admisión pausada durante la rotación, verificá nuevas conexiones y revocá las credenciales antiguas. Rotar la firma invalida los JWT existentes. Si un token de plataforma o de Git aparece en el historial, revocalo en el proveedor. Conservá el historial Git y auditá los accesos que ocurrieron mientras los valores estuvieron vigentes.

## Validaciones ejecutadas

| Verificación | Resultado |
| --- | --- |
| Java 21, Maven y PostgreSQL 17.6 con ICU | 26 pruebas existentes aprobadas, 0 fallas, 0 errores y 0 omitidas. Se usaron dos bases nuevas del clúster de pruebas de `target`. |
| Migración independiente | La base sin marca se rechazó antes de crear el historial. Tras marcarla se aplicaron V1–V4 y se ejecutó el script de permisos. |
| JAR con runtime restringido | `prod,demo` arrancó en puerto dinámico 18089 con Flyway deshabilitado. Health 200 con cuerpo mínimo y correlación. Actuator general, `env`, `metrics` y `heapdump` devolvieron 401. CORS aceptó el origen configurado y rechazó uno ajeno. Admisión pausada devolvió 503. |
| Interrupción del clúster local | PostgreSQL detenido: readiness 503 y liveness 200. Al arrancar PostgreSQL, readiness volvió a 200 en el mismo proceso Java. |
| Frontend | Node 24, `npm ci`, lint y build aprobados. Chromium de Edge probó escritorio y móvil, perspectivas, reclamos, estado, historial, notificaciones, permisos, aislamiento, renovación y vencimiento. También comprobó el reintento de lectura, la falta de reenvío de la escritura y los mensajes 429 y 503. |
| CSP y navegación SPA | El bundle de producción abrió y recargó `/feed` en Chromium con la CSP de staging y con estáticos y API simulados localmente. Queda pendiente la navegación sobre un despliegue Vercel real. |
| Contrato y archivos de CI | 51 operaciones convencionales y 18 demo en OpenAPI. Sintaxis Bash, JavaScript, YAML y JSON comprobadas. Compose y Render validaron sus esquemas públicos completos. Para Vercel se validaron los campos utilizados porque una definición de funciones no usada falla la validación del esquema publicado. La ejecución del workflow queda pendiente. |

## Capacidad y mediciones

El JAR en Windows reportó 12,77 s de arranque de Spring en una prueba local con la configuración JVM indicada. En ese arranque el escaneo de nueve repositorios JPA tomó 114 ms. Entre el inicio de la unidad de persistencia y la inicialización del gestor JPA transcurrieron 2,89 s, incluidos el acceso y las comprobaciones de base. Una muestra posterior al arranque registró 49,6 MiB de heap usado, 79,2 MiB de heap comprometido y 80,2 MiB de metaspace. Otra muestra durante el corte registró una espera pendiente del pool y cinco adquisiciones acumuladas con máximo observado de 0,81 ms hasta ese punto. Son observaciones puntuales, insuficientes para atribuir memoria a JPA, estimar el pico o pronosticar Render. Se conserva JPA mientras se mide el entorno objetivo.

Una segunda ejecución local, con Native Memory Tracking, registró un pico de working set de 290,97 MiB y 34,06 s acumulados de CPU desde el inicio del proceso. NMT informó 253.092 KiB comprometidos, de los cuales 74.920 KiB correspondían a Java Heap. El p95 de 20 lecturas consecutivas de la comunidad sintética fue 17,94 ms por loopback. La prueba usó un solo cliente, sin cuota de CPU ni límite de memoria del contenedor.

En Linux con Docker Compose, cgroup v2 y Node 24, ejecutá desde la raíz:

```sh
node infra/capacity/run.mjs
```

El script genera un proyecto, un volumen y credenciales efímeras propios. Construye la imagen, realiza diez arranques, aplica 512 MiB sin swap adicional y una cuota de 0,1 vCPU al backend. Ejecuta 30 minutos de API con hasta cinco sesiones, incluyendo admisión concurrente, reclamos, cambio de perspectiva y estado, notificaciones, conflicto de versión, aislamiento, cuotas y rotación. Comprueba expiración, liberación de capacidad, limpieza de filas y recuperación de PostgreSQL sin reiniciar el backend. Durante el ensayo el TTL se acorta deliberadamente para observar el ciclo de vida. Repetí con `CITYFIX_CAPACITY_NMT=false` para comparar el costo de la instrumentación JVM.

Los resultados quedan en `target/cityfix-capacity-*/summary.json`, `resources.ndjson` y los logs de cada arranque. Las muestras contienen memoria actual y pico del cgroup, RSS y máximo de RSS de Java, CPU acumulada y tiempo de throttling, heap, metaspace, espera del pool y eventos OOM. JVM Native Memory Tracking informa memoria reservada y comprometida al finalizar. El p95 usa respuestas exitosas de la API caliente y excluye sondeos y caída intencional. La duración y la cantidad de arranques admiten valores menores para diagnóstico mediante `CITYFIX_CAPACITY_SECONDS` y `CITYFIX_CAPACITY_STARTS`. Una corrida corta no reemplaza la de aceptación.

Docker no estaba disponible en Windows. Quedan pendientes la construcción y ejecución del contenedor, los diez arranques Linux, la corrida de 30 minutos y los resultados de memoria total, RSS, memoria nativa, CPU, p95, OOM y reinicios bajo los límites objetivo. Los criterios son pico inferior a 430 MiB, p95 de hasta 2 s, cero OOM y reinicios, e integridad y aislamiento verificados. Si falla el ensayo, correlacioná p95 con throttling y espera de Hikari antes de variar una opción por corrida. Si falla la memoria, empezá por separar heap, metaspace y memoria nativa en las muestras. Medí el arranque por fase antes de considerar aislar JPA del perfil demo. Aún no se observó un cuello de botella en condiciones objetivo.

## Secuencia de staging y rollback

1. Integrá la rama sobre el historial original, rotá credenciales aplicables y exigí los checks `secrets` y `verify` sobre el SHA candidato. Ejecutá el ensayo Linux y registrá la suma del artefacto, resultados y digest de imagen. Para la auditoría de seguridad atendé los hallazgos de severidad alta/crítica antes de promover el SHA.
2. Aprovisioná Neon, comprobá ICU y TLS, migrá con el JAR verificado y probá con el runtime restringido. Registrá la versión y el mecanismo de respaldo/restore disponible para la rama.
3. Prepará el proyecto Vercel de staging y reservá su origen para CORS. Definí el Root Directory y Node 24.x. Dejá Git automático deshabilitado. Usá ese origen exacto al crear Render.
4. Validá `render.yaml` con el esquema oficial o `render blueprints validate render.yaml`. Aplicá el Blueprint solo cuando corresponda iniciar el primer deploy. Render efectúa el deploy inicial al crear un servicio y la opción `off` controla los siguientes. Confirmá versión, puerto, variables y admisión pausada. [Primer deploy](https://render.com/docs/your-first-deploy)
5. Verificá ambas sondas, CORS, 503 de admisión, ausencia de endpoints sensibles y recuperación tras reposo de Neon y Render. Probá cuánto tarda la primera solicitud. Revisá la agrupación por IP bajo el proxy de Render, ya que el límite actual usa la dirección del socket. Aprobá separadamente el impacto para cinco usuarios reales.
6. Desplegá manualmente el frontend de ese SHA con el origen real del backend en CSP y `VITE_API_BASE_URL`. Abrí `/feed` directamente y recargá otras rutas, verificá headers y assets, y probá con admisión pausada. Habilitá admisión solo para la ventana de prueba aprobada, verificá dos sesiones independientes y volvé a pausarla al terminar.
7. Ante un incidente, pausá admisión, conservá la base y registrá el SHA, el esquema y los identificadores de solicitud. Para un fallo de frontend, volvé al despliegue aprobado anterior de Vercel. Para un fallo de backend, desplegá el SHA o artefacto anterior compatible con V1–V4 y verificá readiness con admisión deshabilitada. Ante incompatibilidad de esquema, restaurá a una rama independiente desde un respaldo disponible, verificá marca, permisos y checksums y cambiá la conexión tras validar las sondas. Si es el primer staging y todavía no hay una versión aprobada, mantené admisión pausada hasta corregir el problema.
