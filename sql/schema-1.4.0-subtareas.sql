-- Migración: tabla subtareas (historia 016)
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación
-- (producción usa ddl-auto=validate).
--
-- Forma de ejecución (elegir una):
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.4.0-subtareas.sql
--   docker exec -i db-equipo psql -U mads -d mads < sql/schema-1.4.0-subtareas.sql
--
-- El script es idempotente: si la tabla ya existe, no la vuelve a crear.
BEGIN;

CREATE TABLE IF NOT EXISTS public.subtareas (
    id          bigserial PRIMARY KEY,
    titulo      varchar(255) NOT NULL,
    descripcion varchar(255),
    completada  boolean NOT NULL DEFAULT false,
    tarea_id    bigint NOT NULL
        REFERENCES public.tareas(id) ON DELETE CASCADE
);

COMMIT;