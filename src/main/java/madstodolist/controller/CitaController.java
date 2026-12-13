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
import org.springframework.web.bind.annotation.PathVariable;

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

    @PostMapping("/citas/{idCita}/aceptar")
    public String aceptarCita(@PathVariable("idCita") Long idCita, RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            citaService.aceptarCita(idUsuario, idCita);
            flash.addFlashAttribute("mensaje", "Cita aceptada. Se ha creado una tarea en tu lista");
        } catch (CitaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/citas";
    }

    @PostMapping("/citas/{idCita}/rechazar")
    public String rechazarCita(@PathVariable("idCita") Long idCita, RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            citaService.rechazarCita(idUsuario, idCita);
            flash.addFlashAttribute("mensaje", "Cita rechazada");
        } catch (CitaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/citas";
    }

    @PostMapping("/citas/{idCita}/cancelar")
    public String cancelarCita(@PathVariable("idCita") Long idCita, RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            citaService.cancelarCita(idUsuario, idCita);
            flash.addFlashAttribute("mensaje", "Cita cancelada");
        } catch (CitaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/citas";
    }

    @GetMapping("/notificaciones")
    public String listaNotificaciones(Model model) {
        Long idUsuario = usuarioLogeado();
        model.addAttribute("usuario", usuarioService.findById(idUsuario));
        model.addAttribute("notificaciones", citaService.notificacionesUsuario(idUsuario));
        return "listaNotificaciones";
    }

    @PostMapping("/notificaciones/{idNotificacion}/leida")
    public String marcarNotificacionLeida(@PathVariable("idNotificacion") Long idNotificacion,
                                          RedirectAttributes flash) {
        Long idUsuario = usuarioLogeado();
        try {
            citaService.marcarNotificacionLeida(idUsuario, idNotificacion);
        } catch (CitaServiceException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/notificaciones";
    }
}