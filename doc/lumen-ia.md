# Lumen · Asistente de IA Generativa en ToDoList

**Lumen** es el asistente de inteligencia artificial generativa integrado en ToDoList (Issue `#141`). Está diseñado bajo una arquitectura desacoplada basada en el **patrón Adapter**, lo que permite ejecutarlo tanto con un modelo local en CPU mediante **Ollama** (configuración por defecto) como con cualquier proveedor cloud compatible con la API de OpenAI (**Cerebras**, **Google Gemini**, **GitHub Models**, **Groq**, **OpenAI**, etc.) cambiando únicamente variables de entorno o propiedades de configuración.

---

## 1. Funcionalidades principales

### 1.1. Chat conversacional (**Lumen**)
Accesible desde la pestaña **Lumen** del menú lateral (`/copiloto`), ofrece una interfaz conversacional moderna integrada con el diseño y los temas claro/oscuro de la aplicación:

- **Creación y planificación de tareas (`CREAR_TAREAS`)**: interpreta peticiones en lenguaje natural y crea automáticamente las tareas con título, descripción, prioridad, dificultad, duración estimada, fecha límite y subtareas.
  - *Agrupación inteligente*: si la petición describe un único objetivo o evento (por ejemplo, preparar un examen o un viaje con varios puntos), crea **una sola tarea principal** y desglosa los temas en **subtareas**. Si menciona actividades independientes, crea varias tareas separadas.
- **Recomendaciones y resumen (`RECOMENDAR`)**: analiza tanto las **tareas personales** como las **tareas de equipo asignadas** al usuario autenticado para recomendar qué abordar ahora según prioridad, duración y fecha límite, mostrando tarjetas clicables con badge de equipo cuando corresponde.
- **Cambio de estado (`CAMBIAR_ESTADO`)**: permite marcar tareas personales o de equipo asignadas como `Pendiente`, `En progreso`, `Completada` o `Cancelada`, respetando siempre los permisos y roles del usuario.
- **Eliminación segura en dos pasos (`ELIMINAR_TAREAS`)**: al pedir borrar tareas (por ejemplo, *"Borra mis tareas canceladas"*), Lumen **nunca borra directamente**. Primero muestra una vista previa de las tareas personales afectadas y solicita confirmación explícita mediante botones **Confirmar eliminación** / **Cancelar**. Las tareas de equipo no se eliminan desde el chat.
- **Historial de conversaciones y memoria de contexto**:
  - Panel lateral colapsable acoplado a la sidebar principal de ToDoList, persistido en `localStorage` de forma aislada por usuario (`td-lumen-conversaciones-u<id>`).
  - Permite crear nuevas conversaciones, retomar chats anteriores con sus tarjetas de tareas y eliminar conversaciones del historial.
  - Envía los últimos 6 turnos de la conversación activa al backend para mantener contexto en peticiones de seguimiento.

### 1.2. Generación asistida en formularios y tareas
- **Generar descripción con IA**: botón **Generar con IA** junto al campo de descripción en los formularios de alta/edición (`formNuevaTarea.html`, `formEditarTarea.html`) y en los modales de `listaTareas.html`. Propone una descripción breve y accionable en español que el usuario puede aceptar o editar antes de guardar.
- **Generar subtareas con IA**: botón **Generar subtareas con IA** en la vista de detalle (`descripcionTarea.html`) y en los modales de detalle/gestión de subtareas de `listaTareas.html`, persistiendo automáticamente las subtareas vinculadas y actualizando la barra de progreso y los badges.

---

## 2. Arquitectura e implementación

### 2.1. Diagrama de componentes

```mermaid
flowchart LR
    UI["Vistas Thymeleaf<br/>(copilotoIa.html, listaTareas.html,<br/>descripcionTarea.html, formularios)"]
    CTRL["IaController<br/>(/copiloto, /ia/**)"]
    SRV["IaService<br/>(prompts, guardrails, normalización,<br/>permisos y persistencia)"]
    CORE["TareaService / SubtareaService<br/>(JPA + H2 / PostgreSQL)"]
    IFACE["LlmProvider (Interfaz Adapter)"]
    OLLAMA["OllamaLlmProvider<br/>(Ollama /api/chat)"]
    OPENAI["OpenAiCompatibleLlmProvider<br/>(Cerebras, Gemini, GitHub Models, Groq...)"]

    UI -->|fetch JSON| CTRL
    CTRL -->|usuario autenticado| SRV
    SRV --> CORE
    SRV --> IFACE
    IFACE -.->|todolist.ia.provider=ollama| OLLAMA
    IFACE -.->|todolist.ia.provider=gemini/openai| OPENAI
```

