package madstodolist.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import madstodolist.service.ai.LlmProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class IaService {

    public static final int MAX_DESCRIPCION_LENGTH = 2000;

    private static final String SYSTEM_PROMPT_DESCRIPCION =
            "Eres un asistente de productividad para una aplicación ToDoList. "
                    + "Tu única función es redactar o mejorar la descripción clara y accionable de una tarea en español. "
                    + "Responde SIEMPRE únicamente con un JSON válido con el formato exacto: "
                    + "{\"descripcion\": \"texto de la descripción\"}. "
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
