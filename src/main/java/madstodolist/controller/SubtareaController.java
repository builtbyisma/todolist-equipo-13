package madstodolist.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.TareaData;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.SubtareaService;
import madstodolist.service.SubtareaServiceException;
import madstodolist.service.TareaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.HashMap;
import java.util.Map;

@Controller
public class SubtareaController {

    @Autowired
    SubtareaService subtareaService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    ManagerUserSession managerUserSession;

    private Long usuarioLogeado() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        return idUsuario;
    }

    private String volverAlDetalle(Long idTarea) {
        return "redirect:/tareas/" + idTarea + "#subtareas";
    }

    private void comprobarPermisoConsultaTarea(Long idUsuario, Long idTarea) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        if (tarea.getEquipoId() != null) {
            try {
                equipoService.obtenerRolUsuario(tarea.getEquipoId(), idUsuario);
            } catch (EquipoServiceException ex) {
                throw new UsuarioNoMiembroEquipoException();
            }
        } else if (!idUsuario.equals(tarea.getUsuarioId())) {
            throw new UsuarioNoLogeadoException();
        }
    }

    private Map<String, Object> payloadSubtareas(Long idUsuario, Long idTarea) {
        Map<String, Object> body = new HashMap<>();
        body.put("subtareas", subtareaService.subtareasTarea(idTarea));
        body.put("progreso", subtareaService.progresoSubtareas(idTarea));
        body.put("puedeModificar", subtareaService.puedeModificarSubtareas(idUsuario, idTarea));
        return body;
    }

    private ResponseEntity<?> respuestaErrorAjax(SubtareaServiceException ex) {
        HttpStatus status = ex.getMessage() != null && ex.getMessage().contains("permisos")
                ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST;
        Map<String, Object> error = new HashMap<>();
        error.put("error", ex.getMessage());
        return ResponseEntity.status(status).body(error);
    }

    @GetMapping("/tareas/{idTarea}/subtareas/json")
    @ResponseBody
    public ResponseEntity<?> listarSubtareasJson(@PathVariable("idTarea") Long idTarea) {
        Long idUsuario = usuarioLogeado();
        comprobarPermisoConsultaTarea(idUsuario, idTarea);
        return ResponseEntity.ok(payloadSubtareas(idUsuario, idTarea));
    }

    @PostMapping(value = "/tareas/{idTarea}/subtareas", headers = "X-Requested-With=XMLHttpRequest")
    @ResponseBody
    public ResponseEntity<?> nuevaSubtareaAjax(@PathVariable("idTarea") Long idTarea,
                                               @RequestParam(value = "titulo", required = false) String titulo,
                                               @RequestParam(value = "descripcion", required = false) String descripcion) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.nuevaSubtarea(idUsuario, idTarea, titulo, descripcion);
            return ResponseEntity.ok(payloadSubtareas(idUsuario, idTarea));
        } catch (SubtareaServiceException ex) {
            return respuestaErrorAjax(ex);
        }
    }

    @PostMapping(value = "/tareas/{idTarea}/subtareas/{idSubtarea}/editar", headers = "X-Requested-With=XMLHttpRequest")
    @ResponseBody
    public ResponseEntity<?> editarSubtareaAjax(@PathVariable("idTarea") Long idTarea,
                                                @PathVariable("idSubtarea") Long idSubtarea,
                                                @RequestParam(value = "titulo", required = false) String titulo,
                                                @RequestParam(value = "descripcion", required = false) String descripcion) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.modificarSubtarea(idUsuario, idSubtarea, titulo, descripcion);
            return ResponseEntity.ok(payloadSubtareas(idUsuario, idTarea));
        } catch (SubtareaServiceException ex) {
            return respuestaErrorAjax(ex);
        }
    }

    @PostMapping(value = "/tareas/{idTarea}/subtareas/{idSubtarea}/estado", headers = "X-Requested-With=XMLHttpRequest")
    @ResponseBody
    public ResponseEntity<?> cambiarEstadoSubtareaAjax(@PathVariable("idTarea") Long idTarea,
                                                       @PathVariable("idSubtarea") Long idSubtarea,
                                                       @RequestParam("completada") boolean completada) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.cambiarEstadoSubtarea(idUsuario, idSubtarea, completada);
            return ResponseEntity.ok(payloadSubtareas(idUsuario, idTarea));
        } catch (SubtareaServiceException ex) {
            return respuestaErrorAjax(ex);
        }
    }

    @PostMapping(value = "/tareas/{idTarea}/subtareas/{idSubtarea}/eliminar", headers = "X-Requested-With=XMLHttpRequest")
    @ResponseBody
    public ResponseEntity<?> eliminarSubtareaAjax(@PathVariable("idTarea") Long idTarea,
                                                  @PathVariable("idSubtarea") Long idSubtarea) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.eliminarSubtarea(idUsuario, idSubtarea);
            return ResponseEntity.ok(payloadSubtareas(idUsuario, idTarea));
        } catch (SubtareaServiceException ex) {
            return respuestaErrorAjax(ex);
        }
    }

    @PostMapping("/tareas/{idTarea}/subtareas")
    public String nuevaSubtarea(@PathVariable("idTarea") Long idTarea,
                                @RequestParam(value = "titulo", required = false) String titulo,
                                @RequestParam(value = "descripcion", required = false) String descripcion,
                                RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.nuevaSubtarea(idUsuario, idTarea, titulo, descripcion);
            flash.addFlashAttribute("mensajeSubtarea", "Subtarea creada correctamente");
        } catch (SubtareaServiceException ex) {
            flash.addFlashAttribute("errorSubtarea", ex.getMessage());
        }
        return volverAlDetalle(idTarea);
    }

    @PostMapping("/tareas/{idTarea}/subtareas/{idSubtarea}/editar")
    public String editarSubtarea(@PathVariable("idTarea") Long idTarea,
                                 @PathVariable("idSubtarea") Long idSubtarea,
                                 @RequestParam(value = "titulo", required = false) String titulo,
                                 @RequestParam(value = "descripcion", required = false) String descripcion,
                                 RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.modificarSubtarea(idUsuario, idSubtarea, titulo, descripcion);
            flash.addFlashAttribute("mensajeSubtarea", "Subtarea modificada correctamente");
        } catch (SubtareaServiceException ex) {
            flash.addFlashAttribute("errorSubtarea", ex.getMessage());
        }
        return volverAlDetalle(idTarea);
    }

    @PostMapping("/tareas/{idTarea}/subtareas/{idSubtarea}/estado")
    public String cambiarEstadoSubtarea(@PathVariable("idTarea") Long idTarea,
                                        @PathVariable("idSubtarea") Long idSubtarea,
                                        @RequestParam("completada") boolean completada,
                                        RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.cambiarEstadoSubtarea(idUsuario, idSubtarea, completada);
            flash.addFlashAttribute("mensajeSubtarea",
                    completada ? "Subtarea marcada como completada" : "Subtarea marcada como pendiente");
        } catch (SubtareaServiceException ex) {
            flash.addFlashAttribute("errorSubtarea", ex.getMessage());
        }
        return volverAlDetalle(idTarea);
    }

    @PostMapping("/tareas/{idTarea}/subtareas/{idSubtarea}/eliminar")
    public String eliminarSubtarea(@PathVariable("idTarea") Long idTarea,
                                   @PathVariable("idSubtarea") Long idSubtarea,
                                   RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            subtareaService.eliminarSubtarea(idUsuario, idSubtarea);
            flash.addFlashAttribute("mensajeSubtarea", "Subtarea eliminada correctamente");
        } catch (SubtareaServiceException ex) {
            flash.addFlashAttribute("errorSubtarea", ex.getMessage());
        }
        return volverAlDetalle(idTarea);
    }
}