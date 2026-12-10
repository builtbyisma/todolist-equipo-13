-- Migración: columna descripcion en la tabla tareas (issue #136)
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación
-- (producción usa ddl-auto=validate).
--
-- Forma de ejecución (elegir una):
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.4.0-descripcion-tareas.sql
--   docker exec -i db-equipo psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/schema-1.4.0-descripcion-tareas.sql
--
-- El script es idempotente: si la columna ya existe, no la vuelve a crear
-- y conserva sus valores.
BEGIN;

ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS descripcion varchar(2000);

COMMIT;
