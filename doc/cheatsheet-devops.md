# Cheatsheet DevOps · ToDoList Equipo 13

Guía rápida de comandos para despliegue con Docker, configuración de variables de entorno de IA (**Lumen**), ejecución de tests contra **PostgreSQL** (sin H2), gestión de backups/migraciones y publicación de la release `1.4.0` siguiendo la arquitectura de las prácticas MADS (GitFlow + Scrum).

---

## 1. Arquitectura de despliegue (referencia MADS)

- **Dos contenedores en red compartida** (`network-equipo13`):
  - **Base de datos (`db-equipo13`)**: imagen `postgres:13` con alias de red `postgres`, volumen persistente `todolist-equipo13-postgres` y carpeta compartida `backups-locales/` montada en `/mi-host`.
  - **Aplicación (`app-equipo13`)**: imagen `isfs2/mads-todolist-equipo13:<version>` construida sobre `eclipse-temurin:8-jdk-alpine`, ejecutada con el perfil `postgres-prod` (`spring.jpa.hibernate.ddl-auto=validate` y consola H2 deshabilitada).
- **Flujo GitFlow**:
  - Ramas de trabajo/documentación salen de `develop` y se integran en `develop` mediante PR con al menos 1 revisor.
  - La release final sale de `develop` en `release-1.4.0`, se integra por PR en `main` (con etiqueta/release `1.4.0`) y se vuelve a mezclar en `develop`.

---

## 2. Tests contra PostgreSQL (NO H2)

El perfil `postgres` de test (`src/test/resources/application-postgres.properties`) apunta a la base de datos `mads_test` en `localhost:5432` (igual que `.github/workflows/integration-tests.yml`).

### 2.1. Arrancar contenedor temporal de PostgreSQL para tests

```bash
docker run -d --rm \
  -p 5432:5432 \
  --name postgres-test \
  -e POSTGRES_USER=mads \
  -e POSTGRES_PASSWORD=mads \
  -e POSTGRES_DB=mads_test \
  postgres:13
```

Comprobar que Postgres está listo:

```bash
docker exec postgres-test pg_isready -U mads -d mads_test
```

### 2.2. Ejecutar los tests con Maven contra PostgreSQL

```bash
# Suite completa contra PostgreSQL
./mvnw test -Dspring.profiles.active=postgres

# Ejecutar clases concretas contra PostgreSQL (ejemplo: Lumen IA)
./mvnw test -Dspring.profiles.active=postgres -Dtest=IaServiceTest,IaWebTest
```

> **Si el puerto 5432 está ocupado** (por otro contenedor o Postgres local), levanta el contenedor en otro puerto y pásalo a Maven:
> ```bash
> docker run -d --rm -p 5433:5432 --name postgres-test \
>   -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads_test postgres:13
> ./mvnw test -Dspring.profiles.active=postgres -DPOSTGRES_PORT=5433
> ```

### 2.3. Parar el contenedor de tests

```bash
docker stop postgres-test
```

---

## 3. Empaquetado y construcción de la imagen Docker

```bash
# 1. Compilar y generar target/*.jar (puedes añadir -DskipTests si ya los pasaste contra Postgres)
./mvnw clean package

# 2. Construir imagen Docker (snapshot o release)
docker build -t isfs2/mads-todolist-equipo13:1.4.0-snapshot .
# Para la release definitiva:
docker build -t isfs2/mads-todolist-equipo13:1.4.0 .
```

Subir la imagen a Docker Hub:

```bash
docker login
docker push isfs2/mads-todolist-equipo13:1.4.0
```

---

## 4. Arrancar la aplicación con Docker

### Opción A · Arquitectura clásica MADS (red Docker + carpeta compartida + Cerebras)

Bloque completo listo para copiar y pegar (red `network-equipo13`, PostgreSQL 13 con carpeta compartida `/mi-host`, inicialización del esquema `1.4.0` si la BD es nueva, y aplicación con `postgres-prod` + **Cerebras**):

