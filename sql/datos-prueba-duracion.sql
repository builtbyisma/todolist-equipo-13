-- Datos de prueba para comprobar la columna duracion en la interfaz.
-- Requiere ejecutado antes sql/schema-1.3.0-duracion.sql.
--
-- Forma de ejecución (elegir una):
--   psql -v ON_ERROR_STOP=1 -h localhost -U mads -d mads -f sql/datos-prueba-duracion.sql
--   docker exec -i db-equipo psql -U mads -d mads < sql/datos-prueba-duracion.sql
--
-- Crea 6 tareas del usuario jony@ua que cubren todas las ramas del render:
--   45   -> "45 min"         y barra al 18 %
--   60   -> "1 h 00 min"     y barra al 25 %
--   120  -> "2 h 00 min"     y barra al 50 %
--   240  -> "4 h 00 min"     y barra al 100 % (tope de la escala)
--   300  -> "5 h 00 min"     y barra al 100 % (por encima del tope)
--   0    -> "Sin duración" / "Sin duración estimada", sin barra
BEGIN;

-- Limpieza previa, para poder repetir la ejecución
DELETE FROM public.tareas WHERE titulo LIKE 'PRUEBA DURACION%';

INSERT INTO public.tareas (titulo, estado, dificultad, prioridad, duracion, usuario_id)
SELECT v.titulo, v.estado, v.dificultad, v.prioridad, v.duracion, u.id
FROM (VALUES
        ('PRUEBA DURACION - 45 min',       'Pendiente',   'Moderada', 'Medium',   45),
        ('PRUEBA DURACION - 1 h',          'En progreso', 'Alta',     'High',     60),
        ('PRUEBA DURACION - 2 h',          'Completada',  'Trivial',  'Low',     120),
        ('PRUEBA DURACION - 4 h (tope)',   'Pendiente',   'Alta',     'Critical', 240),
        ('PRUEBA DURACION - 5 h (tope)',   'En progreso', 'Moderada', 'High',    300),
        ('PRUEBA DURACION - sin duracion', 'Pendiente',   'Trivial',  'Low',       0)
     ) AS v(titulo, estado, dificultad, prioridad, duracion)
CROSS JOIN (SELECT id FROM public.usuarios WHERE email = 'jony@ua') AS u;

-- Opcional: reparte duraciones en tareas existentes de jony@ua para que el
-- listado que ya se usa muestre también la barra (ids comprobados en la BD).
UPDATE public.tareas t SET duracion = v.d
FROM (VALUES (18, 10), (19, 45), (20, 0), (21, 90), (22, 15), (23, 180)) AS v(id, d)
WHERE t.id = v.id
  AND t.usuario_id = (SELECT id FROM public.usuarios WHERE email = 'jony@ua');

COMMIT;

-- Para deshacer los datos de prueba:
-- BEGIN;
-- DELETE FROM public.tareas WHERE titulo LIKE 'PRUEBA DURACION%';
-- UPDATE public.tareas SET duracion = 0 WHERE id IN (18, 19, 20, 21, 22, 23);
-- COMMIT;
