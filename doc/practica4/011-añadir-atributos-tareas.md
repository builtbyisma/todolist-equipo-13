# 011 Añadir atributos a las tareas

## Alcance y referencias

Esta historia de usuario amplía la gestión de tareas con cuatro nuevos atributos: **duración**, **estado**, **dificultad** y **prioridad**. El desarrollo inicial se dividió en dos PRs por capas:

- [PR #42](https://github.com/isfs2-ua/todolist-equipo-13/pull/42) — capas de modelo y servicio (`011-Service_add_attributes_tarea`).
- [PR #45](https://github.com/isfs2-ua/todolist-equipo-13/pull/45) — capas de controlador y vista (`011-Controller_add_attributes_tarea`).

Este documento cubre los **cambios transversales** comunes a todos los atributos y la implementación completa de los atributos **estado** y **dificultad**, que hacen de referencia para los restantes (**duración** y **prioridad**), pendientes de implementar y de documentar siguiendo la misma estructura. La dificultad continúa en esta misma rama (`011-Controller_add_attributes_tarea`).

## Cambios transversales (patrón por atributo)

Cada nuevo atributo recorre las mismas capas en el mismo orden:

1. **Modelo**: atributo en `Tarea` (`src/main/java/madstodolist/model/Tarea.java`) con `@NotNull`, incluido en los constructores, getters/setters y `equals`, y en el DTO `TareaData` (`src/main/java/madstodolist/dto/TareaData.java`).
2. **Servicio**: recibe y persiste el atributo en `nuevaTareaUsuario(...)`, `nuevaTareaEquipo(...)` y `modificaTarea(...)`, normalizando valores no informados (ver decisiones técnicas).
3. **Controlador**: los POST de creación y edición envían el valor del formulario al servicio, y `formEditaTarea` lo precarga.
4. **Vistas**: `<select>` en `formNuevaTarea.html` y `formEditarTarea.html`, columna en `listaTareas.html` y fila en `descripcionTarea.html`.
5. **Pruebas**: un test de creación, uno de edición, uno de precarga en el formulario y uno de la página de descripción.

## Cambios efectivos del atributo estado

### Capa de modelo (`Tarea`, `TareaData`)

- Atributo `estado` en `Tarea` con `@NotNull`, que expresa la invariante "una tarea persistida nunca tiene estado nulo" (Hibernate lo traduce además a columna `NOT NULL` en la tabla `tareas`).
- Constructores `Tarea(Usuario, String titulo, String estado, String dificultad)` y `Tarea(Usuario, Equipo, String titulo, String estado, String dificultad)`, cuya firma crece con cada atributo incorporado (la variante con `Equipo` la añadió la historia 013).
- Getters/setters y comparación en `equals` (`titulo`, `estado`, `usuario` cuando no hay ID).
- Campo espejo `estado` en `TareaData`, que es lo que reciben y devuelven las capas de controlador y servicio.

### Capa de servicio (`TareaService`)

- `nuevaTareaUsuario(Long idUsuario, String tituloTarea, String estado, String dificultad)` en `src/main/java/madstodolist/service/TareaService.java`: aplica el valor por defecto `"Pendiente"` cuando el estado es `null` o contiene solo espacios, con la expresión `(estado == null || estado.trim().isEmpty()) ? "Pendiente" : estado`; la misma normalización se aplica en `nuevaTareaEquipo(...)` y en `modificaTarea(...)`.
- `modificaTarea(Long idTarea, String nuevoTitulo, String nuevoEstado, String nuevaDificultad)`: la firma ha crecido con cada atributo (de dos argumentos a tres con el estado y a cuatro con la dificultad).
- Utilidad `buscarTareaPorTitulo(Long usuarioId, String titulo)`, empleada por los tests para verificar la persistencia leyendo de la base de datos en lugar de confiar en el HTML.

### Capa de controlador (`TareaController`)

- `POST /usuarios/{id}/tareas` (`nuevaTarea`) envía `tareaData.getEstado()` (y el resto de atributos del formulario) al servicio.
- `GET /tareas/{id}/editar` (`formEditaTarea`) precarga `tareaData.setEstado(tarea.getEstado())` junto al título para que el select muestre el valor actual.
- `POST /tareas/{id}/editar` (`grabaTareaModificada`) pasa el estado a `modificaTarea(...)`.
- Nuevo `GET /tareas/{id}` (`descripcionTarea`) que devuelve la ficha de la tarea, con `TareaNotFoundException` si no existe y la comprobación habitual `comprobarUsuarioLogeado(tarea.getUsuarioId())` (HTTP 401 si no coincide).

### Capas de vista

- `formNuevaTarea.html` y `formEditarTarea.html`: `<select>` con los valores `Pendiente`, `En progreso` y `Completada`; en edición se preselecciona el actual mediante `th:field`.
- `descripcionTarea.html` (nueva): ficha con componente `card` de Bootstrap que muestra identificador, título y estado, con acciones de edición y vuelta al listado.
- `listaTareas.html`: columna `Estado` y botón **ver** hacia `/tareas/{id}`; la columna se encuentra dentro del fragmento `contenedorTareas`, de modo que se conserva en las actualizaciones AJAX del buscador (historia 015).
- `fragments.html`: fragmento `badgeEstado(estado)` que renderiza el estado como `badge badge-pill` con el color fosforescente asociado: `#ccff00` (Pendiente), `#ff00cc` (En progreso) y `#39ff14` (Completada), con texto oscuro (`#111`) para mantener legibilidad.

## Cambios efectivos del atributo dificultad

### Capa de modelo (`Tarea`, `TareaData`)

- Atributo `dificultad` en `Tarea` con `@NotNull`, con los mismos constructores y `equals` que el estado.
- Getters/setters `getDificultad()`/`setDificultad()`: **imprescindibles**, no solo por convención — ModelMapper copia entidad→DTO mediante getters, sin ellos el DTO llegaba con `null` (ver decisiones técnicas).
- Campo espejo `dificultad` en `TareaData`, cuyo comentario documenta los valores del dominio: `{Trivial, Baja, Moderada, Alta, Crítica}`.

### Capa de servicio (`TareaService`)

- `nuevaTareaUsuario(...)` y `nuevaTareaEquipo(...)`: cuarto/quinto argumento `dificultad` con el guard `(dificultad == null || dificultad.trim().isEmpty()) ? "Trivial" : dificultad`.
- `modificaTarea(Long idTarea, String nuevoTitulo, String nuevoEstado, String nuevaDificultad)`: al no enviar el atributo en la edición, este vuelve a su valor por defecto `"Trivial"` (mismo comportamiento que el estado con `"Pendiente"`).
- `modificarTareaEquipo(...)` sigue modificando únicamente el título (ver limitaciones).

### Capa de controlador (`TareaController`)

- `POST /usuarios/{id}/tareas` y `POST /equipos/{id}/tareas/nueva` envían `tareaData.getDificultad()` al servicio.
- `GET /tareas/{id}/editar` (`formEditaTarea`) añade `tareaData.setDificultad(tarea.getDificultad())` al prefill.
- `POST /tareas/{id}/editar` (`grabaTareaModificada`) pasa la dificultad a `modificaTarea(...)`.

### Capas de vista

- `fragments.html`: fragmento `badgeDificultad(dificultad)`, `badge badge-pill` con la paleta fosforescente: `#00ffff` (Trivial), `#7fff00` (Baja), `#ffff33` (Moderada), `#ff9900` (Alta) y `#ff0033` con texto `#fff` (Crítica); el resto con texto `#111`.
- `listaTareas.html`: columna `Dificultad` justo después de `Estado`, también dentro de `contenedorTareas` (se conserva en el AJAX del buscador).
- `descripcionTarea.html`: fila `Dificultad` con su badge en la card, junto a `Estado`.
- `formNuevaTarea.html` y `formEditarTarea.html`: `<select>` con los cinco valores; en creación se preselecciona `Trivial` con `th:selected="${#strings.isEmpty(tareaData.dificultad)}"` (mismo patrón que el estado) y en edición el valor actual mediante `th:field`.

## Decisiones técnicas

- **La normalización vive en el servicio, no en el modelo:** `@NotNull` en `Tarea` es la última línea de defensa (lo que llega a la BD no puede ser nulo), mientras que el servicio decide qué valor por defecto se aplica cuando el cliente no lo envía. Si solo existiera la restricción, el formulario sin el atributo provocaría un `ConstraintViolationException` al persistir; si solo existiera la normalización, cualquier acceso directo al modelo podría guardar basura. El patrón es idéntico para estado (`"Pendiente"`) y dificultad (`"Trivial"`), tanto en creación como en edición.
- **Atributos como cadenas libres:** se trabaja con `String` en lugar de enumerados para no introducir conversión entre dominio y persistencia en esta fase; los valores conocidos son `Pendiente`/`En progreso`/`Completada` y `Trivial`/`Baja`/`Moderada`/`Alta`/`Crítica`, sin validación en el servidor (solo se normaliza `null`/vacío).
- **Mapeo atributo→color centralizado en fragmentos:** los colores se definen una sola vez en `badgeEstado` y `badgeDificultad` (Thymeleaf), no en cada plantilla ni en un CSS externo, de modo que añadir un valor o retocar su color es un cambio único y todas las vistas (listado y descripción) se actualizan a la vez.
- **Los getters/setters del modelo son requisito de ModelMapper:** al añadir `dificultad` a `Tarea` sin exponer getter, `modelMapper.map(tarea, TareaData.class)` devolvía `null` en el DTO aunque la entidad guardara bien el valor; el síntoma fue el test `tareaSinDificultadQuedaTrivial` fallando con `expected: "Trivial" but was: null`. La lección: cualquier atributo nuevo necesita getter/setter en la entidad para que el DTO lo refleje.
- **`@NotNull` y `ddl-auto=update` en una BD existente:** al arrancar, Hibernate intenta `ALTER TABLE tareas ADD COLUMN dificultad ... NOT NULL` y **falla si la tabla ya tiene filas** («column contains null values»), dejando la columna sin crear y rompiendo cualquier consulta posterior. En la BD de la práctica hubo que migrarla a mano: `ADD COLUMN` → `UPDATE ... 'Trivial'` → `SET NOT NULL` (mismo caso con `equipo_usuario.rol` de la historia 013).
- **Página de descripción propia:** siguiendo el patrón de `descripcionUsuario`, se crea `GET /tareas/{id}` con su plantilla en lugar de sobrecargar el listado o el formulario de edición.

## Pruebas ejecutadas

- **Estado — `TareaServiceTest`:** 4 pruebas nuevas y 1 ampliada — `tareaSinEstadoQuedaPendiente`, `tareaConEstadoVacioQuedaPendiente`, `tareaConEstadoIndicadoSeGuarda`, `testModificarTareaSinEstadoQuedaPendiente` y la verificación del estado en `testModificarTarea`. Comprueban el valor por defecto en creación y edición y la persistencia real mediante `findById`.
- **Estado — `TareaWebTest`:** 7 pruebas con `MockMvc` — `getFormNuevaTareaIncluyeCampoEstado` (renombrada después a `getFormNuevaTareaIncluyeCamposEstadoYDificultad`), `postNuevaTareaConEstadoLoGuarda`, `postNuevaTareaSinEstadoQuedaPendiente`, `getFormEditarTareaMuestraEstadoActual`, `postEditarTareaModificaEstado`, `getDescripcionTareaMuestraEstado` y `listaTareasMuestraColoresPorEstado`, además de ampliar `paginasDeTareasMuestranMenuDelUsuario` con la nueva ruta `/tareas/{id}`.
- **Dificultad — `TareaServiceTest`:** 4 pruebas nuevas — `tareaSinDificultadQuedaTrivial`, `tareaConDificultadVaciaQuedaTrivial`, `tareaConDificultadIndicadoSeGuarda` y `testModificarTareaConDificultadVaciaQuedaTrivial` (creación con `null`/en blanco y edición en blanco → `"Trivial"`), más el assert de `getDificultad()` añadido a `testModificarTarea`.
- **Dificultad — `TareaWebTest`:** 2 pruebas nuevas — `postNuevaTareaConDificultadLoGuarda` (la dificultad enviada se persiste) y `postEditarTareaSinDificultadQuedaTrivial` (sin param, una tarea `"Alta"` vuelve a `"Trivial"`) — y 5 ampliadas o renombradas: `getFormNuevaTareaIncluyeCamposEstadoYDificultad` (select con los cinco valores), `getFormEditarTareaMuestraEstadoActual` (opción `Alta` preseleccionada), `postEditarTareaModificaEstado` (envía y asertia la dificultad), `getDescripcionTareaMuestraEstado` (muestra `Moderada` con su color `#ffff33`) y `listaTareasMuestraColoresPorEstado` (colores de dificultad `#00ffff` y `#7fff00`).
- **Suite completa:** 276 tests, 0 fallos.

## Limitaciones

- Solo **estado** y **dificultad** están implementados; **duración** y **prioridad** quedan pendientes y se documentarán al completarse, reutilizando el patrón descrito en "Cambios transversales".
- Ni el estado ni la dificultad validan que el valor pertenezca a los valores conocidos: cualquier cadena enviada se persiste tal cual (solo se normaliza `null`/vacío); de facto, la entrada queda limitada por los `<select>` de los formularios.
- La dificultad no aparece en los formularios de equipo (`formNuevaTareaEquipo.html` y `formEditarTareaEquipo.html` solo llevan el título), de modo que las tareas de equipo se crean siempre con `"Trivial"`; `modificarTareaEquipo` solo cambia el título.
- La página de descripción y el listado mostrarán los atributos pendientes (duración, prioridad) cuando se incorporen.
