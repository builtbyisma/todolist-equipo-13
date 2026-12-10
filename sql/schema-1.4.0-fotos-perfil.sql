-- Migración: tabla fotos_perfil (historia 022)
--
-- IMPORTANTE: ejecutar ANTES de arrancar la nueva versión de la aplicación
-- (producción usa ddl-auto=validate).
--
-- Forma de ejecución (elegir una):
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/schema-1.4.0-fotos-perfil.sql
--   docker exec -i db-equipo psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/schema-1.4.0-fotos-perfil.sql
--
-- El script es idempotente: si la tabla ya existe, no la vuelve a crear.
BEGIN;

-- La clave primaria es el propio usuario: como máximo una foto por usuario.
CREATE TABLE IF NOT EXISTS public.fotos_perfil (
    usuario_id bigint PRIMARY KEY
        REFERENCES public.usuarios(id),
    contenido  bytea NOT NULL,
    tipo       varchar(255) NOT NULL
);

COMMIT;
