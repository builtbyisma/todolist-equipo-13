-- Migración: tarea vinculada a la cita también para el remitente (historia 021)
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación.
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.4.0-citas-tarea-remitente.sql
--
-- Idempotente: si la columna ya existe, no hace nada.
BEGIN;

ALTER TABLE public.citas
    ADD COLUMN IF NOT EXISTS tarea_remitente_id bigint;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'citas_tarea_remitente_id_fkey') THEN
        ALTER TABLE public.citas
            ADD CONSTRAINT citas_tarea_remitente_id_fkey FOREIGN KEY (tarea_remitente_id)
            REFERENCES public.tareas(id) ON DELETE SET NULL;
    END IF;
END $$;

COMMIT;