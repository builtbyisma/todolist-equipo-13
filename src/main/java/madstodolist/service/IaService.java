package madstodolist.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.dto.SubtareaData;
import madstodolist.dto.SubtareaSugeridaData;
import madstodolist.model.Tarea;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import madstodolist.service.ai.LlmProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class IaService {

    public static final int MAX_DESCRIPCION_LENGTH = 2000;
    public static final int MAX_TITULO_LENGTH = 255;
    public static final int MAX_SUBTAREA_DESC_LENGTH = 255;
    public static final int MAX_SUBTAREAS = 10;

    private static final String SYSTEM_PROMPT_DESCRIPCION =
            "Eres un asistente de productividad para una aplicación ToDoList. "
                    + "Tu única función es redactar o mejorar la descripción clara y accionable de una tarea en español. "
                    + "Responde SIEMPRE únicamente con un JSON válido con el formato exacto: "
                    + "{\"descripcion\": \"texto de la descripción\"}. "
                    + "No incluyas markdown ni texto fuera del JSON.";

    private static final String SYSTEM_PROMPT_SUBTAREAS =
            "Eres un asistente de productividad para una aplicación ToDoList. "
                    + "Tu única función es desglosar una tarea en entre 3 y 6 subtareas concretas y accionables en español. "
                    + "Responde SIEMPRE únicamente con un JSON válido con el formato exacto: "
                    + "{\"subtareas\": [{\"titulo\": \"...\", \"descripcion\": \"...\"}]}. "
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
