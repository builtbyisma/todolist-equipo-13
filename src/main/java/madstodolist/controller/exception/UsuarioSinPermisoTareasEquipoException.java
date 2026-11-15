package madstodolist.controller.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.FORBIDDEN, reason = "No tienes permiso para gestionar tareas de este equipo")
public class UsuarioSinPermisoTareasEquipoException extends RuntimeException {
}
