-- Migración: atributo duracion (minutos) en la tabla tareas
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación.
-- Si la columna no existe, hibernate (ddl-auto=update) intentará crearla como
-- "not null" sobre una tabla con filas y el alter fallará.
--
-- Forma de ejecución (elegir una):
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.3.0-duracion.sql
--   docker exec -i db-equipo psql -U mads -d mads < sql/schema-1.3.0-duracion.sql
--
-- El script es idempotente: si la columna ya la creó hibernate, no vuelve a
-- añadirla y solo garantiza los valores y la restricción NOT NULL.
BEGIN;

ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS duracion integer;
UPDATE public.tareas SET duracion = 0 WHERE duracion IS NULL;
ALTER TABLE public.tareas ALTER COLUMN duracion SET NOT NULL;

COMMIT;
