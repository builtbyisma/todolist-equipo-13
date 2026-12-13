# Práctica 5: Iteraciones Scrum, despliegue y migración 1.4.0

Documentación del sprint de la versión `1.4.0` de **ToDoList (Equipo 13)** siguiendo la metodología Scrum + GitFlow y la arquitectura de despliegue en producción con PostgreSQL y Docker.

---

## 1. Funcionalidades introducidas en la versión `1.4.0`

Sobre la base de `1.3.0`, el equipo ha integrado en `develop` mediante ramas de feature y pull requests revisados:

- **Atributos ampliados en tareas**: prioridad (`Low`, `Medium`, `High`, `Critical`), duración estimada en minutos, fecha límite opcional y descripción detallada (hasta 2000 caracteres).
- **Subtareas**: creación, edición, marcado de completado y barra de progreso vinculada a cada tarea.
- **Vistas alternativas**: vista de calendario mensual y vista de tablero estilo Kanban/Trello con columnas por estado.
- **Equipos avanzados**: asignación de tareas de equipo a miembros concretos y dashboard de métricas del equipo.
- **Fotos de perfil personalizables**: subida y visualización de avatar por usuario almacenado en la tabla independiente `fotos_perfil` (límite 2 MB).
- **Temporizador Pomodoro**: sesiones de enfoque/descanso integradas en la aplicación.
- **Citas y notificaciones entre usuarios**: envío de citas con motivo y fecha/hora, aceptación (con creación automática de tarea vinculada), rechazo/cancelación y bandeja de notificaciones.
- **Lumen (Asistente de IA generativa)**: chat conversacional para crear/planificar tareas, recomendar prioridades, cambiar estados y eliminar tareas con confirmación en dos pasos, además de generación asistida de descripciones y subtareas. Ver documentación completa en [lumen-ia.md](lumen-ia.md).

---

## 2. Base de datos y migración `1.3.0 -> 1.4.0`

### 2.1. Artefactos SQL

- [Esquema 1.3.0](../sql/schema-1.3.0.sql)
- [Esquema 1.4.0](../sql/schema-1.4.0.sql) (generado con PostgreSQL 13 desde el estado actual de `develop`)
- [Migración consolidada 1.3.0 a 1.4.0](../sql/schema-1.3.0-1.4.0.sql) (idempotente y transaccional)
- [Copia de seguridad ficticia pre-migración (1.3.0)](../sql/backup-prueba-1.3.0.sql)
- [Copia de seguridad ficticia post-migración (1.4.0)](../sql/backup-prueba-1.4.0.sql)
- [Copia de seguridad para demo en vivo (1.4.0)](../sql/backup-demo-1.4.0.sql)

### 2.2. Resumen de cambios de esquema

1. **Tabla `public.tareas`**:
   - `duracion integer NOT NULL` (las filas previas reciben `0`).
   - `prioridad varchar(255) NOT NULL` (las filas previas reciben `'Low'`).
   - `fecha_limite date` (opcional).
   - `descripcion varchar(2000)` (opcional).
2. **Nueva tabla `public.fotos_perfil`**: clave primaria compartida `usuario_id` con clave foránea a `public.usuarios(id)`, columnas `contenido bytea NOT NULL` y `tipo varchar(255) NOT NULL`.
3. **Nueva tabla `public.subtareas`**: `id bigserial PRIMARY KEY`, `titulo varchar(255) NOT NULL`, `descripcion varchar(255)`, `completada boolean NOT NULL DEFAULT false` y `tarea_id bigint NOT NULL REFERENCES public.tareas(id) ON DELETE CASCADE`.
4. **Nuevas tablas `public.citas` y `public.notificaciones`**: citas entre usuarios (`remitente_id`, `destinatario_id`, `motivo`, `fecha_hora`, `estado`, `tarea_id` opcional) y notificaciones por usuario (`destinatario_id`, `mensaje`, `leida`).

### 2.3. Verificación realizada

- Se restauró `sql/backup-prueba-1.3.0.sql` en una base PostgreSQL 13 vacía.
- Se ejecutó `sql/schema-1.3.0-1.4.0.sql` dos veces seguidas con `psql -v ON_ERROR_STOP=1` verificando su idempotencia y ausencia de errores.
- Se arrancó la aplicación con el perfil `postgres-prod` (`spring.jpa.hibernate.ddl-auto=validate`), validando el esquema migrado y respondiendo `HTTP 200` en `/login` manteniendo intactos los datos anteriores.
- Se añadieron datos propios de la versión `1.4.0` (tarea con descripción/prioridad/duración/fecha límite y subtareas) y se generó [backup-prueba-1.4.0.sql](../sql/backup-prueba-1.4.0.sql).
- **Tests contra PostgreSQL 13**: `./mvnw test -Dspring.profiles.active=postgres` pasó con **534 tests ejecutados, 0 fallos, 0 errores y 0 omitidos** (Java 17).

