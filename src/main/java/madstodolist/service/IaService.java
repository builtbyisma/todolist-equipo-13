package madstodolist.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.dto.RespuestaCopilotoIaData;
import madstodolist.dto.SubtareaData;
import madstodolist.dto.SubtareaSugeridaData;
import madstodolist.dto.TareaCreadaIaData;
import madstodolist.dto.TareaData;
import madstodolist.model.Tarea;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import madstodolist.service.ai.LlmProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
public class IaService {

    public static final int MAX_DESCRIPCION_LENGTH = 2000;
    public static final int MAX_TITULO_LENGTH = 255;
    public static final int MAX_SUBTAREA_DESC_LENGTH = 255;
    public static final int MAX_SUBTAREAS = 10;
    public static final int MAX_TAREAS_COPILOTO = 10;

    public static final String MENSAJE_GUARDRAIL_POR_DEFECTO =
            "Solo puedo ayudarte a crear o planificar tareas y subtareas. "
                    + "Indícame qué actividades pendientes quieres añadir.";

    private static final String SYSTEM_PROMPT_DESCRIPCION =
            "Eres un asistente de productividad para una aplicación ToDoList. "
                    + "Redacta una descripción breve, clara y accionable de la tarea en español (máximo 2-3 frases). "
                    + "Responde SIEMPRE únicamente con un JSON válido con el formato exacto: "
                    + "{\"descripcion\": \"texto de la descripción\"}. "
                    + "No incluyas markdown ni texto fuera del JSON.";

    private static final String SYSTEM_PROMPT_SUBTAREAS =
            "Eres un asistente de productividad para una aplicación ToDoList. "
                    + "Desglosa la tarea en 3 o 4 subtareas breves y accionables en español (título corto y descripción de una sola frase). "
                    + "Responde SIEMPRE únicamente con un JSON válido con el formato exacto: "
                    + "{\"subtareas\": [{\"titulo\": \"...\", \"descripcion\": \"...\"}]}. "
                    + "No incluyas markdown ni texto fuera del JSON.";

    private static final String SYSTEM_PROMPT_COPILOTO =
            "Eres Lumen, el asistente inteligente de una aplicación ToDoList. Hablas en español con tono cercano, claro y natural. "
                    + "GUARDRAIL ESTRICTO: Tu ÚNICA función es interpretar peticiones del usuario para crear o planificar tareas. "
                    + "Si el mensaje es una pregunta general, un saludo sin tareas, un chiste, conversación irrelevante o texto sin tareas identificables, "
                    + "DEBES responder con \"esSolicitudValida\": false, \"tareas\": [] y un mensaje breve indicando que solo procesas solicitudes de tareas. "
                    + "REGLA DE AGRUPACIÓN (MUY IMPORTANTE): "
                    + "1) Si el usuario pide planificar UN único objetivo o evento (por ejemplo: estudiar para un examen, preparar una presentación, organizar un viaje) aunque mencione varios temas o partes, crea UNA SOLA tarea principal y desglosa todas las partes o pasos concretos como SUBTAREAS dentro de esa única tarea (entre 3 y 6 subtareas). Cíñete a los temas indicados por el usuario sin inventar asignaturas o bloques ajenos. "
                    + "2) Crea VARIAS tareas solo cuando el usuario mencione actividades claramente independientes entre sí (por ejemplo: preparar una presentación Y comprar la cena). "
                    + "REGLA DEL CAMPO \"mensaje\": Escribe siempre una respuesta breve, amable y natural en primera persona confirmando lo que acabas de crear (ej: \"¡Claro! Aquí tienes tu plan de estudio para mañana.\" o \"¡Listo! He añadido tus 2 tareas con sus subtareas.\"). NUNCA repitas ni copies literalmente la petición del usuario en \"mensaje\". "
                    + "Valores permitidos: prioridad en {Low, Medium, High, Critical}, dificultad en {Trivial, Baja, Moderada, Alta, Crítica}, "
                    + "duracion en minutos (entero >= 0), fechaLimite en formato ISO YYYY-MM-DD o null. "
                    + "Responde SIEMPRE únicamente con un JSON válido con el formato exacto: "
                    + "{\"esSolicitudValida\": true|false, \"mensaje\": \"...\", \"tareas\": ["
                    + "{\"titulo\": \"...\", \"descripcion\": \"...\", \"prioridad\": \"Low|Medium|High|Critical\", "
                    + "\"dificultad\": \"Trivial|Baja|Moderada|Alta|Crítica\", \"duracion\": 30, \"fechaLimite\": \"YYYY-MM-DD\"|null, "
                    + "\"subtareas\": [{\"titulo\": \"...\", \"descripcion\": \"...\"}]}]}. "
                    + "No incluyas markdown ni texto fuera del JSON.";

