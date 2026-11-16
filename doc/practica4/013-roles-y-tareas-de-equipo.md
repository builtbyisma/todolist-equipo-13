# 013 Roles y tareas de equipo

## Alcance y referencias

Esta historia agrupa tres requisitos relacionados con la colaboración en equipos:

- [Issue #20](https://github.com/isfs2-ua/todolist-equipo-13/issues/20) — roles de propietario, coordinador y colaborador.
- [Issue #24](https://github.com/isfs2-ua/todolist-equipo-13/issues/24) — creación, modificación, eliminación y visibilidad de tareas compartidas.
- [Issue #25](https://github.com/isfs2-ua/todolist-equipo-13/issues/25) — asignación y desasignación de tareas según el rol.

La implementación permite que los miembros consulten las tareas de su equipo, que propietarios y coordinadores creen y modifiquen tareas, y que los colaboradores se asignen o liberen tareas propias. Los permisos se verifican en el servidor además de ocultar las acciones que no corresponden en las vistas.

## Cambios efectivos

### Modelo y persistencia

- `RolEquipo` (`src/main/java/madstodolist/model/RolEquipo.java`) define `PROPIETARIO`, `COORDINADOR` y `COLABORADOR`.
- `EquipoUsuario` (`src/main/java/madstodolist/model/EquipoUsuario.java`) representa la relación entre un usuario y un equipo, con el rol persistido como enum de texto en la columna `rol`, marcada `NOT NULL`.
- `Equipo` (`src/main/java/madstodolist/model/Equipo.java`) mantiene las relaciones de pertenencia. Incorporar un usuario sin indicar rol le asigna `COLABORADOR`; no permite dos propietarios distintos en un equipo.
- `Tarea` (`src/main/java/madstodolist/model/Tarea.java`) puede asociarse a un equipo mediante `equipo_id`, además de al usuario relacionado. `TareaData` transporta el identificador de equipo a las capas web.

### Roles y pertenencia (`EquipoService`, `EquipoController`)

- Al crear un equipo desde la aplicación, su creador queda como `PROPIETARIO`. Al unirse posteriormente, un usuario recibe `COLABORADOR`.
- `EquipoService.asignarRolCoordinador(...)` permite que solo el propietario eleve a coordinador a un miembro; no admite como coordinador al propietario ni a alguien ajeno al equipo.
- `EquipoService.transferirPropiedad(...)` solo puede invocarlo el propietario y el nuevo propietario debe ser miembro. Al transferir, el propietario anterior pasa a `COLABORADOR`.
- `EquipoService.eliminarMiembroDeEquipo(...)` permite al propietario retirar miembros, pero impide eliminar al propietario.
- `GET /equipos/{id}/miembros` muestra los roles. Solo al propietario se le presentan acciones para asignar el rol de coordinador, transferir la propiedad o retirar miembros. Las acciones POST correspondientes vuelven a comprobar los permisos en el servicio.

### Tareas compartidas (`TareaService`, `TareaController`)

- `GET /equipos/{id}/tareas` consulta las tareas del equipo y exige que el usuario autenticado pertenezca a él. Las tareas personales no se mezclan en ese listado: `allTareasUsuario(...)` filtra las que no están asociadas a equipo.
- `GET` y `POST /equipos/{id}/tareas/nueva` permiten crear tareas a propietarios y coordinadores.
- `GET` y `POST /equipos/{id}/tareas/{idTarea}/editar` permiten a esos mismos roles modificar el título. El servicio verifica que la tarea pertenece al equipo indicado.
- `TareaService.eliminarTareaEquipo(...)` comprueba el rol y la pertenencia de la tarea antes de borrarla.
- `POST /equipos/{id}/tareas/{idTarea}/asignar` permite a propietarios y coordinadores asignar una tarea a cualquier miembro o dejarla sin asignar. Un colaborador solo puede asignarse una tarea libre o desasignar la que ya tiene asignada. La cuenta destino debe pertenecer al equipo.
- La vista `listaTareasEquipo.html` muestra responsable y estado de asignación. Ofrece el selector completo a propietarios y coordinadores y las acciones «Asignarme»/«Desasignarme» al colaborador cuando la tarea está libre o le pertenece.
- Las tareas asignadas a un usuario se mantienen asociadas al equipo y no aparecen en su listado personal.

## Decisiones técnicas

- **El rol pertenece a la relación equipo-usuario:** se persiste en `equipo_usuario`, no en `Usuario`, porque una misma persona puede ser propietaria, coordinadora o colaboradora en equipos diferentes.
- **Permisos comprobados en el servicio:** ocultar botones en Thymeleaf mejora la interfaz, pero no protege las rutas frente a peticiones directas. Las operaciones de gestión y asignación verifican nuevamente rol, pertenencia al equipo y relación de la tarea.
- **Separación entre creador y tareas visibles:** las consultas de tareas de equipo se basan en `equipo_id` y requieren membresía. Las consultas de tareas personales excluyen explícitamente las tareas con equipo.
- **Migración de `rol`:** la columna se declara no nula y el esquema usa `spring.jpa.hibernate.ddl-auto=update`. Al añadir una columna `NOT NULL` a una tabla `equipo_usuario` que ya tiene filas, Hibernate puede no crearla por no disponer de un valor para los registros existentes; la migración de la base de datos debe inicializar los roles existentes antes de aplicar la restricción.

## Pruebas

- **`EquipoTest`:** verifica persistencia de relaciones y la regla de un único propietario.
- **`EquipoServiceTest`:** cubre asignación inicial de propietario y colaborador, concesión del rol de coordinador, transferencia de propiedad, restricciones de permisos y persistencia de roles.
- **`TareaServiceTest`:** comprueba creación, consulta aislada por equipo, autorización de miembros, modificación y eliminación, así como las reglas de asignación y desasignación para cada rol. Incluye intentos de asignar a usuarios ajenos y de modificar tareas de otro equipo.
- **`EquipoWebTest`:** verifica que las acciones de roles solo se muestran al propietario y que las operaciones de gestión de miembros y roles rechazan solicitudes no autorizadas.
- **`TareaWebTest`:** cubre listado y formularios de tareas de equipo, permisos de creación y edición, y asignación/desasignación desde la vista, incluidos intentos de modificar asignaciones ajenas mediante peticiones directas.

## Limitaciones

- Aunque el servicio implementa `eliminarTareaEquipo(...)`, no hay una ruta del controlador ni un botón en `listaTareasEquipo.html` que permita eliminar una tarea compartida. Por tanto, la eliminación requerida por el issue #24 no está disponible desde la aplicación web.
- La creación y edición de tareas de equipo solo presentan el título en sus formularios. No ofrecen edición de estado o dificultad, aunque el modelo de tarea contiene esos atributos y el servicio aplica los valores por defecto.
- La operación ordinaria para salir de un equipo (`POST /equipos/{id}/salir`) no contiene una regla específica para el propietario. La transferencia existe, pero el propietario puede abandonar el equipo sin transferir antes su rol, lo que puede dejar al equipo sin propietario.
- Los permisos de asignación están implementados en servicio y controlador; en la vista, el propietario o coordinador puede cambiar el responsable de una tarea con el selector de miembros. El coordinador no gestiona roles de otros usuarios: solo el propietario puede hacerlo.
