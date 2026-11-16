# 011 Añadir atributos a las tareas

## Alcance y referencias

Esta historia de usuario amplía la gestión de tareas con cuatro nuevos atributos: **duración**, **estado**, **dificultad** y **prioridad**. El desarrollo se dividió en dos PRs por capas:

- [PR #42](https://github.com/isfs2-ua/todolist-equipo-13/pull/42) — capas de modelo y servicio (`011-Service_add_attributes_tarea`).
- [PR #45](https://github.com/isfs2-ua/todolist-equipo-13/pull/45) — capas de controlador y vista (`011-Controller_add_attributes_tarea`).

Este documento cubre los **cambios transversales** comunes a todos los atributos y la implementación completa del primer atributo, **estado**, que hace de referencia para los restantes (duración, dificultad y prioridad), que se documentarán por separado siguiendo la misma estructura.

## Cambios transversales (patrón por atributo)

Cada nuevo atributo recorre las mismas capas en el mismo orden:

1. **Modelo**: atributo en `Tarea` (`src/main/java/madstodolist/model/Tarea.java`) con `@NotNull`, incluido en los constructores, getters/setters y `equals`, y en el DTO `TareaData` (`src/main/java/madstodolist/dto/TareaData.java`).
2. **Servicio**: recibe y persiste el atributo en `nuevaTareaUsuario(...)` y `modificaTarea(...)`, normalizando valores no informados (ver decisión técnica más abajo).
3. **Controlador**: los POST de creación y edición envían el valor del formulario al servicio, y `formEditaTarea` lo precarga.
4. **Vistas**: campo en `formNuevaTarea.html` y `formEditarTarea.html`, columna en `listaTareas.html` y ficha en `descripcionTarea.html`.
5. **Pruebas**: un test de creación, uno de edición, uno de precarga en el formulario y uno de la página de descripción.

## Cambios efectivos del atributo estado

### Capa de modelo (`Tarea`, `TareaData`)

- Atributo `estado` en `Tarea` con `@NotNull`, que expresa la invariante "una tarea persistida nunca tiene estado nulo" (Hibernate lo traduce además a columna `NOT NULL` en la tabla `tareas`).
- Constructor `Tarea(Usuario, String titulo, String estado)` (y sobrecarga con `Equipo` incorporada posteriormente por la historia 013) que recibe el valor directamente.
- Getters/setters y comparación en `equals` (`titulo`, `estado`, `usuario` cuando no hay ID).
- Campo espejo `estado` en `TareaData`, que es lo que reciben y devuelven las capas de controlador y servicio.

### Capa de servicio (`TareaService`)

- `nuevaTareaUsuario(Long idUsuario, String tituloTarea, String estado)` en `src/main/java/madstodolist/service/TareaService.java`: aplica el valor por defecto `"Pendiente"` cuando el estado es `null` o contiene solo espacios, con la expresión `(estado == null || estado.trim().isEmpty()) ? "Pendiente" : estado`.
- `modificaTarea(Long idTarea, String nuevoTitulo, String nuevoEstado)`: la firma pasó de dos a tres argumentos para poder actualizar el estado en la edición, aplicando la misma normalización.
- Utilidad `buscarTareaPorTitulo(Long usuarioId, String titulo)`, empleada por los tests para verificar la persistencia leyendo de la base de datos en lugar de confiar en el HTML.

### Capa de controlador (`TareaController`)

- `POST /usuarios/{id}/tareas` (`nuevaTarea`) envía `tareaData.getEstado()` al servicio.
- `GET /tareas/{id}/editar` (`formEditaTarea`) precarga `tareaData.setEstado(tarea.getEstado())` junto al título para que el select muestre el valor actual.
- `POST /tareas/{id}/editar` (`grabaTareaModificada`) pasa el estado a `modificaTarea(...)`.
- Nuevo `GET /tareas/{id}` (`descripcionTarea`) que devuelve la ficha de la tarea, con `TareaNotFoundException` si no existe y la comprobación habitual `comprobarUsuarioLogeado(tarea.getUsuarioId())` (HTTP 401 si no coincide).

### Capas de vista

- `formNuevaTarea.html` y `formEditarTarea.html`: `<select>` con los valores `Pendiente`, `En progreso` y `Completada`; en edición se preselecciona el actual mediante `th:field`.
- `descripcionTarea.html` (nueva): ficha con componente `card` de Bootstrap que muestra identificador, título y estado, con acciones de edición y vuelta al listado.
- `listaTareas.html`: columna `Estado` y botón **ver** hacia `/tareas/{id}`; la columna se encuentra dentro del fragmento `contenedorTareas`, de modo que se conserva en las actualizaciones AJAX del buscador (historia 015).
- `fragments.html`: fragmento `badgeEstado(estado)` que renderiza el estado como `badge badge-pill` con el color fosforescente asociado: `#ccff00` (Pendiente), `#ff00cc` (En progreso) y `#39ff14` (Completada), con texto oscuro (`#111`) para mantener legibilidad.

## Decisiones técnicas

- **La normalización vive en el servicio, no en el modelo:** `@NotNull` en `Tarea` es la última línea de defensa (lo que llega a la BD no puede ser nulo), mientras que el servicio decide qué valor por defecto se aplica cuando el cliente no lo envía. Si solo existiera la restricción, el formulario sin estado provocaría un `ConstraintViolationException` al persistir; si solo existiera la normalización, cualquier acceso directo al modelo podría guardar basura.
- **Estados como cadenas libres:** se trabaja con `String` en lugar de un enumerado para no introducir conversión entre dominio y persistencia en esta fase; los valores válidos por defecto son `Pendiente`, `En progreso` y `Completada`.
- **Mapeo estado→color centralizado en un fragmento:** el color se define una sola vez en `badgeEstado` (Thymeleaf) en lugar de en cada plantilla o en un CSS externo, de modo que añadir un estado o retocar su color es un cambio único y ambas vistas (listado y descripción) se actualizan a la vez.
- **Página de descripción propia:** siguiendo el patrón de `descripcionUsuario`, se crea `GET /tareas/{id}` con su plantilla en lugar de sobrecargar el listado o el formulario de edición.

## Pruebas ejecutadas

- **`TareaServiceTest` (`src/test/java/madstodolist/service/TareaServiceTest.java`):** 4 pruebas nuevas y 1 ampliada — `tareaSinEstadoQuedaPendiente`, `tareaConEstadoVacioQuedaPendiente`, `tareaConEstadoIndicadoSeGuarda`, `testModificarTareaSinEstadoQuedaPendiente` y la verificación del estado en `testModificarTarea`. Comprueban el valor por defecto en creación y edición y la persistencia real mediante `findById`.
- **`TareaWebTest` (`src/test/java/madstodolist/controller/TareaWebTest.java`):** 7 pruebas nuevas con `MockMvc` — `getFormNuevaTareaIncluyeCampoEstado`, `postNuevaTareaConEstadoLoGuarda`, `postNuevaTareaSinEstadoQuedaPendiente`, `getFormEditarTareaMuestraEstadoActual`, `postEditarTareaModificaEstado`, `getDescripcionTareaMuestraEstado` y `listaTareasMuestraColoresPorEstado`, además de ampliar `paginasDeTareasMuestranMenuDelUsuario` con la nueva ruta `/tareas/{id}`.

## Limitaciones

- Solo el atributo **estado** está implementado; duración, dificultad y prioridad quedan pendientes y se documentarán al completarse, reutilizando el patrón descrito en "Cambios transversales".
- No se valida que el estado pertenezca a los valores conocidos: cualquier cadena enviada se persiste tal cual (solo se normaliza `null`/vacío).
- La página de descripción no muestra todavía los futuros atributos; se ampliará a medida que se incorporen.