```bash
# 1. Crear red Docker (solo la primera vez)
docker network create network-equipo13

# 2. Arrancar PostgreSQL 13 con volumen persistente y carpeta compartida /mi-host
mkdir -p backups-locales
docker run -d \
  --network network-equipo13 \
  --network-alias postgres \
  -v "${PWD}/backups-locales:/mi-host" \
  -v todolist-equipo13-postgres:/var/lib/postgresql/data \
  --name db-equipo13 \
  -e POSTGRES_USER=mads \
  -e POSTGRES_PASSWORD=mads \
  -e POSTGRES_DB=mads \
  postgres:13

# 3. (Solo si la BD está vacía) Esperar a Postgres y cargar el esquema 1.4.0
until docker exec db-equipo13 pg_isready -U mads -d mads >/dev/null 2>&1; do sleep 1; done
docker exec -i db-equipo13 psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/schema-1.4.0.sql

# 4. Arrancar la aplicación en modo producción (ddl-auto=validate) conectada a Cerebras
docker run -d --rm \
  --network network-equipo13 \
  -p 8080:8080 \
  --name app-equipo13 \
  -e TODOLIST_IA_PROVIDER=openai \
  -e TODOLIST_IA_OPENAI_BASE_URL="https://api.cerebras.ai/v1" \
  -e TODOLIST_IA_OPENAI_MODEL="gpt-oss-120b" \
  -e GEMINI_API_KEY="tu_api_key_cerebras" \
  isfs2/mads-todolist-equipo13:1.4.0-snapshot \
  --spring.profiles.active=postgres-prod \
  --POSTGRES_HOST=postgres
```

> Si la BD ya tenía datos de `1.3.0`, sustituye el paso 3 por la migración (`sql/schema-1.3.0-1.4.0.sql`). Para la release final, cambia la etiqueta de la imagen a `:1.4.0`. Si quieres arrancarla sin configurar IA cloud (usando Ollama por defecto), simplemente omite las 4 líneas `-e TODOLIST_IA_*` / `-e GEMINI_API_KEY`.

Comandos útiles de control:

```bash
docker logs -f app-equipo13
docker stop app-equipo13
docker stop db-equipo13 && docker start db-equipo13
```

### Opción B · Docker Compose (`compose.production.yml`)

Crea un archivo `.env` en la raíz del proyecto (no subir a Git):

```dotenv
DB_USER=mads
DB_PASSWD=tu_contrasena_segura
APP_PORT=8080
```

Arrancar, consultar estado/logs y detener:

```bash
./mvnw clean package
docker compose -f compose.production.yml up -d --build
docker compose -f compose.production.yml ps
docker compose -f compose.production.yml logs -f app

# Detener conservando datos
docker compose -f compose.production.yml down

# ¡CUIDADO! Elimina también el volumen postgres_data y todos los datos:
# docker compose -f compose.production.yml down -v
```

> `compose.production.yml` ya inicializa bases nuevas con `sql/schema-1.4.0.sql`, monta `./backups-locales:/mi-host` y reenvía las variables de entorno de IA (`TODOLIST_IA_*`, `GEMINI_API_KEY`, `GEMINI_MODEL`) con `host.docker.internal` habilitado para Ollama en Linux.

### Ejecución local sin contenedor de app (Spring Boot + Postgres en Docker)

```bash
# Levantar Postgres de desarrollo expuesto en 5432
docker run -d -p 5432:5432 --name postgres-develop \
  -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13

# Con ddl-auto=update (desarrollo / generar esquema)
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres

# Con ddl-auto=validate (simular producción en local)
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres-prod
```

---

## 5. Variables de entorno para IA (Lumen)

> **Seguridad**: nunca escribas claves API reales en `application.properties` ni las subas al repositorio. Pásalas siempre por variables de entorno o archivo `.env` ignorado por Git.

| Variable de entorno | Valor por defecto | Descripción |
| :--- | :--- | :--- |
| `TODOLIST_IA_PROVIDER` | `ollama` | Proveedor activo: `ollama`, `gemini` u `openai` (compatible OpenAI). |
| `TODOLIST_IA_OLLAMA_BASE_URL` | `http://localhost:11434` | URL del servidor Ollama local. |
| `TODOLIST_IA_OLLAMA_MODEL` | `granite4:3b` | Modelo local en Ollama (alternativa ligera: `qwen2.5:1.5b`). |
| `TODOLIST_IA_OLLAMA_THINK` | `false` | Desactiva razonamiento extendido para bajar latencia en CPU. |
| `TODOLIST_IA_OPENAI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta/openai` | Endpoint base para proveedores compatibles con OpenAI. |
| `TODOLIST_IA_OPENAI_MODEL` | `${GEMINI_MODEL:gemini-flash-latest}` | Nombre del modelo cloud. |
| `GEMINI_API_KEY` | *(vacío)* | API key / token Bearer usado por el proveedor cloud (`gemini` u `openai`). |
| `GEMINI_MODEL` | `gemini-flash-latest` | Atajo para cambiar el modelo de Google Gemini. |

