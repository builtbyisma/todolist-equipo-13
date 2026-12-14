-- Migración consolidada de base de datos: versión 1.3.0 -> 1.4.0
--
-- IMPORTANTE:
-- 1. Hacer siempre una copia de seguridad antes de ejecutar esta migración.
-- 2. Ejecutar ANTES de arrancar la versión 1.4.0 con el perfil postgres-prod
--    (que usa spring.jpa.hibernate.ddl-auto=validate).
--
-- Ejecución recomendada:
--   docker exec -i db-equipo13 psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/schema-1.3.0-1.4.0.sql
--
-- El script es idempotente: se puede aplicar sobre una BD 1.3.0 limpia o sobre
-- una BD que ya tenga alguna de las migraciones parciales de 1.4.0.

BEGIN;

-- 1. Nuevas columnas en public.tareas
-- Duración estimada en minutos (0 por defecto para tareas previas)
ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS duracion integer;
UPDATE public.tareas SET duracion = 0 WHERE duracion IS NULL;
ALTER TABLE public.tareas ALTER COLUMN duracion SET NOT NULL;

-- Prioridad ('Low' por defecto para tareas previas)
ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS prioridad character varying(255);
UPDATE public.tareas SET prioridad = 'Low' WHERE prioridad IS NULL;
ALTER TABLE public.tareas ALTER COLUMN prioridad SET NOT NULL;

-- Fecha límite opcional
ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS fecha_limite date;

-- Descripción opcional (hasta 2000 caracteres)
ALTER TABLE public.tareas ADD COLUMN IF NOT EXISTS descripcion character varying(2000);

-- 2. Nueva tabla public.fotos_perfil (1 foto por usuario, PK compartida con usuarios.id)
CREATE TABLE IF NOT EXISTS public.fotos_perfil (
    usuario_id bigint NOT NULL,
    contenido bytea NOT NULL,
    tipo character varying(255) NOT NULL,
    CONSTRAINT fotos_perfil_pkey PRIMARY KEY (usuario_id),
    CONSTRAINT fkbl377lbg6wdk7gpkb9clwo4rw FOREIGN KEY (usuario_id)
        REFERENCES public.usuarios(id)
);

-- 3. Nueva tabla public.subtareas (relación N:1 con tareas)
CREATE TABLE IF NOT EXISTS public.subtareas (
    id bigserial NOT NULL,
    completada boolean NOT NULL DEFAULT false,
    descripcion character varying(255),
    titulo character varying(255) NOT NULL,
    tarea_id bigint NOT NULL,
    CONSTRAINT subtareas_pkey PRIMARY KEY (id),
    CONSTRAINT fklcwneak7ckdpnub8lgxv2ehk7 FOREIGN KEY (tarea_id)
        REFERENCES public.tareas(id) ON DELETE CASCADE
);

-- 4. Nuevas tablas public.citas y public.notificaciones (historia 021)
CREATE TABLE IF NOT EXISTS public.citas (
    id bigserial NOT NULL,
    remitente_id bigint NOT NULL,
    destinatario_id bigint NOT NULL,
    motivo character varying(255) NOT NULL,
    fecha_hora timestamp without time zone NOT NULL,
    estado character varying(255) NOT NULL,
    tarea_id bigint,
    tarea_remitente_id bigint,
    CONSTRAINT citas_pkey PRIMARY KEY (id),
    CONSTRAINT citas_remitente_id_fkey FOREIGN KEY (remitente_id)
        REFERENCES public.usuarios(id) ON DELETE CASCADE,
    CONSTRAINT citas_destinatario_id_fkey FOREIGN KEY (destinatario_id)
        REFERENCES public.usuarios(id) ON DELETE CASCADE,
    CONSTRAINT citas_tarea_id_fkey FOREIGN KEY (tarea_id),
        REFERENCES public.tareas(id) ON DELETE SET NULL
    CONSTRAINT citas_tarea_remitente_id_fkey FOREIGN KEY (tarea_remitente_id)
        REFERENCES public.tareas(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS public.notificaciones (
    id bigserial NOT NULL,
    destinatario_id bigint NOT NULL,
    mensaje character varying(255) NOT NULL,
    leida boolean NOT NULL DEFAULT false,
    CONSTRAINT notificaciones_pkey PRIMARY KEY (id),
    CONSTRAINT notificaciones_destinatario_id_fkey FOREIGN KEY (destinatario_id)
        REFERENCES public.usuarios(id) ON DELETE CASCADE
);

COMMIT;
