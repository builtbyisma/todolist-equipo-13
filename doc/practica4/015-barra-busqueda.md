# 015 Barra de búsqueda

## Alcance y referencias

Esta historia implementa el buscador de tareas en el listado personal del usuario, asociado al [issue #16](https://github.com/isfs2-ua/todolist-equipo-13/issues/16) y desglosado en las tareas técnicas [#17](https://github.com/isfs2-ua/todolist-equipo-13/issues/17) (capas de modelo y servicio, integradas en la [PR #44](https://github.com/isfs2-ua/todolist-equipo-13/pull/44)) y [#18](https://github.com/isfs2-ua/todolist-equipo-13/issues/18) (capas de controlador y vista).

El objetivo funcional permite filtrar las tareas propias del usuario autenticado por coincidencias parciales en el título sin distinguir entre mayúsculas y minúsculas, mostrando un aviso cuando no existen resultados y actualizando el listado dinámicamente sin recargar la página completa.

## Cambios efectivos

### Capa de servicio (`TareaService`)

- Se añadió el método transaccional de solo lectura `buscarTareasUsuario(Long idUsuario, String termino)` en `src/main/java/madstodolist/service/TareaService.java`.
- Valida que la consulta no sea nula (lanzando `TareaServiceException` en caso contrario) y reutiliza `allTareasUsuario(idUsuario)` para garantizar que el usuario exista y que los resultados mantengan el orden por identificador.
- Normaliza el término eliminando espacios exteriores (`trim()`) y comparando en minúsculas con `Locale.ROOT` (`toLowerCase(Locale.ROOT)`), devolviendo todas las tareas del usuario si la cadena queda vacía.

### Capa de controlador (`TareaController`)

- Se amplió `GET /usuarios/{id}/tareas` (`listadoTareas`) en `src/main/java/madstodolist/controller/TareaController.java` para recibir el parámetro opcional `@RequestParam(value = "busqueda", required = false) String busqueda` y la cabecera opcional `@RequestHeader(value = "X-Requested-With", required = false) String requestedWith`.
- Se conserva al inicio la verificación `comprobarUsuarioLogeado(idUsuario)`, devolviendo `HTTP 401 Unauthorized` (`UsuarioNoLogeadoException`) si no hay sesión activa o si el usuario autenticado no coincide con el propietario de la ruta.
- Cuando `busqueda` está presente, delega en `tareaService.buscarTareasUsuario(idUsuario, busqueda)`; cuando es `null`, mantiene `tareaService.allTareasUsuario(idUsuario)`. Expone además el atributo `busqueda` en el `Model`.
- Si la petición incluye `X-Requested-With: XMLHttpRequest`, devuelve únicamente el fragmento Thymeleaf `listaTareas :: contenedorTareas` en lugar de la plantilla completa.

### Capa de vista (`listaTareas.html`)

- Se incorporó el formulario `#formBusquedaTareas` (`GET /usuarios/{id}/tareas`) con el campo `<input type="search" id="busquedaTareas" name="busqueda">` vinculado a `${busqueda}` en `src/main/resources/templates/listaTareas.html`.
- Se definió el contenedor `<div id="contenedorTareas" th:fragment="contenedorTareas">` que agrupa la tabla `#tablaTareas` y el mensaje `<p id="sinResultadosBusqueda" th:if="${#lists.isEmpty(tareas)}">No se encontraron tareas que coincidan con la búsqueda.</p>`.
- Se añadió la función JavaScript `actualizarListadoTareas(urlBase, termino)` que escucha los eventos `input` y `submit` del buscador, realiza una petición `fetch` con la cabecera `X-Requested-With: XMLHttpRequest` al controlador y reemplaza `#contenedorTareas` con el fragmento HTML renderizado por Thymeleaf sin recargar la página.

## Decisiones técnicas

- **Actualización sin recarga mediante fragmentos de Thymeleaf:** en lugar de duplicar la lógica de filtrado o construir nodos HTML desde JavaScript en el cliente, las actualizaciones dinámicas invocan el propio endpoint del controlador con `X-Requested-With: XMLHttpRequest` y sustituyen el fragmento `listaTareas :: contenedorTareas`. De este modo, toda la lógica de negocio, normalización y control de acceso permanece centralizada en el servidor (`TareaController` y `TareaService`).
- **Degradación elegante:** si se accede directamente mediante URL con `?busqueda=...` o se envía el formulario de forma convencional, el controlador devuelve la vista completa con el término conservado en el campo de búsqueda y el listado filtrado.

## Pruebas ejecutadas

- **`TareaServiceTest` (`src/test/java/madstodolist/service/TareaServiceTest.java`):** 10 pruebas unitarias/integración desarrolladas mediante TDD que cubren coincidencia parcial, insensibilidad a mayúsculas/minúsculas, búsqueda sin coincidencias, aislamiento entre tareas de distintos usuarios, consulta vacía, usuario inexistente, orden de múltiples coincidencias, usuario sin tareas, espacios exteriores e intento de búsqueda con consulta nula.
- **`TareaWebTest` (`src/test/java/madstodolist/controller/TareaWebTest.java`):** 9 pruebas web con `MockMvc` para la búsqueda y vista (`listaTareasFiltraPorBusquedaParcial`, `listaTareasFiltraSinDistinguirMayusculas`, `listaTareasConBusquedaVaciaOEspaciosMuestraTodasLasTareas`, `listaTareasConBusquedaExigeUsuarioPropietarioLogeado`, `listaTareasMuestraBarraDeBusqueda`, `listaTareasConservaTerminoBuscadoEnElCampo`, `listaTareasSinCoincidenciasMuestraMensajeInformativo`, `listaTareasPeticionAjaxDevuelveFragmentoActualizadoSinRecarga` y `listaTareasIncluyeActualizacionDinamicaSinRecarga`), sumando un total de 15 pruebas superadas en `TareaWebTest` y 18 en `TareaServiceTest`.

## Limitaciones

- Aunque la descripción original del issue menciona buscar también en la descripción de la tarea, la entidad `Tarea` del proyecto solo dispone de título y estado (no existe un atributo `descripcion` en el modelo), por lo que la búsqueda se aplica exclusivamente sobre el título de la tarea.
