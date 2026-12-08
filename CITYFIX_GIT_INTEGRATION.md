# CityFix · Integración y cierre de publicación

## Base y reconstrucción

La rama local `feature/cloud-demo-deployment` parte de `origin/master` en `5ab5267ad0898ebb516ba0227e4764a30ecb836f` del repositorio [MateoBeccan/cityfix](https://github.com/MateoBeccan/cityfix). El 8 de diciembre de 2026, el clon preparado anteriormente no estaba disponible. Se reconstruyó en la misma ruta con los cinco commits de origen, una lista explícita de 192 archivos de la copia local y los cambios documentados de integración. Se recuperaron los controles Gitleaks, el workflow de capacidad y las exclusiones de credenciales, respaldos y DPAPI. El POM, los scripts Docker, el contrato OpenAPI, los perfiles y los lockfiles provienen de la copia de origen. La lista de cambios mantiene fuera de la rama las dependencias versionadas, la copia duplicada bajo Documents, contenido ajeno al proyecto y los archivos MySQL reemplazados por Flyway.

El clon desaparecido no estaba disponible para una comparación byte a byte. La comprobación usa el mismo commit base, el inventario anterior, la copia de origen y el nuevo diff candidato. Las pruebas de aplicación anteriores se conservan como evidencia de la integración previa y no se repitieron para este cierre.

## Excepciones históricas aprobadas

- **MySQL:** se conservan las dos excepciones exactas del commit `5268cbb66b869e5072515989cdfe69e3f1dcc66e`, línea 12, en el archivo de propiedades raíz y su copia histórica duplicada. La rotación local previa comprobó una conexión administrativa con la credencial nueva y el rechazo 1045 de la anterior.
- **JWT:** el propietario confirmó el 8 de diciembre de 2026 que CityFix se ejecutó históricamente solo en su computadora y nunca tuvo un backend en Render, Railway, Vercel ni otro proveedor externo. Aceptó el riesgo residual y autorizó solo los dos fingerprints del mismo commit y archivos, línea 26. Los perfiles actuales local, demo y test ya rechazaban la firma anterior y el ejemplo Swagger en las pruebas previas.

La revisión histórica abarcó los cinco commits visibles, los README, las configuraciones y URLs de API, y los registros públicos de GitHub. Axios apuntaba a loopback y GitHub no mostraba despliegues ni ejecuciones de Actions. La URL de staging de Render respondió 404. El inventario privado de Vercel no se pudo consultar por falta de autorización y tampoco se enumeraron otras cuentas privadas. La declaración del propietario cubre ese alcance para esta decisión. No constituye prueba de revocación global. Una copia histórica reinstalada con la clave comprometida podría volver a aceptar esa firma.

Las cuatro excepciones están limitadas al escaneo del historial y a fingerprints exactos. Las reglas predeterminadas y la regla para propiedades Spring siguen activas. El checkout se escanea sin la lista histórica y sin permitir comentarios de exclusión inline.

## Resultado del cierre

**GO para publicar la rama e iniciar CI.** Gitleaks escaneó los cinco commits del historial y los 196 archivos candidatos sin hallazgos. Una clave JWT sintética nueva produjo código de salida 1 incluso con un comentario de autorización inline. Se verificaron las cuatro excepciones exactas, el diff completo con índice temporal y los workflows con actionlint. Los SHA-256 de las migraciones Flyway V1–V4 coinciden con la copia de origen. El inventario es de 81 altas, 87 modificaciones y 4.041 bajas respecto del commit base. Los resultados e inventario están en `target/integration-tools/publication-final`.

## Publicación y GitHub Actions

La publicación de la rama activa el workflow `CityFix staging checks` mediante `push`. El ensayo Linux se puede pedir con la etiqueta `run-capacity` en un PR del mismo repositorio para esta rama, o mediante `workflow_dispatch` cuando el workflow esté disponible en la rama predeterminada. Se mantienen desactivados los despliegues automáticos de Render y Vercel. La ejecución de los workflows en GitHub queda pendiente.

```powershell
# Desde la raíz del clon de CityFix
git status --short --branch
git add -A
if ($LASTEXITCODE -ne 0) { throw 'No se pudo preparar el diff' }
git diff --cached --check
if ($LASTEXITCODE -ne 0) { throw 'Revisá el diff preparado' }
git diff --cached --stat
git commit -m "Integra CityFix demo y prepara staging cloud"
if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el commit' }
git push -u origin feature/cloud-demo-deployment
```
