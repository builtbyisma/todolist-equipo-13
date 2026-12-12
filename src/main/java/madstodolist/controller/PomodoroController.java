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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.http.ResponseEntity;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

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
        model.addAttribute("ocultarWidgetPomodoro", true);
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
    public Object iniciar(@PathVariable(required = false) Long id,
                          @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                          HttpSession session) {
        comprobarUsuario(id);
        PomodoroTimer temporizador = temporizador(session);
        temporizador.iniciar();
        if ("XMLHttpRequest".equals(requestedWith)) {
            return estadoJson(temporizador);
        }
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/pausar", "/usuarios/{id}/pomodoro/pausar"})
    public Object pausar(@PathVariable(required = false) Long id,
                         @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                         HttpSession session) {
        comprobarUsuario(id);
        PomodoroTimer temporizador = temporizador(session);
        temporizador.pausar();
        if ("XMLHttpRequest".equals(requestedWith)) {
            return estadoJson(temporizador);
        }
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/reanudar", "/usuarios/{id}/pomodoro/reanudar"})
    public Object reanudar(@PathVariable(required = false) Long id,
                           @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                           HttpSession session) {
        comprobarUsuario(id);
        PomodoroTimer temporizador = temporizador(session);
        temporizador.reanudar();
        if ("XMLHttpRequest".equals(requestedWith)) {
            return estadoJson(temporizador);
        }
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/finalizar", "/usuarios/{id}/pomodoro/finalizar"})
    public Object finalizar(@PathVariable(required = false) Long id,
                            @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                            HttpSession session) {
        comprobarUsuario(id);
        PomodoroTimer temporizador = temporizador(session);
        temporizador.finalizarSesionActual();
        if ("XMLHttpRequest".equals(requestedWith)) {
            return estadoJson(temporizador);
        }
        return "redirect:" + rutaTemporizador(id);
    }

    @PostMapping({"/pomodoro/tick", "/usuarios/{id}/pomodoro/tick"})
    public Object tick(@PathVariable(required = false) Long id,
                       @RequestHeader(value = "X-Requested-With", required = false) String requestedWith,
                       HttpSession session) {
        comprobarUsuario(id);
        PomodoroTimer temporizador = temporizador(session);
        PomodoroTimer.Periodo periodoAnterior = temporizador.getPeriodoActual();
        temporizador.tick();
        if ("XMLHttpRequest".equals(requestedWith)) {
            boolean cambioSesion = periodoAnterior != temporizador.getPeriodoActual();
            return estadoJson(temporizador, cambioSesion);
        }
        return "redirect:" + rutaTemporizador(id);
    }

    private ResponseEntity<Map<String, Object>> estadoJson(PomodoroTimer temporizador) {
        return estadoJson(temporizador, false);
    }

    private ResponseEntity<Map<String, Object>> estadoJson(PomodoroTimer temporizador, boolean cambioSesion) {
        Map<String, Object> estado = new HashMap<>();
        estado.put("segundosRestantes", temporizador.getSegundosRestantes());
        estado.put("enMarcha", temporizador.isEnMarcha());
        estado.put("sesionesCompletadas", temporizador.getSesionesCompletadas());
        estado.put("periodo", temporizador.getPeriodoActual().name());
        estado.put("cambioSesion", cambioSesion);
        estado.put("mensajeSesion", mensajeCambioSesion(temporizador));
        return ResponseEntity.ok(estado);
    }

    private String mensajeCambioSesion(PomodoroTimer temporizador) {
        if (temporizador.getPeriodoActual() == PomodoroTimer.Periodo.TRABAJO) {
            return "Descanso terminado. Es hora de volver al trabajo.";
        }
        return "Periodo de trabajo terminado. Es hora de descansar.";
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
