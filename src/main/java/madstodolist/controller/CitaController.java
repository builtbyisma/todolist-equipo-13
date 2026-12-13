package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.UsuarioData;
import madstodolist.service.CitaService;
import madstodolist.service.CitaServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

@Controller
public class CitaController {

    @Autowired
    CitaService citaService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    ManagerUserSession managerUserSession;

    private Long usuarioLogeado() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        return idUsuario;
    }

    @GetMapping("/citas")
    public String listaCitas(Model model) {
        Long idUsuario = usuarioLogeado();
        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("citas", citaService.citasUsuario(idUsuario));
        return "listaCitas";
    }

    @GetMapping("/citas/nueva")
    public String formNuevaCita(Model model) {
        Long idUsuario = usuarioLogeado();
        model.addAttribute("usuario", usuarioService.findById(idUsuario));
        return "formCita";
    }

    @PostMapping("/citas/nueva")
    public String nuevaCita(@RequestParam("email") String email,
                            @RequestParam("motivo") String motivo,
                            @RequestParam("fechaHora") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaHora,
                            Model model, RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            citaService.enviarCita(idUsuario, email, motivo, fechaHora);
            flash.addFlashAttribute("mensaje", "Cita enviada correctamente");
            return "redirect:/citas";
        } catch (CitaServiceException ex) {
            model.addAttribute("usuario", usuarioService.findById(idUsuario));
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("email", email);
            model.addAttribute("motivo", motivo);
            model.addAttribute("fechaHora", fechaHora);
            return "formCita";
        }
    }
}