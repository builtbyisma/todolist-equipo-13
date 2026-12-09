-- Migración: columnas prioridad (historia 011) y fecha_limite (historia 019)
-- en la tabla tareas
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación
-- (producción usa ddl-auto=validate).
--
-- Forma de ejecución (elegir una):
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.4.0-prioridad-fecha-limite.sql
--   docker exec -i db-equipo psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/schema-1.4.0-prioridad-fecha-limite.sql
--
-- El script es idempotente: si las columnas ya existen, no las vuelve a crear
-- y conserva sus valores.
BEGIN;

-- Las tareas existentes reciben 'Low', el valor por defecto de la aplicación.
ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS prioridad varchar(255);
UPDATE public.tareas SET prioridad = 'Low' WHERE prioridad IS NULL;
ALTER TABLE public.tareas ALTER COLUMN prioridad SET NOT NULL;

-- La fecha límite es opcional.
ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS fecha_limite date;

COMMIT;