### 2.2. Estructura de clases y ficheros

| Capa | Fichero | Responsabilidad |
| :--- | :--- | :--- |
| **Configuración** | `src/main/java/madstodolist/config/IaProperties.java` | Propiedades tipadas bajo `todolist.ia.*` (`provider`, `ollama.*`, `openai.*`). |
| **Adapter LLM** | `src/main/java/madstodolist/service/ai/LlmProvider.java` | Interfaz común con método `generarJson(systemPrompt, userPrompt)`. |
| **Adapter Local** | `src/main/java/madstodolist/service/ai/OllamaLlmProvider.java` | Cliente HTTP contra `/api/chat` de Ollama (`stream=false`, `think=false`, `format="json"`). |
| **Adapter Cloud** | `src/main/java/madstodolist/service/ai/OpenAiCompatibleLlmProvider.java` | Cliente HTTP para APIs OpenAI-compatible (`/chat/completions`, `Bearer` auth, `response_format=json_object`). |
| **Servicio** | `src/main/java/madstodolist/service/IaService.java` | Construcción de prompts, guardrails, normalización de atributos, aislamiento de usuario y persistencia transaccional. |
| **Excepción** | `src/main/java/madstodolist/service/IaServiceException.java` | Excepción de dominio para errores de validación, permisos, timeouts, caídas o JSON inválido. |
| **DTOs** | `SubtareaSugeridaData`, `TareaCreadaIaData`, `RespuestaCopilotoIaData` | Contratos estructurados de salida entre servicio, controlador y frontend. |
| **Controlador** | `src/main/java/madstodolist/controller/IaController.java` | Vista `/copiloto` y endpoints REST JSON protegidos por `ManagerUserSession`. |
| **Vistas y estilos** | `copilotoIa.html`, `fragments.html`, `custom.css`, `listaTareas.html`, `descripcionTarea.html`, `formNuevaTarea.html`, `formEditarTarea.html` | Interfaz conversacional de Lumen, sidebar acoplada de historial, animación ambiental aurora y botones **Generar con IA**. |

### 2.3. Endpoints de `IaController`

Todos los endpoints validan la sesión con `ManagerUserSession.usuarioLogeado()` (devolviendo `401 Unauthorized` si no hay sesión) y nunca exponen URLs internas ni API keys al navegador.

| Método y Ruta | Entrada | Respuesta |
| :--- | :--- | :--- |
| `GET /copiloto` | — | Renderiza la vista conversacional `copilotoIa.html`. |
| `POST /ia/tareas/descripcion` | `{"titulo", "contexto"}` | `{"descripcion": "..."}` (`400`/`503` en error). |
| `POST /ia/tareas/subtareas` | `{"titulo", "descripcion"}` | `{"subtareas": [{"titulo", "descripcion"}]}`. |
| `POST /ia/tareas/{idTarea}/subtareas/generar` | — | Genera y persiste subtareas; devuelve `generadas`, `subtareas` y `progreso` (`403` si el usuario no tiene permiso). |
| `POST /ia/copiloto/mensaje` | `{"mensaje", "historial": [...]}` | `RespuestaCopilotoIaData` con `aceptada`, `accion`, `mensaje` y tarjetas resultantes (o `requiereConfirmacion=true`). |
| `POST /ia/copiloto/confirmar-eliminacion` | `{"tareasIds": [1, 2]}` | Revalida propiedad y elimina las tareas personales confirmadas; devuelve `tareasEliminadas`. |

---

## 3. Funcionamiento interno, guardrails y seguridad

### 3.1. Salida estructurada en JSON
Tanto `OllamaLlmProvider` (`"format": "json"`) como `OpenAiCompatibleLlmProvider` (`"response_format": {"type": "json_object"}`) obligan al modelo a responder únicamente JSON. El esquema unificado de Lumen es:

