package madstodolist.service;

public class PomodoroTimer {

    public enum Periodo {
        TRABAJO
    }

    private final Periodo periodoActual = Periodo.TRABAJO;
    private int segundosRestantes = 25 * 60;
    private boolean enMarcha;

    public Periodo getPeriodoActual() {
        return periodoActual;
    }

    public int getSegundosRestantes() {
        return segundosRestantes;
    }

    public void iniciar() {
        enMarcha = true;
    }

    public void pausar() {
        enMarcha = false;
    }

    public void reanudar() {
        enMarcha = true;
    }

    public void tick() {
        if (enMarcha) {
            segundosRestantes--;
        }
    }
}
