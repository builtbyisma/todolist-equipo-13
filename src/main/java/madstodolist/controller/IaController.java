package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNotFoundException;
import madstodolist.dto.ProgresoSubtareasData;
import madstodolist.dto.RespuestaCopilotoIaData;
import madstodolist.dto.SubtareaData;
import madstodolist.dto.SubtareaSugeridaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.IaService;
import madstodolist.service.IaServiceException;
import madstodolist.service.SubtareaService;
import madstodolist.service.UsuarioService;
import madstodolist.service.ai.LlmProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class IaController {

    @Autowired
    private ManagerUserSession managerUserSession;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private IaService iaService;

    @Autowired
    private SubtareaService subtareaService;

    @Autowired
    private LlmProvider llmProvider;

    private Long obtenerUsuarioLogeadoObligatorio() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        return idUsuario;
    }

    @GetMapping("/copiloto")
    public String vistaCopilotoIa(Model model) {
        Long idUsuario = obtenerUsuarioLogeadoObligatorio();
        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNotFoundException();
        }
        model.addAttribute("usuario", usuario);
        model.addAttribute("modeloIa", llmProvider.getModelo());
        model.addAttribute("proveedorIa", llmProvider.getNombreProveedor());
        return "copilotoIa";
    }

    @PostMapping("/ia/tareas/descripcion")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generarDescripcion(@RequestBody(required = false) Map<String, String> payload) {
        Long idUsuario = obtenerUsuarioLogeadoObligatorio();
        String titulo = payload != null ? payload.get("titulo") : null;
        String contexto = payload != null ? payload.get("contexto") : null;
        try {
            String descripcion = iaService.generarDescripcionTarea(idUsuario, titulo, contexto);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("descripcion", descripcion);
            return ResponseEntity.ok(body);
        } catch (IaServiceException e) {
            return responderErrorIa(e);
        }
    }

    @PostMapping("/ia/tareas/subtareas")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> sugerirSubtareas(@RequestBody(required = false) Map<String, String> payload) {
        Long idUsuario = obtenerUsuarioLogeadoObligatorio();
        String titulo = payload != null ? payload.get("titulo") : null;
        String descripcion = payload != null ? payload.get("descripcion") : null;
        try {
            List<SubtareaSugeridaData> sugeridas = iaService.generarSubtareas(idUsuario, titulo, descripcion);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("subtareas", sugeridas);
            return ResponseEntity.ok(body);
        } catch (IaServiceException e) {
            return responderErrorIa(e);
        }
    }

    @PostMapping("/ia/tareas/{idTarea}/subtareas/generar")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> generarYGuardarSubtareas(@PathVariable("idTarea") Long idTarea) {
        Long idUsuario = obtenerUsuarioLogeadoObligatorio();
        try {
            List<SubtareaData> generadas = iaService.generarYGuardarSubtareasEnTarea(idUsuario, idTarea);
            List<SubtareaData> todas = subtareaService.subtareasTarea(idTarea);
            ProgresoSubtareasData progreso = subtareaService.progresoSubtareas(idTarea);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("generadas", generadas);
            body.put("subtareas", todas);
            body.put("progreso", progreso);
            return ResponseEntity.ok(body);
        } catch (IaServiceException e) {
            return responderErrorIa(e);
        }
    }

    @PostMapping("/ia/copiloto/mensaje")
    @ResponseBody
    public ResponseEntity<?> procesarMensajeCopiloto(@RequestBody(required = false) Map<String, Object> payload) {
        Long idUsuario = obtenerUsuarioLogeadoObligatorio();
        String mensaje = payload != null && payload.get("mensaje") != null
                ? String.valueOf(payload.get("mensaje"))
                : null;
        List<Map<String, String>> historial = extraerHistorial(payload);
        try {
            RespuestaCopilotoIaData respuesta = iaService.procesarMensajeCopiloto(idUsuario, mensaje, historial);
            return ResponseEntity.ok(respuesta);
        } catch (IaServiceException e) {
            return responderErrorIa(e);
        }
    }

    private List<Map<String, String>> extraerHistorial(Map<String, Object> payload) {
        List<Map<String, String>> historial = new ArrayList<>();
        if (payload == null || !(payload.get("historial") instanceof List<?>)) {
            return historial;
        }
        for (Object item : (List<?>) payload.get("historial")) {
            if (item instanceof Map<?, ?>) {
                Map<?, ?> raw = (Map<?, ?>) item;
                Object rol = raw.get("rol");
                Object texto = raw.get("texto");
                if (texto != null && !String.valueOf(texto).trim().isEmpty()) {
                    Map<String, String> turno = new LinkedHashMap<>();
                    turno.put("rol", rol != null ? String.valueOf(rol) : "user");
                    turno.put("texto", String.valueOf(texto));
                    historial.add(turno);
                }
            }
        }
        return historial;
    }

    @PostMapping("/ia/copiloto/confirmar-eliminacion")
    @ResponseBody
    public ResponseEntity<?> confirmarEliminacionCopiloto(@RequestBody(required = false) Map<String, Object> payload) {
        Long idUsuario = obtenerUsuarioLogeadoObligatorio();
        List<Long> ids = new ArrayList<>();
        if (payload != null && payload.get("tareasIds") instanceof List<?>) {
            for (Object item : (List<?>) payload.get("tareasIds")) {
                if (item instanceof Number) {
                    ids.add(((Number) item).longValue());
                } else if (item instanceof String) {
                    try {
                        ids.add(Long.parseLong(((String) item).trim()));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        try {
            RespuestaCopilotoIaData respuesta = iaService.confirmarEliminacionTareasCopiloto(idUsuario, ids);
            return ResponseEntity.ok(respuesta);
        } catch (IaServiceException e) {
            return responderErrorIa(e);
        }
    }

    private ResponseEntity<Map<String, Object>> responderErrorIa(IaServiceException e) {
        String msg = e.getMessage() != null ? e.getMessage() : "No se pudo completar la petición de IA.";
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        String lower = msg.toLowerCase();
        if (lower.contains("permisos")) {
            status = HttpStatus.FORBIDDEN;
        } else if (lower.contains("no existe la tarea")) {
            status = HttpStatus.NOT_FOUND;
        } else if (lower.contains("obligatorio") || lower.contains("título")) {
            status = HttpStatus.BAD_REQUEST;
        }
        return ResponseEntity.status(status).body(Collections.singletonMap("error", msg));
    }
}
