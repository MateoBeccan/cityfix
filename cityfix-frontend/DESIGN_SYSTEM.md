# Sistema visual de CityFix

## Identidad

CityFix usa tinta verde oscura sobre papel claro. Las superficies blancas agrupan formularios y datos. Los bordes finos delimitan controles y tablas. La elevación se reserva para elementos superpuestos como el menú de cuenta y los diálogos.

| Rol visual | Color |
| --- | --- |
| Fondo | `#F7F8F4` |
| Superficie | `#FFFFFF` |
| Tinta | `#142A29` |
| Texto secundario | `#4E625D` |
| Acción primaria | `#08634B` |
| Superficie oscura | `#132F30` |
| Énfasis en superficie oscura | `#DBF3BB` |

Atkinson Hyperlegible Next se usa para contenido, controles y tablas. Bricolage Grotesque se reserva para títulos y métricas. Ambas fuentes se sirven desde el proyecto con sus licencias OFL. Los íconos funcionales usan Lucide. La marca conserva el isotipo de CityFix.

## Componentes y navegación

- La navegación compartida marca la ruta actual. En móvil se abre con un botón, se cierra con Escape y devuelve el foco al control.
- Cada pantalla empieza con un título y la acción relevante, cuando la hay. La portada presenta el flujo ciudadano en orden de uso.
- Los paneles muestran métricas en bandas. Las tablas reúnen filtros, cantidad de resultados y acciones. En pantallas angostas, el desplazamiento horizontal queda dentro de la región de tabla.
- El estado de un reclamo se comunica con texto, ícono y color. Los formularios asocian las etiquetas y los mensajes de error a sus campos.
- Los diálogos usan el elemento HTML nativo. La carga y los mensajes de resultado se anuncian mediante roles de estado. El movimiento respeta la preferencia de reducción de animaciones.

## Datos

Las métricas de los paneles provienen de la API. La portada describe el recorrido sin cifras promocionales. En el feed público, el filtro de categorías usa los nombres de los reclamos que ya cargaron. Con sesión iniciada, se completa con el catálogo de la API.
