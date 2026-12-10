package madstodolist.service;

public class PomodoroTimer {

    public enum Periodo {
        TRABAJO
    }

    private final Periodo periodoActual = Periodo.TRABAJO;
    private final int segundosRestantes = 25 * 60;

    public Periodo getPeriodoActual() {
        return periodoActual;
    }

    public int getSegundosRestantes() {
        return segundosRestantes;
    }
}
