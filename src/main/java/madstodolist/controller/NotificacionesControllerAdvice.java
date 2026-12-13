package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.service.CitaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class NotificacionesControllerAdvice {

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    CitaService citaService;

    @ModelAttribute("notificacionesNoLeidas")
    public long notificacionesNoLeidas() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            return 0;
        }
        return citaService.notificacionesUsuario(idUsuario).stream()
                .filter(notificacion -> !notificacion.isLeida())
                .count();
    }
}