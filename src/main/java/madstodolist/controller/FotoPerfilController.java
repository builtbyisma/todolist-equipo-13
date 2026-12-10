package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.FotoPerfilData;
import madstodolist.service.FotoPerfilService;
import madstodolist.service.FotoPerfilServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.DigestUtils;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

@Controller
public class FotoPerfilController {

    private static final String FOTO_PREDETERMINADA = "static/img/perfil-predeterminado.svg";

    @Autowired
    private FotoPerfilService fotoPerfilService;

    @Autowired
    private ManagerUserSession managerUserSession;

    private Long comprobarUsuarioLogeado() {
        Long usuarioId = managerUserSession.usuarioLogeado();
        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }
        return usuarioId;
    }

    // Cualquier usuario logeado puede ver la foto de los demás
    @GetMapping("/usuarios/{id}/foto")
    public ResponseEntity<byte[]> verFoto(@PathVariable("id") Long idUsuario) throws IOException {
        comprobarUsuarioLogeado();
        FotoPerfilData foto = fotoPerfilService.obtenerFoto(idUsuario);
        if (foto == null) {
            foto = fotoPredeterminada();
        }
        // La URL no cambia al cambiar la foto: el navegador debe comprobar siempre
        // si su copia sigue siendo válida, y solo la descarga de nuevo si no lo es
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.getTipo()))
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(DigestUtils.md5DigestAsHex(foto.getContenido()))
                .header("X-Content-Type-Options", "nosniff")
                .body(foto.getContenido());
    }

    // La foto que se modifica o elimina es siempre la del usuario de la sesión,
    // por lo que no es posible actuar sobre la de otro usuario
    @PostMapping("/cuenta/foto")
    public String guardarFoto(@RequestParam("foto") MultipartFile archivo,
                              RedirectAttributes flash) throws IOException {
        Long usuarioId = comprobarUsuarioLogeado();
        try {
            fotoPerfilService.guardarFoto(usuarioId, archivo.getBytes());
            flash.addFlashAttribute("mensaje", "Foto de perfil actualizada correctamente");
        } catch (FotoPerfilServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/cuenta";
    }

    @PostMapping("/cuenta/foto/eliminar")
    public String eliminarFoto(RedirectAttributes flash) {
        fotoPerfilService.eliminarFoto(comprobarUsuarioLogeado());
        flash.addFlashAttribute("mensaje", "Foto de perfil eliminada correctamente");
        return "redirect:/cuenta";
    }

    private FotoPerfilData fotoPredeterminada() throws IOException {
        byte[] contenido = StreamUtils.copyToByteArray(
                new ClassPathResource(FOTO_PREDETERMINADA).getInputStream());
        return new FotoPerfilData(contenido, "image/svg+xml");
    }
}
