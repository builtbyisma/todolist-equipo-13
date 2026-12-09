package madstodolist.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.service.SubtareaService;
import madstodolist.service.SubtareaServiceException;

@Controller
public class SubtareaController {

    @Autowired
    SubtareaService subtareaService;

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