```json
{
  "esSolicitudValida": true,
  "accion": "CREAR_TAREAS | RECOMENDAR | ELIMINAR_TAREAS | CAMBIAR_ESTADO",
  "mensaje": "Respuesta breve y natural en primera persona",
  "tareas": [
    {
      "titulo": "...",
      "descripcion": "...",
      "prioridad": "Low | Medium | High | Critical",
      "dificultad": "Trivial | Baja | Moderada | Alta | Crítica",
      "duracion": 60,
      "fechaLimite": "2026-12-18",
      "subtareas": [{ "titulo": "...", "descripcion": "..." }]
    }
  ],
  "tareasIds": [],
  "filtroEstado": null,
  "nuevoEstado": null
}
```

### 3.2. Guardrails en doble capa
1. **System prompt estricto**: instruye a Lumen a rechazar preguntas generales, saludos sin tareas, chistes o peticiones fuera del dominio devolviendo `esSolicitudValida: false`.
2. **Validación en backend (`IaService`)**:
   - Si `esSolicitudValida` es `false` (o si la acción es `CREAR_TAREAS` y ninguna tarea tiene título válido), no se realiza ninguna escritura en base de datos y se devuelve un aviso acotado.
   - Si el modelo repitiera literalmente la frase del usuario en `mensaje`, el backend la sustituye por una confirmación natural.
   - Todos los atributos (`prioridad`, `dificultad`, `estado`, `duracion`, `fechaLimite`, longitudes máximas) se normalizan y sanean antes de persistir.

### 3.3. Seguridad, aislamiento y tolerancia a fallos
- **Aislamiento estricto por usuario**: `IaService` construye un mapa `tareasPorId` únicamente con las tareas personales del usuario autenticado y las tareas de equipo asignadas a él. Aunque el modelo alucinase un ID de otro usuario, el backend lo ignora por completo.
- **Permisos antes de invocar al LLM**: en `generarYGuardarSubtareasEnTarea`, los permisos se comprueban con `subtareaService.puedeModificarSubtareas` antes de gastar una llamada al modelo.
- **Tolerancia a fallos**: los errores de red, caídas de Ollama, timeouts en CPU (`SocketTimeoutException`), errores HTTP (`4xx`/`5xx`) y respuestas JSON malformadas se capturan en `IaServiceException` y se muestran como avisos claros en la UI sin interrumpir el resto de la aplicación.

---

## 4. Configuración de proveedores y APIs

Las propiedades por defecto están en `src/main/resources/application.properties`:

```properties
todolist.ia.provider=${TODOLIST_IA_PROVIDER:ollama}

# Ollama local (por defecto)
todolist.ia.ollama.base-url=http://localhost:11434
todolist.ia.ollama.model=granite4:3b
todolist.ia.ollama.think=false
todolist.ia.ollama.connect-timeout-ms=5000
todolist.ia.ollama.read-timeout-ms=120000
todolist.ia.ollama.temperature=0.2
todolist.ia.ollama.num-predict=512

# Proveedor cloud OpenAI-compatible (preconfigurado para Gemini)
todolist.ia.openai.base-url=https://generativelanguage.googleapis.com/v1beta/openai
todolist.ia.openai.api-key=${GEMINI_API_KEY:}
todolist.ia.openai.model=${GEMINI_MODEL:gemini-flash-latest}
todolist.ia.openai.temperature=0.2
todolist.ia.openai.connect-timeout-ms=5000
todolist.ia.openai.read-timeout-ms=30000
```

> **Seguridad de credenciales**: nunca escribas claves API reales en `application.properties` ni las subas al repositorio. Pásalas siempre mediante variables de entorno al arrancar la aplicación.

### 4.1. Modo local con Ollama (por defecto, sin API key)
1. Instala Ollama y descarga el modelo:
   ```bash
   ollama pull granite4:3b
   ```
2. Arranca la aplicación normalmente:
   ```bash
   ./mvnw spring-boot:run
   ```
- `think=false` desactiva el modo de razonamiento para reducir latencia en CPU.
- Si deseas cambiar a un modelo local más rápido (ej. `qwen2.5:1.5b`):
  ```bash
  TODOLIST_IA_OLLAMA_MODEL="qwen2.5:1.5b" ./mvnw spring-boot:run
  ```

### 4.2. Cerebras *(recomendado para máxima velocidad en cloud)*
```bash
TODOLIST_IA_PROVIDER=openai \
TODOLIST_IA_OPENAI_BASE_URL="https://api.cerebras.ai/v1" \
TODOLIST_IA_OPENAI_MODEL="gpt-oss-120b" \
GEMINI_API_KEY="tu_api_key_cerebras" \
./mvnw spring-boot:run
```

