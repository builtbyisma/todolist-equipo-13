# Aplicación inicial ToDoList

Aplicación ToDoList de la asignatura [MADS](https://cvnet.cpd.ua.es/Guia-Docente/GuiaDocente/Index?wcodest=C203&wcodasi=34037&wlengua=es&scaca=2019-20) usando Spring Boot y plantillas Thymeleaf.

## Enlaces

Enlace al [Tablero Trello](https://trello.com/b/JuJ7HQl6/todolist-mads-equipo-13).

Documentación del proyecto:
- [Práctica 2](doc/practica2.md) · [Práctica 3](doc/practica3.md) · [Práctica 4 (GitFlow y despliegue 1.3.0)](doc/practica4.md) · [Práctica 5 (Sprint 1.4.0)](doc/practica5.md)
- [Lumen · Asistente de IA](doc/lumen-ia.md)
- [Cheatsheet DevOps (Docker, IA, tests Postgres y migraciones)](doc/cheatsheet-devops.md)

## Requisitos

Necesitas tener instalado en tu sistema:

- Java 8

## Tests
Para ejecutar los tests con la base de datos PostgreSQL, arrancamos un contenedor con la base de datos de test:

```
$ docker run -p 5432:5432 --name postgres-test -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads_test postgres:13
```

Y ejecutamos:

```
$ ./mvnw -D spring.profiles.active=postgres test
```

## Ejecución
La base de datos PostgreSQL se ejecuta con un contenedor de Docker. El comando a usar es el siguiente:

```
$ docker run -p 5432:5432 --name postgres-develop -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13
```

Para pararlo:

```
docker container stop postgres-develop
```

Puedes ejecutar la aplicación usando el _goal_ `run` del _plugin_ Maven 
de Spring Boot:

```
$ ./mvnw spring-boot:run 
```   

También puedes generar un `jar` y ejecutarlo:

```
$ ./mvnw package
$ java -jar target/mads-todolist-inicial-0.0.1-SNAPSHOT.jar 
```

Si se quiere ejecutar usando el perfil de Postgres, se usa:

```
$ ./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

También se puede con un JAR

```
$ ./mvnw package
$ java -Dspring.profiles.active=postgres -jar target/*.jar
```

Una vez lanzada la aplicación puedes abrir un navegador y probar la página de inicio:

- [http://localhost:8080/login](http://localhost:8080/login)

## Despliegue con Docker Compose

El archivo `compose.production.yml` ejecuta PostgreSQL 13 y la aplicación con el perfil `postgres-prod`, que valida el esquema sin modificarlo. Requiere Docker Compose, Java y Maven para generar el JAR antes de construir la imagen:

```bash
./mvnw clean package
```

Crea un archivo `.env` en la raíz del proyecto con credenciales propias (no lo compartas ni lo subas al repositorio):

```dotenv
DB_USER=usuario_postgres
DB_PASSWD=elige_una_contrasena_segura
APP_PORT=8080

# Opcional: configuración de IA (Lumen). Por defecto usa Ollama en el host.
# TODOLIST_IA_PROVIDER=openai
# TODOLIST_IA_OPENAI_BASE_URL=https://api.cerebras.ai/v1
# TODOLIST_IA_OPENAI_MODEL=gpt-oss-120b
# GEMINI_API_KEY=tu_api_key
```

```bash
docker compose -f compose.production.yml up -d --build
docker compose -f compose.production.yml ps
docker compose -f compose.production.yml logs -f app
```

La aplicación escucha en `127.0.0.1:8080` por defecto; `APP_PORT` cambia el puerto del anfitrión. PostgreSQL no publica ningún puerto y monta `./backups-locales` en `/mi-host` para copias de seguridad. El volumen `postgres_data` conserva los datos al detener o recrear los contenedores. En una base nueva se carga `sql/schema-1.4.0.sql` una sola vez; en una base existente se deben aplicar las migraciones correspondientes (`sql/schema-1.3.0-1.4.0.sql`) antes de iniciar la nueva versión. Cambiar las credenciales en `.env` no modifica las de una base ya inicializada. Haz copias de seguridad y verifica su restauración antes de cualquier migración; `docker compose down -v` elimina el volumen y sus datos. Para más comandos (tests contra PostgreSQL, backups, proveedores de IA y despliegue clásico con red Docker), consulta [doc/cheatsheet-devops.md](doc/cheatsheet-devops.md).

La aplicación almacena contraseñas de usuarios sin hash. Este despliegue sirve para la demostración local de la práctica; antes de utilizar datos reales o exponerlo a Internet es necesario corregir ese problema y configurar HTTPS y un proxy apropiado.