### 5.1. Arrancar Docker con proveedor cloud (ejemplo Cerebras — recomendado para demos)

```bash
docker run -d --rm \
  --network network-equipo13 \
  -p 8080:8080 \
  --name app-equipo13 \
  -e TODOLIST_IA_PROVIDER=openai \
  -e TODOLIST_IA_OPENAI_BASE_URL="https://api.cerebras.ai/v1" \
  -e TODOLIST_IA_OPENAI_MODEL="gpt-oss-120b" \
  -e GEMINI_API_KEY="tu_api_key_cerebras" \
  isfs2/mads-todolist-equipo13:1.4.0 \
  --spring.profiles.active=postgres-prod \
  --POSTGRES_HOST=postgres
```

### 5.2. Otros proveedores cloud (añadir como `-e` en `docker run` o prefijo en `./mvnw spring-boot:run`)

```bash
# Google Gemini
TODOLIST_IA_PROVIDER=gemini \
GEMINI_API_KEY="tu_api_key_gemini" \
GEMINI_MODEL="gemini-flash-latest"

# GitHub Models (PAT con permiso Models: read)
TODOLIST_IA_PROVIDER=openai \
TODOLIST_IA_OPENAI_BASE_URL="https://models.github.ai/inference" \
TODOLIST_IA_OPENAI_MODEL="openai/gpt-4o-mini" \
GEMINI_API_KEY="tu_token_github"

# Groq
TODOLIST_IA_PROVIDER=openai \
TODOLIST_IA_OPENAI_BASE_URL="https://api.groq.com/openai/v1" \
TODOLIST_IA_OPENAI_MODEL="llama-3.3-70b-versatile" \
GEMINI_API_KEY="tu_api_key_groq"
```

### 5.3. Arrancar Docker conectando con Ollama en el host (Linux)

1. En el host, descarga el modelo y asegúrate de que Ollama escuche conexiones externas (`OLLAMA_HOST=0.0.0.0`):
   ```bash
   ollama pull granite4:3b
   ```
2. Lanza el contenedor resolviendo `host.docker.internal`:
   ```bash
   docker run -d --rm \
     --network network-equipo13 \
     --add-host=host.docker.internal:host-gateway \
     -p 8080:8080 \
     --name app-equipo13 \
     -e TODOLIST_IA_PROVIDER=ollama \
     -e TODOLIST_IA_OLLAMA_BASE_URL="http://host.docker.internal:11434" \
     -e TODOLIST_IA_OLLAMA_MODEL="granite4:3b" \
     isfs2/mads-todolist-equipo13:1.4.0 \
     --spring.profiles.active=postgres-prod \
     --POSTGRES_HOST=postgres
   ```

---

## 6. Backups, esquemas y migraciones de PostgreSQL

### 6.1. Inspeccionar la base de datos

```bash
docker exec -it db-equipo13 psql -U mads -d mads
# Dentro de psql:
# \l                  -> listar bases de datos
# \dt                 -> listar tablas
# \d tareas           -> ver columnas y restricciones de una tabla
# SELECT * FROM usuarios;
# \q                  -> salir
```

### 6.2. Crear copia de seguridad (backup)

```bash
# Guardar en backups-locales/ (montado en /mi-host)
docker exec db-equipo13 sh -c 'pg_dump -U mads --clean --if-exists mads > /mi-host/backup-1.3.0-antes.sql'
```

### 6.3. Restaurar copia de seguridad (incluido backup de demo en vivo)

```bash
# Restaurar el backup de demo en vivo directamente desde sql/ (limpia y recrea tablas con --clean --if-exists)
docker exec -i db-equipo13 psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/backup-demo-1.4.0.sql

# O desde la carpeta compartida /mi-host (backups-locales/)
docker exec db-equipo13 sh -c 'psql -v ON_ERROR_STOP=1 -U mads -d mads < /mi-host/backup-demo-1.4.0.sql'
```

