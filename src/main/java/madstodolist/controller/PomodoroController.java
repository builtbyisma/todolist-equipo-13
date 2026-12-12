package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.UsuarioData;
import madstodolist.service.PomodoroTimer;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import javax.servlet.http.HttpSession;

@Controller
public class PomodoroController {

    private static final String TIMER_SESSION_KEY = "pomodoroTimer";

    @Autowired
    private ManagerUserSession managerUserSession;

    @Autowired
    private UsuarioService usuarioService;

    private PomodoroTimer temporizador(HttpSession session) {
        PomodoroTimer temporizador = (PomodoroTimer) session.getAttribute(TIMER_SESSION_KEY);
        if (temporizador == null) {
            temporizador = new PomodoroTimer();
            session.setAttribute(TIMER_SESSION_KEY, temporizador);
        }
        return temporizador;
    }

    private UsuarioData usuarioActual() {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        return usuario;
    }

    private void mostrarTemporizador(Model model, HttpSession session) {
        PomodoroTimer temporizador = temporizador(session);
        model.addAttribute("usuario", usuarioActual());
        model.addAttribute("temporizador", temporizador);
        model.addAttribute("periodoActual", temporizador.getPeriodoActual());
        model.addAttribute("descripcionPeriodo", descripcionPeriodo(temporizador.getPeriodoActual()));
        model.addAttribute("segundosRestantes", temporizador.getSegundosRestantes());
        model.addAttribute("sesionesCompletadas", temporizador.getSesionesCompletadas());
        model.addAttribute("enMarcha", temporizador.isEnMarcha());
    }

    private String descripcionPeriodo(PomodoroTimer.Periodo periodo) {
        switch (periodo) {
            case DESCANSO_CORTO:
                return "Descanso corto";
            case DESCANSO_LARGO:
                return "Descanso largo";
            default:
                return "Periodo de trabajo";
        }
    }

    @GetMapping({"/pomodoro", "/usuarios/{id}/pomodoro"})
    public String mostrar(@PathVariable(required = false) Long id, Model model, HttpSession session) {
        UsuarioData usuario = usuarioActual();
        if (id != null && !id.equals(usuario.getId())) {
            throw new UsuarioNoLogeadoException();
        }
        mostrarTemporizador(model, session);
        return "pomodoro";
    }

    @PostMapping({"/pomodoro/iniciar", "/usuarios/{id}/pomodoro/iniciar"})
    public String iniciar(@PathVariable(required = false) Long id, HttpSession session) {
        comprobarUsuario(id);
        temporizador(session).iniciar();
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/pausar", "/usuarios/{id}/pomodoro/pausar"})
    public String pausar(@PathVariable(required = false) Long id, HttpSession session) {
        comprobarUsuario(id);
        temporizador(session).pausar();
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/reanudar", "/usuarios/{id}/pomodoro/reanudar"})
    public String reanudar(@PathVariable(required = false) Long id, HttpSession session) {
        comprobarUsuario(id);
        temporizador(session).reanudar();
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/finalizar", "/usuarios/{id}/pomodoro/finalizar"})
    public String finalizar(@PathVariable(required = false) Long id, HttpSession session) {
        comprobarUsuario(id);
        temporizador(session).finalizarSesionActual();
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/tick", "/usuarios/{id}/pomodoro/tick"})
    public String tick(@PathVariable(required = false) Long id, HttpSession session) {
        comprobarUsuario(id);
        temporizador(session).tick();
        return "redirect:" + rutaTemporizador(id);
    }

    private void comprobarUsuario(Long id) {
        UsuarioData usuario = usuarioActual();
        if (id != null && !id.equals(usuario.getId())) {
            throw new UsuarioNoLogeadoException();
        }
    }

    private String rutaTemporizador(Long id) {
        return id == null ? "/pomodoro" : "/usuarios/" + id + "/pomodoro";
    }
}
