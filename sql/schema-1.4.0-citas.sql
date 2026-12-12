-- Migración: tabla citas (historia 021)
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación.
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.4.0-citas.sql
--
-- El script es idempotente: si la tabla ya existe, no la vuelve a crear.
BEGIN;

CREATE TABLE IF NOT EXISTS public.citas (
    id              bigserial PRIMARY KEY,
    remitente_id    bigint NOT NULL
        REFERENCES public.usuarios(id) ON DELETE CASCADE,
    destinatario_id bigint NOT NULL
        REFERENCES public.usuarios(id) ON DELETE CASCADE,
    motivo          varchar(255) NOT NULL,
    fecha_hora      timestamp NOT NULL,
    estado          varchar(255) NOT NULL
);

COMMIT;