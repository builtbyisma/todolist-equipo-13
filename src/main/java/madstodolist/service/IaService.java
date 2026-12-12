package madstodolist.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.dto.EquipoData;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class IaService {

    public static final int MAX_DESCRIPCION_LENGTH = 2000;
    public static final int MAX_TITULO_LENGTH = 255;
    public static final int MAX_SUBTAREA_DESC_LENGTH = 255;
    public static final int MAX_SUBTAREAS = 10;
    public static final int MAX_TAREAS_COPILOTO = 10;

    public static final String MENSAJE_GUARDRAIL_POR_DEFECTO =
            "Solo puedo ayudarte a crear, recomendar o gestionar tus tareas y subtareas. "
                    + "Indícame qué quieres organizar hoy.";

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
                    + "GUARDRAIL ESTRICTO: Tu ÚNICA función es ayudar con tareas del usuario (crear, recomendar qué hacer ahora, resumir pendientes, cambiar estado o eliminar tareas existentes). "
                    + "Si el mensaje es una pregunta general (clima, chistes, cultura general, saludos sin intención de tareas, etc.), "
                    + "DEBES responder con \"esSolicitudValida\": false, \"accion\": \"RECHAZADA\", \"tareas\": [], \"tareasIds\": [] y un mensaje breve indicando que solo ayudas con tareas. "
                    + "ACCIONES DISPONIBLES en \"accion\": "
                    + "1) \"CREAR_TAREAS\": para añadir/planificar tareas nuevas en \"tareas\". REGLA DE AGRUPACIÓN: si el usuario describe UN único objetivo o evento (estudiar un examen, preparar una presentación, organizar un viaje) aunque cite varios temas, crea UNA SOLA tarea principal y coloca cada tema/paso como SUBTAREA (3 a 6) sin inventar temas ajenos; crea varias tareas solo si son actividades independientes. "
                    + "2) \"RECOMENDAR\": si el usuario pide qué hacer ahora, qué priorizar o un resumen de sus tareas actuales. Selecciona los IDs más relevantes de la lista de tareas actuales del usuario en \"tareasIds\" y explica brevemente tu recomendación en \"mensaje\". "
                    + "3) \"ELIMINAR_TAREAS\": si pide borrar/limpiar tareas (ej. tareas canceladas, completadas o una tarea concreta). Rellena \"filtroEstado\" (\"Cancelada\" o \"Completada\") si pide borrar por estado, y/o \"tareasIds\" con los IDs exactos de la lista del usuario. "
                    + "4) \"CAMBIAR_ESTADO\": si pide marcar tareas como Completada, En progreso, Pendiente o Cancelada. Rellena \"nuevoEstado\" y \"tareasIds\" con los IDs exactos de la lista del usuario. "
                    + "REGLA DEL CAMPO \"mensaje\": escribe siempre una respuesta breve, amable y natural en primera persona confirmando la acción o recomendación (ej: \"¡Claro! Aquí tienes tu plan de estudio para mañana.\"). NUNCA repitas ni copies literalmente la petición del usuario. "
                    + "Valores permitidos: prioridad en {Low, Medium, High, Critical}, dificultad en {Trivial, Baja, Moderada, Alta, Crítica}, "
                    + "estado en {Pendiente, En progreso, Completada, Cancelada}, duracion en minutos (>= 0), fechaLimite en ISO YYYY-MM-DD o null. "
                    + "Responde SIEMPRE únicamente con JSON válido: "
                    + "{\"esSolicitudValida\": true|false, \"accion\": \"CREAR_TAREAS|RECOMENDAR|ELIMINAR_TAREAS|CAMBIAR_ESTADO\", \"mensaje\": \"...\", "
                    + "\"tareas\": [{\"titulo\": \"...\", \"descripcion\": \"...\", \"prioridad\": \"Low|Medium|High|Critical\", \"dificultad\": \"Trivial|Baja|Moderada|Alta|Crítica\", \"duracion\": 30, \"fechaLimite\": \"YYYY-MM-DD\"|null, \"subtareas\": [{\"titulo\": \"...\", \"descripcion\": \"...\"}]}], "
                    + "\"tareasIds\": [], \"filtroEstado\": null, \"nuevoEstado\": null}. "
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
        return procesarMensajeCopiloto(idUsuario, mensajeUsuario, Collections.emptyList());
    }

    @Transactional
    public RespuestaCopilotoIaData procesarMensajeCopiloto(Long idUsuario, String mensajeUsuario,
                                                           List<Map<String, String>> historial) {
        validarUsuarioExiste(idUsuario);
        if (mensajeUsuario == null || mensajeUsuario.trim().isEmpty()) {
            return new RespuestaCopilotoIaData(false, MENSAJE_GUARDRAIL_POR_DEFECTO, Collections.emptyList());
        }

        List<TareaData> tareasPersonales = tareaService.allTareasUsuario(idUsuario);
        Map<EquipoData, List<TareaData>> tareasEquipoPorEquipo = tareaService.tareasEquipoAsignadasPorEquipo(idUsuario);

        Map<Long, TareaData> tareasPorId = new LinkedHashMap<>();
        Map<Long, String> nombresEquipoPorId = new LinkedHashMap<>();
        for (TareaData t : tareasPersonales) {
            tareasPorId.put(t.getId(), t);
        }
        for (Map.Entry<EquipoData, List<TareaData>> entry : tareasEquipoPorEquipo.entrySet()) {
            EquipoData eq = entry.getKey();
            nombresEquipoPorId.put(eq.getId(), eq.getNombre());
            for (TareaData t : entry.getValue()) {
                tareasPorId.put(t.getId(), t);
            }
        }

        String userPrompt = construirPromptCopiloto(mensajeUsuario.trim(), tareasPersonales, tareasEquipoPorEquipo, historial);
        String jsonRespuesta = llmProvider.generarJson(SYSTEM_PROMPT_COPILOTO, userPrompt);
        JsonNode root = parsearJson(jsonRespuesta);

        boolean esSolicitudValida = root.path("esSolicitudValida").asBoolean(false);
        String mensajeModelo = root.path("mensaje").asText("").trim();
        String accion = normalizarAccion(root.path("accion").asText(""));

        if (!esSolicitudValida) {
            String aviso = mensajeModelo.isEmpty() ? MENSAJE_GUARDRAIL_POR_DEFECTO : mensajeModelo;
            return new RespuestaCopilotoIaData(false, aviso, Collections.emptyList());
        }

        if ("RECOMENDAR".equals(accion)) {
            return ejecutarRecomendacion(root, mensajeModelo, mensajeUsuario.trim(), tareasPorId, nombresEquipoPorId);
        }
        if ("ELIMINAR_TAREAS".equals(accion)) {
            return ejecutarEliminacion(root, mensajeModelo, mensajeUsuario.trim(), tareasPorId);
        }
        if ("CAMBIAR_ESTADO".equals(accion)) {
            return ejecutarCambioEstado(idUsuario, root, mensajeModelo, mensajeUsuario.trim(), tareasPorId, nombresEquipoPorId);
        }

        return ejecutarCreacionTareas(idUsuario, root, mensajeModelo, mensajeUsuario.trim());
    }

    private String construirPromptCopiloto(String mensajeUsuario, List<TareaData> tareasPersonales,
                                           Map<EquipoData, List<TareaData>> tareasEquipoPorEquipo,
                                           List<Map<String, String>> historial) {
        StringBuilder sb = new StringBuilder();
        sb.append("Fecha actual: ").append(LocalDate.now()).append("\n");
        sb.append("Tareas personales actuales del usuario:\n");
        if (tareasPersonales.isEmpty()) {
            sb.append("(Sin tareas personales)\n");
        } else {
            int limite = Math.min(tareasPersonales.size(), 25);
            for (int i = 0; i < limite; i++) {
                appendLineaTareaPrompt(sb, tareasPersonales.get(i), null);
            }
        }
        sb.append("Tareas de equipo asignadas al usuario (pueden recomendarse o cambiar de estado, NO eliminarse):\n");
        if (tareasEquipoPorEquipo == null || tareasEquipoPorEquipo.isEmpty()) {
            sb.append("(Sin tareas de equipo asignadas)\n");
        } else {
            int contadorEquipo = 0;
            for (Map.Entry<EquipoData, List<TareaData>> entry : tareasEquipoPorEquipo.entrySet()) {
                String nombreEquipo = entry.getKey().getNombre();
                for (TareaData t : entry.getValue()) {
                    if (contadorEquipo >= 20) break;
                    appendLineaTareaPrompt(sb, t, nombreEquipo);
                    contadorEquipo++;
                }
            }
        }
        if (historial != null && !historial.isEmpty()) {
            int inicio = Math.max(0, historial.size() - 6);
            sb.append("Historial reciente de esta conversación:\n");
            for (int i = inicio; i < historial.size(); i++) {
                Map<String, String> turno = historial.get(i);
                if (turno == null) continue;
                String rol = "assistant".equalsIgnoreCase(turno.get("rol")) ? "Lumen" : "Usuario";
                String texto = turno.get("texto");
                if (texto != null && !texto.trim().isEmpty()) {
                    sb.append("- ").append(rol).append(": ").append(truncar(texto, 300)).append("\n");
                }
            }
        }
        sb.append("Mensaje del usuario: ").append(mensajeUsuario);
        return sb.toString();
    }

    private void appendLineaTareaPrompt(StringBuilder sb, TareaData t, String nombreEquipo) {
        sb.append("- [id=").append(t.getId()).append("]");
        if (nombreEquipo != null) {
            sb.append(" [equipo=").append(nombreEquipo).append("]");
        }
        sb.append(" ").append(t.getTitulo())
                .append(" | estado=").append(t.getEstado())
                .append(" | prioridad=").append(t.getPrioridad())
                .append(" | dificultad=").append(t.getDificultad())
                .append(" | duracion=").append(t.getDuracion() != null ? t.getDuracion() : 0).append("min");
        if (t.getFechaLimite() != null) {
            sb.append(" | fechaLimite=").append(t.getFechaLimite());
        }
        sb.append("\n");
    }

    private String normalizarAccion(String accion) {
        if (accion == null || accion.trim().isEmpty()) {
            return "CREAR_TAREAS";
        }
        String a = accion.trim().toUpperCase(Locale.ROOT);
        if (a.equals("RECOMENDAR") || a.equals("RESUMEN") || a.equals("CONSULTAR")) {
            return "RECOMENDAR";
        }
        if (a.equals("ELIMINAR_TAREAS") || a.equals("ELIMINAR") || a.equals("BORRAR")) {
            return "ELIMINAR_TAREAS";
        }
        if (a.equals("CAMBIAR_ESTADO") || a.equals("ACTUALIZAR_ESTADO") || a.equals("COMPLETAR")) {
            return "CAMBIAR_ESTADO";
        }
        return "CREAR_TAREAS";
    }

    private RespuestaCopilotoIaData ejecutarCreacionTareas(Long idUsuario, JsonNode root,
                                                          String mensajeModelo, String mensajeUsuario) {
        JsonNode tareasNode = root.path("tareas");
        if (!tareasNode.isArray() || tareasNode.size() == 0) {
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

        String mensajeFinal = limpiarMensajeRespuesta(mensajeModelo, mensajeUsuario,
                "¡Listo! He creado " + (tareasCreadas.size() == 1 ? "tu tarea" : "tus " + tareasCreadas.size() + " tareas") + " con sus subtareas.");
        RespuestaCopilotoIaData respuesta = new RespuestaCopilotoIaData(true, mensajeFinal, tareasCreadas);
        respuesta.setAccion("CREAR_TAREAS");
        return respuesta;
    }

    private RespuestaCopilotoIaData ejecutarRecomendacion(JsonNode root, String mensajeModelo,
                                                          String mensajeUsuario, Map<Long, TareaData> tareasPorId,
                                                          Map<Long, String> nombresEquipoPorId) {
        List<TareaData> recomendadas = resolverTareasPropiasPorIds(root.path("tareasIds"), tareasPorId);
        String fallback = recomendadas.isEmpty()
                ? "Ahora mismo no tienes tareas pendientes que priorizar."
                : "¡Claro! Estas son las tareas que te recomiendo abordar ahora:";
        String mensajeFinal = limpiarMensajeRespuesta(mensajeModelo, mensajeUsuario, fallback);
        RespuestaCopilotoIaData respuesta = new RespuestaCopilotoIaData(true, mensajeFinal, Collections.emptyList());
        respuesta.setAccion("RECOMENDAR");
        respuesta.setTareasRecomendadas(recomendadas);
        respuesta.setNombresEquipoPorId(nombresEquipoPorId);
        return respuesta;
    }

    private RespuestaCopilotoIaData ejecutarEliminacion(JsonNode root, String mensajeModelo,
                                                        String mensajeUsuario, Map<Long, TareaData> tareasPorId) {
        Set<Long> idsAEliminar = new LinkedHashSet<>();
        String filtroEstado = normalizarEstado(root.path("filtroEstado").asText(null));
        if (filtroEstado != null) {
            for (TareaData t : tareasPorId.values()) {
                if (t.getEquipoId() == null && filtroEstado.equals(t.getEstado())) {
                    idsAEliminar.add(t.getId());
                }
            }
        }
        for (TareaData t : resolverTareasPropiasPorIds(root.path("tareasIds"), tareasPorId)) {
            if (t.getEquipoId() == null) {
                idsAEliminar.add(t.getId());
            }
        }

        List<TareaData> pendientes = new ArrayList<>();
        for (Long id : idsAEliminar) {
            TareaData tarea = tareasPorId.get(id);
            if (tarea != null && tarea.getEquipoId() == null) {
                pendientes.add(tarea);
            }
        }

        RespuestaCopilotoIaData respuesta = new RespuestaCopilotoIaData(true, "", Collections.emptyList());
        respuesta.setAccion("ELIMINAR_TAREAS");
        if (pendientes.isEmpty()) {
            respuesta.setMensaje("No he encontrado ninguna tarea personal que coincida para eliminar.");
            return respuesta;
        }

        respuesta.setRequiereConfirmacion(true);
        respuesta.setTareasPendientesEliminar(pendientes);
        respuesta.setMensaje("He encontrado "
                + (pendientes.size() == 1 ? "1 tarea personal" : pendientes.size() + " tareas personales")
                + " para eliminar. Revisa la lista y confirma si quieres borrarlas definitivamente.");
        return respuesta;
    }

    @Transactional
    public RespuestaCopilotoIaData confirmarEliminacionTareasCopiloto(Long idUsuario, List<Long> tareasIds) {
        validarUsuarioExiste(idUsuario);
        Map<Long, TareaData> personalesPorId = new LinkedHashMap<>();
        for (TareaData t : tareaService.allTareasUsuario(idUsuario)) {
            if (t.getEquipoId() == null) {
                personalesPorId.put(t.getId(), t);
            }
        }

        List<TareaData> eliminadas = new ArrayList<>();
        if (tareasIds != null) {
            Set<Long> unicos = new LinkedHashSet<>(tareasIds);
            for (Long id : unicos) {
                TareaData tarea = personalesPorId.get(id);
                if (tarea != null) {
                    tareaService.borraTarea(id);
                    eliminadas.add(tarea);
                }
            }
        }

        String mensaje = eliminadas.isEmpty()
                ? "No se ha eliminado ninguna tarea."
                : "¡Hecho! He eliminado " + (eliminadas.size() == 1 ? "1 tarea." : eliminadas.size() + " tareas.");
        RespuestaCopilotoIaData respuesta = new RespuestaCopilotoIaData(true, mensaje, Collections.emptyList());
        respuesta.setAccion("ELIMINAR_TAREAS");
        respuesta.setTareasEliminadas(eliminadas);
        return respuesta;
    }

    private RespuestaCopilotoIaData ejecutarCambioEstado(Long idUsuario, JsonNode root, String mensajeModelo,
                                                         String mensajeUsuario, Map<Long, TareaData> tareasPorId,
                                                         Map<Long, String> nombresEquipoPorId) {
        String nuevoEstado = normalizarEstado(root.path("nuevoEstado").asText(null));
        List<TareaData> objetivo = resolverTareasPropiasPorIds(root.path("tareasIds"), tareasPorId);
        List<TareaData> actualizadas = new ArrayList<>();

        if (nuevoEstado != null) {
            for (TareaData t : objetivo) {
                if (t.getEquipoId() != null) {
                    actualizadas.add(tareaService.cambiarEstadoTareaEquipo(t.getEquipoId(), idUsuario, t.getId(), nuevoEstado));
                } else {
                    actualizadas.add(tareaService.cambiarEstadoTarea(idUsuario, t.getId(), nuevoEstado));
                }
            }
        }

        String fallback = actualizadas.isEmpty()
                ? "No he podido identificar qué tarea actualizar o a qué estado cambiarla."
                : "¡Hecho! He actualizado " + (actualizadas.size() == 1 ? "1 tarea" : actualizadas.size() + " tareas")
                  + " al estado " + nuevoEstado + ".";
        String mensajeFinal = actualizadas.isEmpty()
                ? fallback
                : limpiarMensajeRespuesta(mensajeModelo, mensajeUsuario, fallback);
        RespuestaCopilotoIaData respuesta = new RespuestaCopilotoIaData(true, mensajeFinal, Collections.emptyList());
        respuesta.setAccion("CAMBIAR_ESTADO");
        respuesta.setTareasActualizadas(actualizadas);
        respuesta.setNombresEquipoPorId(nombresEquipoPorId);
        return respuesta;
    }

    private List<TareaData> resolverTareasPropiasPorIds(JsonNode idsNode, Map<Long, TareaData> tareasPorId) {
        List<TareaData> resultado = new ArrayList<>();
        if (idsNode == null || !idsNode.isArray()) {
            return resultado;
        }
        Set<Long> vistos = new LinkedHashSet<>();
        for (JsonNode n : idsNode) {
            if (n.canConvertToLong()) {
                long id = n.asLong();
                if (vistos.add(id) && tareasPorId.containsKey(id)) {
                    resultado.add(tareasPorId.get(id));
                }
            }
        }
        return resultado;
    }

    private String limpiarMensajeRespuesta(String mensajeModelo, String mensajeUsuario, String fallback) {
        if (mensajeModelo == null || mensajeModelo.trim().isEmpty()) {
            return fallback;
        }
        if (mensajeModelo.trim().equalsIgnoreCase(mensajeUsuario.trim())) {
            return fallback;
        }
        return mensajeModelo.trim();
    }

    private String normalizarEstado(String estado) {
        if (estado == null || estado.trim().isEmpty() || "null".equalsIgnoreCase(estado.trim())) {
            return null;
        }
        String e = estado.trim().toLowerCase(Locale.ROOT);
        if (e.equals("pendiente")) return Tarea.ESTADO_PENDIENTE;
        if (e.equals("en progreso") || e.equals("progreso")) return Tarea.ESTADO_EN_PROGRESO;
        if (e.equals("completada") || e.equals("completadas") || e.equals("hecha")) return Tarea.ESTADO_COMPLETADA;
        if (e.equals("cancelada") || e.equals("canceladas")) return Tarea.ESTADO_CANCELADA;
        return null;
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
