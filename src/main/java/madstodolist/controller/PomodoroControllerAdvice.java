package madstodolist.controller;

import madstodolist.service.PomodoroTimer;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import javax.servlet.http.HttpSession;

@ControllerAdvice
public class PomodoroControllerAdvice {

    @ModelAttribute("temporizadorPomodoro")
    public PomodoroTimer temporizadorPomodoro(HttpSession session) {
        return (PomodoroTimer) session.getAttribute("pomodoroTimer");
    }

    @ModelAttribute("pomodoroEnMarcha")
    public boolean pomodoroEnMarcha(HttpSession session) {
        PomodoroTimer temporizador = (PomodoroTimer) session.getAttribute("pomodoroTimer");
        return temporizador != null && temporizador.isEnMarcha();
    }

    @ModelAttribute("pomodoroSegundos")
    public int pomodoroSegundos(HttpSession session) {
        PomodoroTimer temporizador = (PomodoroTimer) session.getAttribute("pomodoroTimer");
        return temporizador == null ? 25 * 60 : temporizador.getSegundosRestantes();
    }
}
