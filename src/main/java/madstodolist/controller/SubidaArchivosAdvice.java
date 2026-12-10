package madstodolist.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// El servidor rechaza los archivos demasiado grandes antes de llegar al controller,
// por lo que el error no se puede capturar en FotoPerfilController
@ControllerAdvice
public class SubidaArchivosAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoDemasiadoGrande(RedirectAttributes flash) {
        flash.addFlashAttribute("error", "La foto no puede superar los 2 MB");
        return "redirect:/cuenta";
    }
}
