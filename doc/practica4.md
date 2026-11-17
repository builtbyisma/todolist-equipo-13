# Práctica 4: despliegue y migración

La imagen de prueba se ha construido desde `develop` en el commit `4acc626`, con el perfil de producción añadido en el espacio de trabajo. Su versión sigue siendo `1.3.0-SNAPSHOT`; no representa todavía una release etiquetada.

Los cambios de la aplicación incluyen atributos de estado y dificultad en tareas, búsqueda, roles en equipos y asignación de tareas a equipos. La documentación técnica disponible está en [practica4/](practica4/).

## Base de datos

- [Esquema 1.2.0](../sql/schema-1.2.0.sql), generado con la imagen local `isfs2/mads-todolist:1.2.0`.
- [Esquema 1.3.0-SNAPSHOT](../sql/schema-1.3.0.sql), generado con la imagen construida desde `develop`.
- [Migración 1.2.0 a 1.3.0-SNAPSHOT](../sql/schema-1.2.0-1.3.0.sql).
- [Copia ficticia 1.2.0](../sql/backup-prueba-1.2.0.sql) y [copia ficticia migrada](../sql/backup-prueba-1.3.0.sql). No contienen datos reales.

La migración conserva los datos, asigna a las tareas anteriores estado `Pendiente` y dificultad `Trivial`, y añade el vínculo opcional con equipo. Como la versión anterior no registraba el creador, el miembro con menor ID queda como propietario provisional de cada equipo y el resto como colaboradores. Revisar esas asignaciones y los equipos sin miembros antes de usar la migración con datos reales.

Se restauró la copia 1.2.0 en una base aislada, se ejecutó la migración con `ON_ERROR_STOP` y se comprobó que permanecían la tarea, el usuario y la pertenencia al equipo. La imagen actual arrancó con `postgres-prod`, validó el esquema migrado y respondió HTTP 200 en `/login`. Las 313 pruebas Maven pasaron con Java 17.

## Despliegue local

El despliegue de la práctica usa la red Docker `network-equipo13`, el contenedor `db-equipo13`, el volumen persistente `todolist-equipo13-postgres` y `app-equipo13`. La base nueva se inicializó con el esquema 1.3.0-SNAPSHOT y la aplicación usa `postgres-prod` con `ddl-auto=validate`. Se accede desde este ordenador en http://localhost:8080/login.

El directorio local `backups-locales/` está montado en `/mi-host` del contenedor PostgreSQL, según el esquema de la práctica. Es un directorio compartido para copias y scripts; los archivos activos de PostgreSQL permanecen en el volumen Docker. `backups-locales/` está excluido de Git para no subir datos de la base accidentalmente.

La configuración inicial de la práctica utiliza el usuario y contraseña `mads`. La aplicación almacena contraseñas de usuarios sin hash; este despliegue es apropiado únicamente para la demostración local de la práctica y no debe exponerse a Internet ni usarse con datos reales sin corregirlo.

Para hacer una copia de la base en el ordenador:

```bash
docker exec db-equipo13 sh -c 'pg_dump -U mads --clean --if-exists mads > /mi-host/backup.sql'
```

Para restaurarla en una base vacía o de prueba, tras verificar su destino:

```bash
docker exec db-equipo13 sh -c 'psql -v ON_ERROR_STOP=1 -U mads -d mads < /mi-host/backup.sql'
```

La imagen snapshot está publicada en [Docker Hub](https://hub.docker.com/r/isfs2/mads-todolist-equipo13), con etiqueta `1.3.0-snapshot` y digest `sha256:f88056e159fb5f6c06d15024f9bf597ff820b6f5157a8984a326a5dfeb6b6e1e`. Se ha creado la rama local `release-1.3.0`; quedan pendientes preparar la versión definitiva y los PR de release, revisión del equipo, integración en `main` y `develop`, etiqueta y release 1.3.0, además de comprobar GitHub Actions y publicar la imagen de release.