    @Autowired
    private LlmProvider llmProvider;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private SubtareaService subtareaService;

    public String generarDescripcionTarea(Long idUsuario, String titulo, String contextoActual) {
        validarUsuarioExiste(idUsuario);
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new IaServiceException("El título de la tarea es obligatorio para generar una descripción.");
        }

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Título de la tarea: ").append(titulo.trim());
        if (contextoActual != null && !contextoActual.trim().isEmpty()) {
            userPrompt.append("\nContexto o borrador actual: ").append(contextoActual.trim());
        }

        String jsonRespuesta = llmProvider.generarJson(SYSTEM_PROMPT_DESCRIPCION, userPrompt.toString());
        JsonNode root = parsearJson(jsonRespuesta);
        String descripcion = root.path("descripcion").asText("").trim();
        if (descripcion.isEmpty()) {
            throw new IaServiceException("La IA no devolvió una descripción válida para la tarea.");
        }
        return truncar(descripcion, MAX_DESCRIPCION_LENGTH);
    }

    public List<SubtareaSugeridaData> generarSubtareas(Long idUsuario, String titulo, String descripcion) {
        validarUsuarioExiste(idUsuario);
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new IaServiceException("El título de la tarea es obligatorio para generar subtareas.");
        }

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Título de la tarea: ").append(titulo.trim());
        if (descripcion != null && !descripcion.trim().isEmpty()) {
            userPrompt.append("\nDescripción: ").append(descripcion.trim());
        }

        String jsonRespuesta = llmProvider.generarJson(SYSTEM_PROMPT_SUBTAREAS, userPrompt.toString());
        JsonNode root = parsearJson(jsonRespuesta);
        List<SubtareaSugeridaData> sugeridas = extraerSubtareas(root.path("subtareas"));
        if (sugeridas.isEmpty()) {
            throw new IaServiceException("La IA no devolvió subtareas válidas para la tarea.");
        }
        return sugeridas;
    }

    @Transactional
    public List<SubtareaData> generarYGuardarSubtareasEnTarea(Long idUsuario, Long idTarea) {
        validarUsuarioExiste(idUsuario);
        if (idTarea == null) {
            throw new IaServiceException("El identificador de la tarea es obligatorio.");
        }
        Tarea tarea = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new IaServiceException("No existe la tarea con id " + idTarea));
        if (!subtareaService.puedeModificarSubtareas(idUsuario, idTarea)) {
            throw new IaServiceException("El usuario no tiene permisos para generar subtareas en esta tarea.");
        }

        List<SubtareaSugeridaData> sugeridas = generarSubtareas(idUsuario, tarea.getTitulo(), tarea.getDescripcion());
        List<SubtareaData> creadas = new ArrayList<>();
        for (SubtareaSugeridaData sugerida : sugeridas) {
            creadas.add(subtareaService.nuevaSubtarea(idUsuario, idTarea, sugerida.getTitulo(), sugerida.getDescripcion()));
        }
        return creadas;
    }

    @Transactional
    public RespuestaCopilotoIaData procesarMensajeCopiloto(Long idUsuario, String mensajeUsuario) {
        validarUsuarioExiste(idUsuario);
        if (mensajeUsuario == null || mensajeUsuario.trim().isEmpty()) {
            return new RespuestaCopilotoIaData(false, MENSAJE_GUARDRAIL_POR_DEFECTO, Collections.emptyList());
        }

        String userPrompt = "Fecha actual: " + LocalDate.now() + "\nMensaje del usuario: " + mensajeUsuario.trim();
        String jsonRespuesta = llmProvider.generarJson(SYSTEM_PROMPT_COPILOTO, userPrompt);
        JsonNode root = parsearJson(jsonRespuesta);

        boolean esSolicitudValida = root.path("esSolicitudValida").asBoolean(false);
        String mensajeModelo = root.path("mensaje").asText("").trim();
        JsonNode tareasNode = root.path("tareas");

        if (!esSolicitudValida || !tareasNode.isArray() || tareasNode.size() == 0) {
            String aviso = mensajeModelo.isEmpty() ? MENSAJE_GUARDRAIL_POR_DEFECTO : mensajeModelo;
            return new RespuestaCopilotoIaData(false, aviso, Collections.emptyList());
        }

        List<TareaCreadaIaData> tareasCreadas = new ArrayList<>();
        for (JsonNode tareaNode : tareasNode) {
            if (tareasCreadas.size() >= MAX_TAREAS_COPILOTO) {
                break;
            }
            String titulo = tareaNode.path("titulo").asText("").trim();
            if (titulo.isEmpty()) {
                continue;
            }
            String descripcion = truncar(tareaNode.path("descripcion").asText("").trim(), MAX_DESCRIPCION_LENGTH);
            if (descripcion != null && descripcion.isEmpty()) {
                descripcion = null;
            }
            String prioridad = normalizarPrioridad(tareaNode.path("prioridad").asText(null));
            String dificultad = normalizarDificultad(tareaNode.path("dificultad").asText(null));
            int duracion = Math.max(0, tareaNode.path("duracion").asInt(0));
            LocalDate fechaLimite = parsearFechaLimite(tareaNode.path("fechaLimite").asText(null));

            TareaData tareaCreada = tareaService.nuevaTareaUsuario(
                    idUsuario,
                    truncar(titulo, MAX_TITULO_LENGTH),
                    Tarea.ESTADO_PENDIENTE,
                    dificultad,
                    prioridad,
                    duracion,
                    fechaLimite,
                    descripcion
            );

            List<SubtareaData> subtareasCreadas = new ArrayList<>();
            for (SubtareaSugeridaData sugerida : extraerSubtareas(tareaNode.path("subtareas"))) {
                subtareasCreadas.add(subtareaService.nuevaSubtarea(
                        idUsuario, tareaCreada.getId(), sugerida.getTitulo(), sugerida.getDescripcion()));
            }
            tareasCreadas.add(new TareaCreadaIaData(tareaCreada, subtareasCreadas));
        }

        if (tareasCreadas.isEmpty()) {
            String aviso = mensajeModelo.isEmpty() ? MENSAJE_GUARDRAIL_POR_DEFECTO : mensajeModelo;
            return new RespuestaCopilotoIaData(false, aviso, Collections.emptyList());
        }

        String mensajeFinal = (mensajeModelo.isEmpty() || mensajeModelo.equalsIgnoreCase(mensajeUsuario.trim()))
                ? "¡Listo! He creado " + (tareasCreadas.size() == 1 ? "tu tarea" : "tus " + tareasCreadas.size() + " tareas") + " con sus subtareas."
                : mensajeModelo;
        return new RespuestaCopilotoIaData(true, mensajeFinal, tareasCreadas);
    }

    private String normalizarPrioridad(String prioridad) {
        if (prioridad == null || prioridad.trim().isEmpty()) {
            return "Low";
        }
        String p = prioridad.trim().toLowerCase(Locale.ROOT);
        if (p.equals("high") || p.equals("alta")) {
            return "High";
        }
        if (p.equals("medium") || p.equals("media") || p.equals("normal")) {
            return "Medium";
        }
        if (p.equals("critical") || p.equals("critica") || p.equals("crítica") || p.equals("urgente")) {
            return "Critical";
        }
        return "Low";
    }

    private String normalizarDificultad(String dificultad) {
        if (dificultad == null || dificultad.trim().isEmpty()) {
            return "Trivial";
        }
        String d = dificultad.trim().toLowerCase(Locale.ROOT);
        if (d.equals("baja") || d.equals("low")) {
            return "Baja";
        }
        if (d.equals("moderada") || d.equals("media") || d.equals("medium")) {
            return "Moderada";
        }
        if (d.equals("alta") || d.equals("high")) {
            return "Alta";
        }
        if (d.equals("crítica") || d.equals("critica") || d.equals("critical")) {
            return "Crítica";
        }
        return "Trivial";
    }

    private LocalDate parsearFechaLimite(String fecha) {
        if (fecha == null || fecha.trim().isEmpty() || "null".equalsIgnoreCase(fecha.trim())) {
            return null;
        }
        try {
            return LocalDate.parse(fecha.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    protected List<SubtareaSugeridaData> extraerSubtareas(JsonNode subtareasNode) {
        List<SubtareaSugeridaData> resultado = new ArrayList<>();
        if (subtareasNode == null || !subtareasNode.isArray()) {
            return resultado;
        }
        for (JsonNode item : subtareasNode) {
            if (resultado.size() >= MAX_SUBTAREAS) {
                break;
            }
            String tituloSub = item.path("titulo").asText("").trim();
            if (tituloSub.isEmpty()) {
                continue;
            }
            String descSub = item.path("descripcion").asText("").trim();
            resultado.add(new SubtareaSugeridaData(
                    truncar(tituloSub, MAX_TITULO_LENGTH),
                    descSub.isEmpty() ? null : truncar(descSub, MAX_SUBTAREA_DESC_LENGTH)
            ));
        }
        return resultado;
    }

    protected void validarUsuarioExiste(Long idUsuario) {
        if (idUsuario == null || !usuarioRepository.existsById(idUsuario)) {
            throw new IaServiceException("El usuario autenticado no existe.");
        }
    }

    protected JsonNode parsearJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IaServiceException("La respuesta de la IA llegó vacía.");
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IaServiceException("La respuesta de la IA no tiene un formato JSON válido.", e);
        }
    }

    protected String truncar(String texto, int maxLength) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim();
        return limpio.length() > maxLength ? limpio.substring(0, maxLength) : limpio;
    }
}