---

## 3. Despliegue en producción y Docker

La guía detallada de comandos (contenedores en red `network-equipo13`, `compose.production.yml`, variables de entorno de IA para Lumen, tests contra PostgreSQL y copias/migraciones) está centralizada en [cheatsheet-devops.md](cheatsheet-devops.md).

- **Perfil de producción**: `postgres-prod` (`ddl-auto=validate`, `spring.h2.console.enabled=false`).
- **Docker Compose**: [compose.production.yml](../compose.production.yml) actualizado a `sql/schema-1.4.0.sql`, montaje `./backups-locales:/mi-host` y soporte de variables de entorno de IA (`TODOLIST_IA_*`, `GEMINI_API_KEY`, `GEMINI_MODEL`) + `host.docker.internal` para Ollama en Linux.
- **Imagen Docker Hub**: `https://hub.docker.com/r/isfs2/mads-todolist-equipo13` (etiqueta definitiva `1.4.0` pendiente de publicar al cerrar la rama `release-1.4.0`).

---

## 4. Seguimiento del sprint (Trello, GitHub, Pair Programming y Retrospectiva)

### 4.1. Evolución de los tableros Kanban (4 instantáneas requeridas)

- **Tablero Trello**: [Tablero del Equipo 13](https://trello.com/b/JuJ7HQl6/todolist-mads-equipo-13)
  1. `2026-12-02`: ![Trello 2026-12-02](capturas-kanban/trello/2026-12-02.png)
  2. `2026-12-09`: ![Trello 2026-12-09](capturas-kanban/trello/2026-12-09.png)
  3. *(Pendiente: añadir 3ª captura con fecha antes del cierre del sprint)*
  4. *(Pendiente: añadir 4ª captura final con fecha tras completar las historias)*

- **Tablero GitHub Issues**:
  1. `2026-12-02`: ![GitHub 2026-12-02](capturas-kanban/github/2026-12-02.png)
  2. `2026-12-09`: ![GitHub 2026-12-09](capturas-kanban/github/2026-12-09.png)
  3. *(Pendiente: añadir 3ª captura con fecha)*
  4. *(Pendiente: añadir 4ª captura final con fecha)*

### 4.2. Sesiones de Pair Programming *(rellenar actas del equipo)*
Estas sesiones han sido efectuadas telemáticamente, mediante el uso de una aplicación externa, en este caso, Discord. 
#### **Sesión 1** — Fecha: `05/12/2026` · Duración: `80 min (4 turnos de 20 min)`

  - **Primer turno**
    - Pareja 1 :
      - **Tarea**: [Vistas de los atributos de las tareas de equipo](https://github.com/builtbyisma/todolist-equipo-13/issues/78)
      - **Conductor**: Alejandro Montoya
      - **Navegador**: Alejandro Martin
    - Pareja 2:
      - **Tarea**: [Modelo y servicio vista de calendario](https://github.com/builtbyisma/todolist-equipo-13/issues/113)
      - **Conductor**: Jonathan Villacís
      - **Navegador**: Ismael Sánchez

  - **Segundo turno**
    - Pareja 1 :
      - **Tarea**: [Crear el modelo de subtarea con titulo, descripcion, estado y relacion con la tarea principal](https://github.com/builtbyisma/todolist-equipo-13/issues/84)
      - **Conductor**: Alejandro Martin
      - **Navegador**: Alejandro Montoya
    - Pareja 2:
      - **Tarea**: [Modelo y servicio tareas de equipo asignadas visibles desde la vista de usuario](https://github.com/builtbyisma/todolist-equipo-13/issues/127)
      - **Conductor**: Ismael Sánchez
      - **Navegador**: Jonathan Villacís

  - **Tercer turno**
    - Pareja 1 :
      - **Tarea**: [Controlador y vista de calendario de tareas](https://github.com/builtbyisma/todolist-equipo-13/issues/114)
      - **Conductor**: Jonathan Villacís
      - **Navegador**: Alejandro Montoya
    - Pareja 2:
      - **Tarea**: [Implementar las operaciones de creacion, edicion, eliminacion y cambio de estado](https://github.com/builtbyisma/todolist-equipo-13/issues/85)
      - **Conductor**: Alejandro Martín
      - **Navegador**: Ismael Sánchez

  - **Cuarto turno**
    - Pareja 1 :
      - **Tarea**: [Modelo y servicio crear la lógica del temporizador](https://github.com/builtbyisma/todolist-equipo-13/issues/89)
      - **Conductor**: Alejandro Montoya
      - **Navegador**: Ismael Sánchez
    - Pareja 2:
      - **Tarea**: [Servicio y modelo fotos de perfil personalizables](https://github.com/builtbyisma/todolist-equipo-13/issues/131)
      - **Conductor**: Jonathan Villacís
      - **Navegador**: Alejandro Martin

    #### Desarrollo por turnos 
    El desarrollo en general ha ido bien para ser nuestra primera vez utilizando esta técnica de desarrollo software. Hemos podido apoyarnos entre todos y en todas las sesiones los navegadores han ayudado positivamente al conductor, sobre todo a la hora de errores que el propio conductor no ha podido percibir, a su vez, todos hemos dado implementaciones de test nuevas para el correcto funcionamiento de esta.

#### **Sesión 2** — Fecha: `09/12/2026` · Duración: `80 min (4 turnos de 20 min)`
  
  - **Primer turno**
    - Pareja 1 :
      - **Tarea**: [Controlador y vista incorporar un apartado específico para acceder al temporizador pomodoro](https://github.com/builtbyisma/todolist-equipo-13/issues/94)
      - **Conductor**: Alejandro Montoya
      - **Navegador**: Jonathan Villacís
    - Pareja 2:
      - **Tarea**: [Servicio y modelo fotos de perfil personalizables](https://github.com/builtbyisma/todolist-equipo-13/issues/131)
      - **Conductor**: Alejandro Martín
      - **Navegador**: Ismael Sánchez

  - **Segundo turno**
    - Pareja 1 :
      - **Tarea**: [Model y servicio tareas de equipo asignadas visibles desde la vista de usuario](https://github.com/builtbyisma/todolist-equipo-13/issues/127)
      - **Conductor**: Ismael Sánchez
      - **Navegador**: Alejandro Montoya
    - Pareja 2:
      - **Tarea**: [Modelo y servicio servicio de resumen de tareas del equipo](https://github.com/builtbyisma/todolist-equipo-13/issues/149)
      - **Conductor**: Alejandro Martin
      - **Navegador**: Jonathan Villacís

  - **Tercer turno**
    - Pareja 1 :
      - **Tarea**: [Controlador y vista incorporar un apartado específico para acceder al temporizador pomodoro](https://github.com/builtbyisma/todolist-equipo-13/issues/94)
      - **Conductor**: Alejandro Montoya
      - **Navegador**: Alejandro Martin
    - Pareja 2:
      - **Tarea**: [Controlador y vista tareas de equipo asignadas visibles desde la vista de usuario](https://github.com/builtbyisma/todolist-equipo-13/issues/128)
      - **Conductor**: Ismael Sánchez
      - **Navegador**: Jonathan Villacís

  - **Cuarto turno**
    - Pareja 1 :
      - **Tarea**: [Controlador y vista controlador y vista del dashboard](https://github.com/builtbyisma/todolist-equipo-13/issues/150)
      - **Conductor**: Alejandro Martin
      - **Navegador**: Alejandro Montoya
    - Pareja 2:
      - **Tarea**: [Controlador y vista fotos de perfil personalizables](https://github.com/builtbyisma/todolist-equipo-13/issues/132)
      - **Conductor**: Jonathan Villacís
      - **Navegador**: Ismael Sánchez
    #### Desarrollo por turnos
    Esta segunda sesión ya hemos estado en todas las combinaciones posibles, como era de esperar, en esta sesión ha sido mucho más ágil todo el desarrollo y la comunicación.

#### Conclusiones
  Todos hemos estado 4 veces en ambos roles, y hemos puesto en común nuestras ideas. Nos parece una buena forma de desarrollar software, porque cuando estamos programando no nos percatamos de la cantidad de fallos que podemos cometer, creando así una bola de nieve que va aumentando. De esta forma podemos prevenir muchos más fallos y evitar cometer tantos errores a la hora de programar. 

### 4.3. Retrospectiva del sprint *(rellenar acta del equipo)*

- **Fecha y duración**: `DD/MM/2026` · `XX min`
- **Qué ha funcionado bien**: *(completar)*
- **Qué ha funcionado regular / acciones de mejora**: *(completar)*