> **Credenciales del backup de demo (`sql/backup-demo-1.4.0.sql`)**:
> - Usuario principal (Propietario en *Equipo Backend*, Coordinador en *Equipo Frontend*, Colaborador en *Equipo DevOps*): `user@ua` / `123`
> - Administrador: `admin@ua` / `123`
> - Compañeros de equipo: `ana@ua`, `carlos@ua`, `laura@ua` (todos con contraseña `123`)
> - Incluye 19 tareas (personales y de equipo, en todos los estados/prioridades/fechas de diciembre 2026), 14 subtareas con barras de progreso, 3 citas entre usuarios (`PENDIENTE`, `ACEPTADA`, `RECHAZADA`) y 3 notificaciones (sin leer y leídas), además de una tarea cancelada lista para probar el borrado seguro con confirmación en **Lumen**.

### 6.4. Generar esquema SQL y compararlo con la versión anterior

1. Arranca la nueva versión contra una base de datos vacía usando el perfil `postgres` (`ddl-auto=update`) para que Hibernate cree todas las tablas.
2. Extrae el esquema (solo estructura, sin datos):
   ```bash
   docker exec db-equipo13 sh -c 'pg_dump -U mads -s mads > /mi-host/schema-1.4.0.sql'
   cp backups-locales/schema-1.4.0.sql sql/schema-1.4.0.sql
   ```
3. Compara contra `1.3.0` para redactar `sql/schema-1.3.0-1.4.0.sql`:
   ```bash
   diff -u sql/schema-1.3.0.sql sql/schema-1.4.0.sql
   ```

> **Scripts parciales existentes en `sql/` consolidados en `schema-1.3.0-1.4.0.sql`**:
> - `sql/schema-1.3.0-duracion.sql`
> - `sql/schema-1.4.0-descripcion-tareas.sql`
> - `sql/schema-1.4.0-fotos-perfil.sql`
> - `sql/schema-1.4.0-prioridad-fecha-limite.sql`
> - `sql/schema-1.4.0-subtareas.sql`
> - `sql/schema-1.4.0-citas.sql`

### 6.5. Aplicar script de migración

```bash
# Con parada inmediata si ocurre cualquier error (ON_ERROR_STOP=1)
docker exec -i db-equipo13 psql -v ON_ERROR_STOP=1 -U mads -d mads < sql/schema-1.3.0-1.4.0.sql
```

### 6.6. Flujo completo de verificación de migración (requisito Parte 4 y Parte 5)

1. Levantar una base de datos PostgreSQL vacía.
2. Restaurar la copia de seguridad de `1.3.0` (`backup` **antes** de migrar).
3. Aplicar `sql/schema-1.3.0-1.4.0.sql` con `psql -v ON_ERROR_STOP=1`.
4. Arrancar la aplicación `1.4.0` con `--spring.profiles.active=postgres-prod` (`ddl-auto=validate`) y verificar que arranca sin errores y conserva los datos anteriores.
5. Probar las nuevas funcionalidades añadiendo datos nuevos en la app.
6. Hacer una nueva copia de seguridad (**después** de migrar y probar) y guardar ambas copias (antes y después) en `sql/`.

---

## 7. Checklist rápido para lanzar la Release `1.4.0` (GitFlow)

```bash
# 1. Crear rama de release desde develop actualizada
git checkout develop && git pull origin develop
git checkout -b release-1.4.0

# 2. Actualizar versión:
#    - pom.xml: 1.4.0-SNAPSHOT -> 1.4.0
#    - about.html: Versión 1.4.0 + fecha de publicación
#    - sql/schema-1.4.0.sql, sql/schema-1.3.0-1.4.0.sql y backups antes/después en sql/
#    - Documentación final en doc/ (sesiones pair programming, 4 capturas Trello/GitHub, despliegue)

# 3. Validar tests contra Postgres
./mvnw test -Dspring.profiles.active=postgres

# 4. Publicar rama y abrir PR a main (mínimo 1 revisor)
git push -u origin release-1.4.0

# 5. Tras aprobar y mezclar PR en main:
#    - Crear Release y tag 1.4.0 en GitHub sobre main
#    - Abrir PR / mezclar release-1.4.0 de vuelta en develop
#    - Construir y subir imagen Docker a Docker Hub:
./mvnw clean package
docker build -t isfs2/mads-todolist-equipo13:1.4.0 .
docker push isfs2/mads-todolist-equipo13:1.4.0
```
