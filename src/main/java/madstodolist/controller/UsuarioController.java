package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoAdministradorException;
import madstodolist.controller.exception.UsuarioNotFoundException;
import madstodolist.dto.UsuarioData;
import madstodolist.model.FotoPerfil;
import madstodolist.service.FotoPerfilService;
import madstodolist.service.UsuarioService;

import javax.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.EditarPerfilData;
import madstodolist.service.UsuarioServiceException;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.validation.BindingResult;

@Controller
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private FotoPerfilService fotoPerfilService;

    @Autowired
    private ManagerUserSession managerUserSession;

    private UsuarioData comprobarAdministrador() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario != null ? usuarioService.findById(idUsuario) : null;
        if (usuario == null || !usuario.isAdministrador()) {
            throw new UsuarioNoAdministradorException();
        }
        return usuario;
    }

    @GetMapping("/registrados")
    public String listadoUsuarios(Model model) {
        UsuarioData usuario = comprobarAdministrador();
        model.addAttribute("usuario", usuario);
        model.addAttribute("usuarios", usuarioService.findAll());
        return "listaUsuarios";
    }

    @GetMapping("/registrados/{id}")
    public String descripcionUsuario(@PathVariable("id") Long idUsuario, Model model) {
        UsuarioData usuarioLogeado = comprobarAdministrador();
        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNotFoundException();
        }
        model.addAttribute("usuarioDescripcion", usuario);
        model.addAttribute("usuario", usuarioLogeado);
        return "descripcionUsuario";
    }

    @PostMapping("/registrados/{id}/bloqueo")
    public String cambiarBloqueo(@PathVariable("id") Long idUsuario,
                                 @RequestParam boolean bloqueado) {
        comprobarAdministrador();
        UsuarioData usuario = usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNotFoundException();
        }
        if (bloqueado && usuario.isAdministrador()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede bloquear al administrador");
        }
        usuarioService.cambiarBloqueo(idUsuario, bloqueado);
        return "redirect:/registrados";
    }

    @GetMapping("/cuenta")
    public String mostrarPerfilPropio(Model model) {

        // Obtener el usuario de la sesión
        Long usuarioId = managerUserSession.usuarioLogeado();

        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Consultar los datos del perfil
        UsuarioData perfil = usuarioService.consultarPerfil(usuarioId);

        if (perfil == null) {
            throw new UsuarioNoLogeadoException();
        }

        model.addAttribute("usuario", perfil);
        model.addAttribute("perfil", perfil);
        model.addAttribute("tieneFoto", fotoPerfilService.tieneFoto(usuarioId));
        model.addAttribute("maxBytesFoto", FotoPerfil.MAX_BYTES);

        return "perfilPropio";
    }

    @GetMapping("/cuenta/editar")
    public String mostrarFormularioEditarPerfil(Model model) {

        // Obtener el usuario autenticado
        Long usuarioId = managerUserSession.usuarioLogeado();

        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Recuperar los datos actuales del perfil
        UsuarioData perfil = usuarioService.consultarPerfil(usuarioId);

        if (perfil == null) {
            throw new UsuarioNoLogeadoException();
        }

        model.addAttribute("usuario", perfil);
        EditarPerfilData datos = new EditarPerfilData();
        datos.setNombre(perfil.getNombre());
        datos.setEmail(perfil.getEmail());
        datos.setFechaNacimiento(perfil.getFechaNacimiento());

        model.addAttribute("editarPerfilData", datos);

        return "formEditarPerfil";
    }

    @PostMapping("/cuenta/editar")
    public String guardarPerfil(
            @ModelAttribute("editarPerfilData") EditarPerfilData datos,
            BindingResult result,
            Model model) {

        // Comprobar que existe un usuario autenticado
        Long usuarioId = managerUserSession.usuarioLogeado();

        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Recuperar el usuario para mostrar el menú
        UsuarioData usuario = usuarioService.consultarPerfil(usuarioId);

        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }

        if (result.hasErrors()) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("error", "Revisa los datos introducidos en el formulario");
            return "formEditarPerfil";
        }

        // Preparar únicamente los campos modificables
        UsuarioData cambios = new UsuarioData();
        cambios.setNombre(datos.getNombre());
        cambios.setEmail(datos.getEmail());
        cambios.setFechaNacimiento(datos.getFechaNacimiento());

        try {
            usuarioService.modificarDatosUsuario(usuarioId, cambios);
        } catch (UsuarioServiceException ex) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("error", ex.getMessage());
            return "formEditarPerfil";
        }

        return "redirect:/cuenta";
    }

    @GetMapping("/cuenta/eliminar")
    public String confirmarEliminarCuenta(Model model) {

        // Comprobar que el usuario ha iniciado sesión
        Long usuarioId = managerUserSession.usuarioLogeado();

        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Recuperar únicamente el perfil propio
        UsuarioData perfil = usuarioService.consultarPerfil(usuarioId);

        if (perfil == null) {
            throw new UsuarioNoLogeadoException();
        }

        model.addAttribute("usuario", perfil);
        model.addAttribute("perfil", perfil);

        return "confirmarEliminarCuenta";
    }


    @PostMapping("/cuenta/eliminar")
    public String eliminarCuenta(
            @RequestParam(defaultValue = "false") boolean confirmar,
            Model model,
            HttpSession session) {

        // Comprobar que el usuario ha iniciado sesión
        Long usuarioId = managerUserSession.usuarioLogeado();

        if (usuarioId == null) {
            throw new UsuarioNoLogeadoException();
        }

        // Recuperar el perfil del usuario autenticado
        UsuarioData perfil = usuarioService.consultarPerfil(usuarioId);

        if (perfil == null) {
            throw new UsuarioNoLogeadoException();
        }

        // No eliminar la cuenta sin confirmación explícita
        if (!confirmar) {
            return "redirect:/cuenta/eliminar";
        }

        // Eliminar la cuenta utilizando el servicio existente
        try {
            usuarioService.eliminarCuenta(usuarioId);
        } catch (UsuarioServiceException ex) {
            model.addAttribute("usuario", perfil);
            model.addAttribute("perfil", perfil);
            model.addAttribute("error", ex.getMessage());
            return "confirmarEliminarCuenta";
        }

        // Invalidar la sesión después de eliminar la cuenta
        session.invalidate();

        return "redirect:/login";
    }
}
