--
-- PostgreSQL database dump
--

\restrict nXINpU2VMjdnU13DFcPVVAFmWmcdd9gkluyM5XAtdjCCjKKCFOK6UHX1j8bm0Ku

-- Dumped from database version 13.23 (Debian 13.23-1.pgdg13+1)
-- Dumped by pg_dump version 13.23 (Debian 13.23-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

ALTER TABLE IF EXISTS ONLY public.equipo_usuario DROP CONSTRAINT IF EXISTS fksabsvjgvfuen6hmyg7gn7oq4v;
ALTER TABLE IF EXISTS ONLY public.notificaciones DROP CONSTRAINT IF EXISTS fkrxqukj4ow44h862qlbgl54ij2;
ALTER TABLE IF EXISTS ONLY public.citas DROP CONSTRAINT IF EXISTS fklkbu41421r0mqyrsgma7u7i3k;
ALTER TABLE IF EXISTS ONLY public.subtareas DROP CONSTRAINT IF EXISTS fklcwneak7ckdpnub8lgxv2ehk7;
ALTER TABLE IF EXISTS ONLY public.equipo_usuario DROP CONSTRAINT IF EXISTS fkk4y9gec15ccnirp3r7w29o66p;
ALTER TABLE IF EXISTS ONLY public.citas DROP CONSTRAINT IF EXISTS fkgsmwfk2e3ag7s014xmplfqi4l;
ALTER TABLE IF EXISTS ONLY public.tareas DROP CONSTRAINT IF EXISTS fkdmoaxl7yv4q6vkc9h32wvbddr;
ALTER TABLE IF EXISTS ONLY public.fotos_perfil DROP CONSTRAINT IF EXISTS fkbl377lbg6wdk7gpkb9clwo4rw;
ALTER TABLE IF EXISTS ONLY public.tareas DROP CONSTRAINT IF EXISTS fk7a7bbe0arnbqnrekrryoab7je;
ALTER TABLE IF EXISTS ONLY public.citas DROP CONSTRAINT IF EXISTS fk12vde757kduvpugd8x8eo4uwb;
ALTER TABLE IF EXISTS ONLY public.usuarios DROP CONSTRAINT IF EXISTS usuarios_pkey;
ALTER TABLE IF EXISTS ONLY public.usuarios DROP CONSTRAINT IF EXISTS uk_rjx0vaitkwvqwv9w2jvtsh9bu;
ALTER TABLE IF EXISTS ONLY public.tareas DROP CONSTRAINT IF EXISTS tareas_pkey;
ALTER TABLE IF EXISTS ONLY public.subtareas DROP CONSTRAINT IF EXISTS subtareas_pkey;
ALTER TABLE IF EXISTS ONLY public.notificaciones DROP CONSTRAINT IF EXISTS notificaciones_pkey;
ALTER TABLE IF EXISTS ONLY public.fotos_perfil DROP CONSTRAINT IF EXISTS fotos_perfil_pkey;
ALTER TABLE IF EXISTS ONLY public.equipos DROP CONSTRAINT IF EXISTS equipos_pkey;
ALTER TABLE IF EXISTS ONLY public.equipo_usuario DROP CONSTRAINT IF EXISTS equipo_usuario_pkey;
ALTER TABLE IF EXISTS ONLY public.citas DROP CONSTRAINT IF EXISTS citas_pkey;
ALTER TABLE IF EXISTS public.usuarios ALTER COLUMN id DROP DEFAULT;
ALTER TABLE IF EXISTS public.tareas ALTER COLUMN id DROP DEFAULT;
ALTER TABLE IF EXISTS public.subtareas ALTER COLUMN id DROP DEFAULT;
ALTER TABLE IF EXISTS public.notificaciones ALTER COLUMN id DROP DEFAULT;
ALTER TABLE IF EXISTS public.equipos ALTER COLUMN id DROP DEFAULT;
ALTER TABLE IF EXISTS public.citas ALTER COLUMN id DROP DEFAULT;
DROP SEQUENCE IF EXISTS public.usuarios_id_seq;
DROP TABLE IF EXISTS public.usuarios;
DROP SEQUENCE IF EXISTS public.tareas_id_seq;
DROP TABLE IF EXISTS public.tareas;
DROP SEQUENCE IF EXISTS public.subtareas_id_seq;
DROP TABLE IF EXISTS public.subtareas;
DROP SEQUENCE IF EXISTS public.notificaciones_id_seq;
DROP TABLE IF EXISTS public.notificaciones;
DROP TABLE IF EXISTS public.fotos_perfil;
DROP SEQUENCE IF EXISTS public.equipos_id_seq;
DROP TABLE IF EXISTS public.equipos;
DROP TABLE IF EXISTS public.equipo_usuario;
DROP SEQUENCE IF EXISTS public.citas_id_seq;
DROP TABLE IF EXISTS public.citas;
SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: citas; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.citas (
    id bigint NOT NULL,
    estado character varying(255) NOT NULL,
    fecha_hora timestamp without time zone NOT NULL,
    motivo character varying(255) NOT NULL,
    destinatario_id bigint NOT NULL,
    remitente_id bigint NOT NULL,
    tarea_id bigint
);


--
-- Name: citas_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.citas_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: citas_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.citas_id_seq OWNED BY public.citas.id;


--
-- Name: equipo_usuario; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.equipo_usuario (
    fk_equipo bigint NOT NULL,
    fk_usuario bigint NOT NULL,
    rol character varying(255) NOT NULL
);


--
-- Name: equipos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.equipos (
    id bigint NOT NULL,
    nombre character varying(255)
);


--
-- Name: equipos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.equipos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: equipos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.equipos_id_seq OWNED BY public.equipos.id;


--
-- Name: fotos_perfil; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fotos_perfil (
    usuario_id bigint NOT NULL,
    contenido bytea NOT NULL,
    tipo character varying(255) NOT NULL
);


--
-- Name: notificaciones; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notificaciones (
    id bigint NOT NULL,
    leida boolean NOT NULL,
    mensaje character varying(255) NOT NULL,
    destinatario_id bigint NOT NULL
);


--
-- Name: notificaciones_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.notificaciones_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: notificaciones_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.notificaciones_id_seq OWNED BY public.notificaciones.id;


--
-- Name: subtareas; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.subtareas (
    id bigint NOT NULL,
    completada boolean NOT NULL,
    descripcion character varying(255),
    titulo character varying(255) NOT NULL,
    tarea_id bigint NOT NULL
);


--
-- Name: subtareas_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.subtareas_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: subtareas_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.subtareas_id_seq OWNED BY public.subtareas.id;


--
-- Name: tareas; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tareas (
    id bigint NOT NULL,
    descripcion character varying(2000),
    dificultad character varying(255) NOT NULL,
    duracion integer NOT NULL,
    estado character varying(255) NOT NULL,
    fecha_limite date,
    prioridad character varying(255) NOT NULL,
    titulo character varying(255) NOT NULL,
    equipo_id bigint,
    usuario_id bigint
);


--
-- Name: tareas_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.tareas_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: tareas_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.tareas_id_seq OWNED BY public.tareas.id;


--
-- Name: usuarios; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuarios (
    id bigint NOT NULL,
    administrador boolean,
    bloqueado boolean NOT NULL,
    email character varying(255) NOT NULL,
    fecha_nacimiento date,
    nombre character varying(255),
    password character varying(255)
);


--
-- Name: usuarios_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.usuarios_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: usuarios_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.usuarios_id_seq OWNED BY public.usuarios.id;


--
-- Name: citas id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas ALTER COLUMN id SET DEFAULT nextval('public.citas_id_seq'::regclass);


--
-- Name: equipos id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.equipos ALTER COLUMN id SET DEFAULT nextval('public.equipos_id_seq'::regclass);


--
-- Name: notificaciones id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notificaciones ALTER COLUMN id SET DEFAULT nextval('public.notificaciones_id_seq'::regclass);


--
-- Name: subtareas id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subtareas ALTER COLUMN id SET DEFAULT nextval('public.subtareas_id_seq'::regclass);


--
-- Name: tareas id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tareas ALTER COLUMN id SET DEFAULT nextval('public.tareas_id_seq'::regclass);


--
-- Name: usuarios id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios ALTER COLUMN id SET DEFAULT nextval('public.usuarios_id_seq'::regclass);


--
-- Data for Name: citas; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.citas (id, estado, fecha_hora, motivo, destinatario_id, remitente_id, tarea_id) FROM stdin;
1	PENDIENTE	2026-12-15 11:00:00	Ensayo general de la demo MADS	2	3	\N
2	ACEPTADA	2026-12-14 17:30:00	Revisión de migración 1.4.0 y Docker Hub	4	2	16
3	PENDIENTE	2026-12-16 10:00:00	Sincronización de estilos modo oscuro	2	5	\N
\.


--
-- Data for Name: equipo_usuario; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.equipo_usuario (fk_equipo, fk_usuario, rol) FROM stdin;
1	2	PROPIETARIO
1	3	COORDINADOR
1	4	COLABORADOR
2	3	PROPIETARIO
2	2	COORDINADOR
2	5	COLABORADOR
3	4	PROPIETARIO
3	2	COLABORADOR
3	5	COLABORADOR
\.


--
-- Data for Name: equipos; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.equipos (id, nombre) FROM stdin;
1	Equipo Backend
2	Equipo Frontend
3	Equipo DevOps
\.


--
-- Data for Name: fotos_perfil; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fotos_perfil (usuario_id, contenido, tipo) FROM stdin;
\.


--
-- Data for Name: notificaciones; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.notificaciones (id, leida, mensaje, destinatario_id) FROM stdin;
1	f	Ana García te ha enviado una cita: Ensayo general de la demo MADS	2
2	f	Laura Martín te ha enviado una cita: Sincronización de estilos modo oscuro	2
3	t	Carlos Ruiz ha aceptado tu cita: Revisión de migración 1.4.0 y Docker Hub	2
\.


--
-- Data for Name: subtareas; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.subtareas (id, completada, descripcion, titulo, tarea_id) FROM stdin;
1	t	Incluir evolución de Trello, GitHub y pair programming	Preparar diapositivas de metodología Scrum	1
2	t	Ejecutar backup-demo-1.4.0.sql en db-equipo13	Probar restauración de backup en vivo	1
3	f	Probar creación, recomendación y borrado seguro	Ensayar demo del asistente Lumen	1
4	f	Ajustar a máximo 15 minutos con preguntas	Cronometrar la presentación completa	1
5	t	OneToMany, ManyToOne y MapsId en FotoPerfil	Repasar anotaciones JPA y relaciones	2
6	f	Diferencia entre ddl-auto=update y validate	Revisar perfiles postgres y postgres-prod	2
7	t	Incluir resultados de pruebas y backups	Redactar sección de migración 1.4.0	5
8	t	Guardar instantáneas en doc/capturas-kanban/	Adjuntar capturas de tableros Kanban	5
9	t	Soporte para Cerebras, Gemini, GitHub Models y Groq	Implementar adapter OpenAI-compatible	7
10	t	Evitar borrados accidentales desde el chat	Añadir confirmación en dos pasos al borrar	7
11	f	Verificar respuesta JSON estructurada < 1 s	Probar latencia con Cerebras gpt-oss-120b	7
12	t	pg_dump --clean --if-exists en /mi-host	Hacer backup previo de producción	16
13	f	Validar con ON_ERROR_STOP=1 sin errores	Ejecutar schema-1.3.0-1.4.0.sql	16
14	f	Comprobar HTTP 200 y persistencia de datos	Arrancar contenedor con postgres-prod	16
\.


--
-- Data for Name: tareas; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.tareas (id, descripcion, dificultad, duracion, estado, fecha_limite, prioridad, titulo, equipo_id, usuario_id) FROM stdin;
1	Ensayar los 15 minutos de defensa: metodología Scrum/GitFlow, arquitectura Docker, migración 1.4.0 y demo en vivo con Lumen.	Alta	90	En progreso	2026-12-15	Critical	Preparar presentación final MADS	\N	2
2	Repasar perfiles de Spring, ddl-auto=validate, consultas JPA y pruebas de integración contra PostgreSQL.	Moderada	75	En progreso	2026-12-16	High	Revisar apuntes de Spring Boot y JPA	\N	2
3	Cerrar lista de regalos familiares y confirmar plazos de envío antes del fin de semana.	Baja	45	Pendiente	2026-12-19	Medium	Comprar regalos de Navidad	\N	2
4	Recargar el bono universitario para el próximo cuatrimestre.	Trivial	20	Pendiente	2026-12-22	Low	Renovar abono de transporte	\N	2
5	Subir capturas de Trello/GitHub, actas de pair programming y retrospectiva en doc/practica5.md.	Moderada	60	Completada	2026-12-12	High	Entregar memoria de Práctica 5	\N	2
6	Dar de baja la tarifa anterior tras cambiar de centro deportivo.	Trivial	10	Cancelada	\N	Low	Cancelar suscripción antigua de gimnasio	\N	2
7	Implementar /ia/copiloto/mensaje, generación de descripciones y subtareas con validación de sesión.	Alta	90	En progreso	2026-12-15	High	Diseñar endpoints REST para Lumen IA	1	2
8	Evitar consultas N+1 al listar tareas asignadas y subtareas en el dashboard de equipo.	Moderada	60	Pendiente	2026-12-17	Medium	Optimizar consultas JPA de tareas de equipo	1	2
9	Unificar scripts de duración, prioridad, fecha límite, descripción, fotos de perfil, subtareas y citas.	Alta	45	Completada	2026-12-13	High	Consolidar migración SQL 1.3.0 -> 1.4.0	1	3
10	Verificar todos los tests automatizados con perfil postgres en CI y en local.	Moderada	75	Completada	2026-12-13	Medium	Ampliar tests de integración contra PostgreSQL	1	4
11	Actualizar ejemplos de petición y respuesta en la documentación técnica.	Baja	30	Pendiente	2026-12-21	Low	Documentar contratos JSON de la API	1	\N
12	Revisar filtros de prioridad, etiquetas de equipo y navegación por meses.	Moderada	60	En progreso	2026-12-16	High	Pulir tablero Kanban y vista calendario	2	2
13	Comprobar legibilidad de badges, modales y chat de Lumen en tema oscuro.	Baja	40	Pendiente	2026-12-18	Medium	Ajustar contrastes en modo oscuro	2	2
14	Añadir etiquetas aria y foco visible en botones de generación con IA.	Moderada	50	En progreso	2026-12-19	Medium	Mejorar accesibilidad en formularios	2	5
15	Validar la barra lateral colapsable y el temporizador Pomodoro en pantallas pequeñas.	Baja	35	Completada	2026-12-11	Low	Probar diseño responsive en móvil	2	3
16	Restaurar copia 1.3.0, aplicar schema-1.3.0-1.4.0.sql con ON_ERROR_STOP=1 y arrancar con postgres-prod.	Crítica	60	Pendiente	2026-12-14	Critical	Verificar migración 1.4.0 en producción	3	2
17	Construir etiqueta definitiva isfs2/mads-todolist-equipo13:1.4.0 tras cerrar release-1.4.0.	Moderada	30	Pendiente	2026-12-15	High	Publicar imagen Docker 1.4.0 en Docker Hub	3	4
18	Ejecutar tests contra servicio PostgreSQL 13 en cada push y pull request.	Alta	60	Completada	2026-12-10	High	Configurar pipeline CI en GitHub Actions	3	4
19	Validar montaje /mi-host y restauración de copias de seguridad.	Moderada	45	En progreso	2026-12-17	Medium	Monitorizar logs y backups automáticos	3	5
\.


--
-- Data for Name: usuarios; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.usuarios (id, administrador, bloqueado, email, fecha_nacimiento, nombre, password) FROM stdin;
1	t	f	admin@ua	1995-03-10	Admin MADS	123
2	\N	f	user@ua	2002-05-14	Usuario Demo	123
3	\N	f	ana@ua	2001-11-22	Ana García	123
4	\N	f	carlos@ua	2002-01-30	Carlos Ruiz	123
5	\N	f	laura@ua	2001-08-19	Laura Martín	123
\.


--
-- Name: citas_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.citas_id_seq', 3, true);


--
-- Name: equipos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.equipos_id_seq', 3, true);


--
-- Name: notificaciones_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.notificaciones_id_seq', 3, true);


--
-- Name: subtareas_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.subtareas_id_seq', 14, true);


--
-- Name: tareas_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.tareas_id_seq', 19, true);


--
-- Name: usuarios_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.usuarios_id_seq', 5, true);


--
-- Name: citas citas_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT citas_pkey PRIMARY KEY (id);


--
-- Name: equipo_usuario equipo_usuario_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.equipo_usuario
    ADD CONSTRAINT equipo_usuario_pkey PRIMARY KEY (fk_equipo, fk_usuario);


--
-- Name: equipos equipos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.equipos
    ADD CONSTRAINT equipos_pkey PRIMARY KEY (id);


--
-- Name: fotos_perfil fotos_perfil_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fotos_perfil
    ADD CONSTRAINT fotos_perfil_pkey PRIMARY KEY (usuario_id);


--
-- Name: notificaciones notificaciones_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notificaciones
    ADD CONSTRAINT notificaciones_pkey PRIMARY KEY (id);


--
-- Name: subtareas subtareas_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subtareas
    ADD CONSTRAINT subtareas_pkey PRIMARY KEY (id);


--
-- Name: tareas tareas_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT tareas_pkey PRIMARY KEY (id);


--
-- Name: usuarios uk_rjx0vaitkwvqwv9w2jvtsh9bu; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT uk_rjx0vaitkwvqwv9w2jvtsh9bu UNIQUE (administrador);


--
-- Name: usuarios usuarios_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_pkey PRIMARY KEY (id);


--
-- Name: citas fk12vde757kduvpugd8x8eo4uwb; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT fk12vde757kduvpugd8x8eo4uwb FOREIGN KEY (remitente_id) REFERENCES public.usuarios(id);


--
-- Name: tareas fk7a7bbe0arnbqnrekrryoab7je; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT fk7a7bbe0arnbqnrekrryoab7je FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);


