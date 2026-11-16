package madstodolist.controller.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.BAD_REQUEST, reason = "El usuario asignado no pertenece al equipo")
public class UsuarioAsignadoNoMiembroEquipoException extends RuntimeException {
}
