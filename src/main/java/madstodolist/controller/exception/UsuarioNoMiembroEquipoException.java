package madstodolist.controller.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.FORBIDDEN, reason = "No tienes acceso a este equipo")
public class UsuarioNoMiembroEquipoException extends RuntimeException {
}