--
-- Name: fotos_perfil fkbl377lbg6wdk7gpkb9clwo4rw; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fotos_perfil
    ADD CONSTRAINT fkbl377lbg6wdk7gpkb9clwo4rw FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: tareas fkdmoaxl7yv4q6vkc9h32wvbddr; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT fkdmoaxl7yv4q6vkc9h32wvbddr FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: citas fkgsmwfk2e3ag7s014xmplfqi4l; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT fkgsmwfk2e3ag7s014xmplfqi4l FOREIGN KEY (tarea_id) REFERENCES public.tareas(id);


--
-- Name: equipo_usuario fkk4y9gec15ccnirp3r7w29o66p; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.equipo_usuario
    ADD CONSTRAINT fkk4y9gec15ccnirp3r7w29o66p FOREIGN KEY (fk_equipo) REFERENCES public.equipos(id);


--
-- Name: subtareas fklcwneak7ckdpnub8lgxv2ehk7; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subtareas
    ADD CONSTRAINT fklcwneak7ckdpnub8lgxv2ehk7 FOREIGN KEY (tarea_id) REFERENCES public.tareas(id);


--
-- Name: citas fklkbu41421r0mqyrsgma7u7i3k; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.citas
    ADD CONSTRAINT fklkbu41421r0mqyrsgma7u7i3k FOREIGN KEY (destinatario_id) REFERENCES public.usuarios(id);


--
-- Name: notificaciones fkrxqukj4ow44h862qlbgl54ij2; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notificaciones
    ADD CONSTRAINT fkrxqukj4ow44h862qlbgl54ij2 FOREIGN KEY (destinatario_id) REFERENCES public.usuarios(id);


--
-- Name: equipo_usuario fksabsvjgvfuen6hmyg7gn7oq4v; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.equipo_usuario
    ADD CONSTRAINT fksabsvjgvfuen6hmyg7gn7oq4v FOREIGN KEY (fk_usuario) REFERENCES public.usuarios(id);


--
-- PostgreSQL database dump complete
--

\unrestrict nXINpU2VMjdnU13DFcPVVAFmWmcdd9gkluyM5XAtdjCCjKKCFOK6UHX1j8bm0Ku

