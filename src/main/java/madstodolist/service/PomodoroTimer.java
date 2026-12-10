package madstodolist.service;

public class PomodoroTimer {

    public enum Periodo {
        TRABAJO(25 * 60),
        DESCANSO_CORTO(5 * 60);

        private final int segundos;

        Periodo(int segundos) {
            this.segundos = segundos;
        }

        public int getSegundos() {
            return segundos;
        }
    }

    private Periodo periodoActual = Periodo.TRABAJO;
    private int segundosRestantes = periodoActual.getSegundos();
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

    public void completarPeriodo() {
        enMarcha = false;
        if (periodoActual == Periodo.TRABAJO) {
            periodoActual = Periodo.DESCANSO_CORTO;
        } else {
            periodoActual = Periodo.TRABAJO;
        }
        segundosRestantes = periodoActual.getSegundos();
    }

    public void tick() {
        if (enMarcha) {
            segundosRestantes--;
        }
    }
}