### 4.3. Google Gemini API
```bash
TODOLIST_IA_PROVIDER=gemini \
GEMINI_API_KEY="tu_api_key_gemini" \
./mvnw spring-boot:run
```
*(Opcionalmente puedes elegir otro modelo con `GEMINI_MODEL="gemini-3.5-flash-lite"`.)*

### 4.4. GitHub Models *(sin registro extra si tienes cuenta de GitHub)*
Genera un Fine-grained Personal Access Token con permiso **Models (read)** y arranca con:
```bash
TODOLIST_IA_PROVIDER=openai \
TODOLIST_IA_OPENAI_BASE_URL="https://models.github.ai/inference" \
TODOLIST_IA_OPENAI_MODEL="openai/gpt-4o-mini" \
GEMINI_API_KEY="tu_token_github" \
./mvnw spring-boot:run
```

### 4.5. Groq
```bash
TODOLIST_IA_PROVIDER=openai \
TODOLIST_IA_OPENAI_BASE_URL="https://api.groq.com/openai/v1" \
TODOLIST_IA_OPENAI_MODEL="llama-3.3-70b-versatile" \
GEMINI_API_KEY="tu_api_key_groq" \
./mvnw spring-boot:run
```

---

## 5. Modelos recomendados

| Proveedor | Modelo recomendado | Velocidad aprox. | Calidad JSON / Español | Coste / Requisitos | Cuándo usarlo |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Ollama (local)** | `granite4:3b` | 7–55 s en CPU | Buena | Gratis · 100 % offline (~2 GB RAM) | Entorno local sin internet o validación del requisito local. |
| **Ollama (local ligero)** | `qwen2.5:1.5b` | 3–15 s en CPU | Media-Buena | Gratis · 100 % offline (~1 GB RAM) | Equipos con CPU modesta buscando mayor fluidez offline. |
| **Cerebras (cloud)** | `gpt-oss-120b` | **< 0,3 s** (~3000 tok/s) | Excelente | Crédito inicial gratuito / muy bajo coste (\$0,35/1M in · \$0,75/1M out) | **Mejor experiencia en demos y uso diario** por velocidad instantánea y precisión. |
| **Google Gemini (cloud)** | `gemini-flash-latest` / `gemini-3.5-flash-lite` | ~1 s | Excelente | Tier gratuito en Google AI Studio | Buena calidad en español (puede sufrir picos de `503` en tier gratuito). |
| **GitHub Models (cloud)** | `openai/gpt-4o-mini` | ~1 s | Excelente | Gratis con cuenta de GitHub (rate-limited) | Opción rápida sin crear cuentas nuevas. |
| **Groq (cloud)** | `llama-3.3-70b-versatile` | ~0,4 s | Muy buena | Tier gratuito | Alternativa muy rápida compatible con OpenAI. |

---

## 6. Testing y CI

Los tests automatizados **no requieren tener Ollama ejecutándose ni conexión a internet**:

- **`OllamaLlmProviderTest`** (4 tests): usa `MockRestServiceServer` para verificar el payload a `/api/chat` (`granite4:3b`, `stream=false`, `think=false`, `format=json`, `options`), caídas de conexión, timeouts de CPU y errores HTTP/JSON.
- **`OpenAiCompatibleLlmProviderTest`** (2 tests): usa `MockRestServiceServer` para verificar la autenticación `Bearer`, el formato `json_object`, validación de API key y errores HTTP.
- **`IaServiceTest`** (12 tests): usa `@MockBean LlmProvider` sobre base de datos H2 real para verificar descripciones, subtareas, permisos/aislamiento, creación multi-tarea, guardrails, recomendaciones con tareas de equipo, cambio de estado, confirmación de eliminación en dos pasos y memoria de historial.
- **`IaWebTest`** (6 tests): usa `MockMvc` para probar la pestaña **Lumen**, autenticación (`401`), permisos (`403`), endpoints JSON, guardrails, errores de proveedor (`503`) y confirmación de borrados.

Para ejecutar solo los tests de IA:
```bash
./mvnw test -Dtest=OllamaLlmProviderTest,OpenAiCompatibleLlmProviderTest,IaServiceTest,IaWebTest
```
