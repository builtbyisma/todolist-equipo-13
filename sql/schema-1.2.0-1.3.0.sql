-- Hacer una copia de seguridad antes de ejecutar con psql -v ON_ERROR_STOP=1.
BEGIN;

ALTER TABLE public.equipo_usuario ADD COLUMN rol varchar(255);
-- La versión 1.2.0 no registraba el creador. El miembro con menor ID es
-- propietario provisional; el equipo debe revisar estas asignaciones.
UPDATE public.equipo_usuario eu SET rol = CASE
    WHEN eu.fk_usuario = (SELECT min(otro.fk_usuario) FROM public.equipo_usuario otro WHERE otro.fk_equipo = eu.fk_equipo)
    THEN 'PROPIETARIO' ELSE 'COLABORADOR' END;
ALTER TABLE public.equipo_usuario ALTER COLUMN rol SET NOT NULL;

ALTER TABLE public.tareas ADD COLUMN dificultad varchar(255);
ALTER TABLE public.tareas ADD COLUMN estado varchar(255);
UPDATE public.tareas SET dificultad = 'Trivial', estado = 'Pendiente';
ALTER TABLE public.tareas ALTER COLUMN dificultad SET NOT NULL;
ALTER TABLE public.tareas ALTER COLUMN estado SET NOT NULL;
ALTER TABLE public.tareas ALTER COLUMN usuario_id DROP NOT NULL;
ALTER TABLE public.tareas ADD COLUMN equipo_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT fk7a7bbe0arnbqnrekrryoab7je
    FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);

COMMIT;
