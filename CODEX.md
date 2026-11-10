# Contexto de trabajo: ToDoList, práctica 4

Referencia para trabajar en este repositorio. Contrastada el 10/11/2026 con el código local, el [enunciado de la práctica 4](https://ccanoe.github.io/apuntes-mads/practicas/parte4-gitflow/) y los [issues de GitHub](https://github.com/isfs2-ua/todolist-equipo-13/issues). El [tablero Trello](https://trello.com/b/JuJ7HQl6/todolist-mads-equipo-13) es la referencia de historias; no se pudieron consultar sus tarjetas. Verificar su numeración y estado antes de asociar una historia a un issue. Los números de issue no son necesariamente números de historia.

## Proyecto y estado observado

- Repositorio: [isfs2-ua/todolist-equipo-13](https://github.com/isfs2-ua/todolist-equipo-13). Consultar Git antes de trabajar.
- Maven declara `es.ua.mads:mads-todolist-isfs2:1.3.0-SNAPSHOT`; comprobar también `about.html` al preparar una versión. El nombre y ruta del JAR del README están desactualizados.
- Java 8, Spring Boot 2.7.14, Spring MVC, Thymeleaf, Spring Data JPA, Hibernate, ModelMapper, H2 y PostgreSQL. No hay frontend independiente ni Spring Security.
- Ya existen registro, inicio y cierre de sesión, tareas personales, administración y bloqueo de usuarios y gestión de equipos. Los detalles de prácticas anteriores están en `doc/practica2.md` y `doc/practica3.md`; sus enlaces a issues del repositorio anterior no identifican los issues de este repositorio.
- `Tarea` tiene título y propietario; en esta copia no tiene descripción, prioridad, dificultad, estado, fecha límite ni subtareas. Tampoco existe un modelo de roles o tareas de equipo. Los issues describen trabajo previsto, no funcionalidad ya terminada.
- El Dockerfile acepta argumentos de aplicación. Existe el perfil `postgres`, pero no `postgres-prod` ni un directorio `sql` con esquemas o migraciones. No se ha comprobado ningún despliegue, imagen publicada, protección de ramas o resultado actual de Actions.

## Estructura y convenciones

`src/main/java/madstodolist` contiene `controller`, `service`, `repository`, `model`, `dto`, `authentication` y `config`; las vistas están en `src/main/resources/templates` y las pruebas correspondientes en `src/test/java/madstodolist`. Mantener la separación controller → service → repository y usar DTO en la capa web. Las relaciones JPA son lazy y `spring.jpa.open-in-view=false`: acceder a ellas y convertir a DTO dentro de una transacción de servicio.

`ManagerUserSession` gestiona la sesión. Los controladores comprueban acceso en servidor; conservar la protección de tareas por propietario y de operaciones administrativas por rol, incluso ante peticiones directas. No exponer contraseñas en vistas o respuestas. La aplicación existente almacena contraseñas sin hashing: no introducir información sensible en documentación, pruebas o copias de seguridad.

## Ejecución y pruebas

```bash
./mvnw spring-boot:run
./mvnw test
./mvnw -Dtest=TareaServiceTest test
./mvnw package
java -jar target/mads-todolist-isfs2-1.3.0-SNAPSHOT.jar
```

Por defecto se usa H2 en memoria con perfil `dev`; las pruebas usan H2 en memoria. Para PostgreSQL, el README describe cómo iniciar PostgreSQL 13 y ejecutar `./mvnw -Dspring.profiles.active=postgres test` o `./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres`. La configuración usa `POSTGRES_HOST`, `POSTGRES_PORT`, `DB_USER` y `DB_PASSWD`; la base de desarrollo se llama `mads` y la de pruebas `mads_test`. Los workflows existentes ejecutan pruebas con Java 8, tanto con H2 como con PostgreSQL. Ejecutar las comprobaciones apropiadas al cambio y registrar resultados reales; no asumir que CI o un despliegue han pasado.

## Trabajo funcional identificado en GitHub

La correspondencia con historias de Trello y el estado de cada issue deben comprobarse antes de comenzar. Las referencias siguientes pertenecen al repositorio actual:

- [Duración](https://github.com/isfs2-ua/todolist-equipo-13/issues/1), [estado](https://github.com/isfs2-ua/todolist-equipo-13/issues/2), [dificultad](https://github.com/isfs2-ua/todolist-equipo-13/issues/3) y [prioridad](https://github.com/isfs2-ua/todolist-equipo-13/issues/4) de tareas; sus tareas técnicas son #8–#15.
- [Búsqueda de tareas](https://github.com/isfs2-ua/todolist-equipo-13/issues/16): coincidencias parciales sin distinguir mayúsculas, actualización del listado sin recarga y respeto de permisos; tareas #17 y #18. El issue menciona descripción, que aún no existe en el modelo: resolver esa dependencia sin inventar que ya está implementada.
- [Perfil propio](https://github.com/isfs2-ua/todolist-equipo-13/issues/19) y [#21](https://github.com/isfs2-ua/todolist-equipo-13/issues/21) describen el mismo objetivo; contrastar cuál se usa. También existen tareas técnicas #22 y #38–#40 sobre datos de usuario.
- [Roles de equipo](https://github.com/isfs2-ua/todolist-equipo-13/issues/20), [subtareas](https://github.com/isfs2-ua/todolist-equipo-13/issues/23), [tareas de equipo](https://github.com/isfs2-ua/todolist-equipo-13/issues/24) y [asignación de tareas](https://github.com/isfs2-ua/todolist-equipo-13/issues/25), con tareas técnicas #26–#35. Los permisos de propietario, coordinador y colaborador requieren verificaciones en servidor.
- [Configuración de imagen Docker](https://github.com/isfs2-ua/todolist-equipo-13/issues/5): contrastar el issue y su PR con el código y la imagen antes de dar por verificado el despliegue.

Los issues técnicos indican TDD en modelo y servicios para las nuevas funciones; desarrollar incrementalmente con pruebas de reglas y persistencia, y comprobar también las rutas, formularios y permisos que cambien.

## Flujo y entrega de la práctica 4

El enunciado pide asignar responsable al pasar un issue a trabajo, compartir su rama, abrir PR y obtener al menos una revisión de otra persona antes de integrar. Para el desarrollo GitFlow, las ramas de funcionalidad parten de `develop` y se integran en `develop` mediante PR; `main` representa las versiones publicadas. Comprobar la configuración real de protección y CI, sin confundirla con el requisito.

Para la release 1.3.0, el enunciado pide una rama desde `develop`, actualizar versión y fecha, generar `sql/schema-1.3.0.sql`, comparar con `sql/schema-1.2.0.sql` y crear `sql/schema-1.2.0-1.3.0.sql`. Hay que probar copia, restauración y migración conservando datos, ejecutar con el perfil `postgres-prod` y `spring.jpa.hibernate.ddl-auto=validate`, integrar la release en `main` y `develop`, etiquetar y publicar la release y la imagen Docker. El enunciado también pide un esquema inicial y una copia de seguridad de prueba; evitar subir datos reales o credenciales. Estas actividades están pendientes de comprobación o ejecución, no se consideran realizadas por figurar aquí.

## Documentación de historias

Guardar la documentación técnica de cada historia trabajada en `doc/practica4/`, en un Markdown propio cuyo título H1 sea `# <número de historia> <título de la historia>`, usando el número y título verificados en Trello. Documentar alcance, cambios efectivos, decisiones, pruebas ejecutadas y limitaciones, con enlaces a issues o PR cuando existan. No crear historias ficticias ni presentar planes como código implementado.

El enunciado además exige `doc/practica4.md` con cambios técnicos, detalles del despliegue, esquemas 1.2.0 y 1.3.0, migración y URL de la imagen Docker. Mantener esa entrega cuando se disponga de evidencias y enlazar desde ella los documentos de historias en `doc/practica4/`; no inventar datos de producción ni una URL de imagen.
