package madstodolist.service;

public class PomodoroTimer {

    public enum Periodo {
        TRABAJO(25 * 60),
        DESCANSO_CORTO(5 * 60),
        DESCANSO_LARGO(15 * 60);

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
    private int sesionesCompletadas;

    public Periodo getPeriodoActual() {
        return periodoActual;
    }

    public int getSegundosRestantes() {
        return segundosRestantes;
    }

    public int getSesionesCompletadas() {
        return sesionesCompletadas;
    }

    public boolean isEnMarcha() {
        return enMarcha;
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
            sesionesCompletadas++;
            if (sesionesCompletadas % 4 == 0) {
                periodoActual = Periodo.DESCANSO_LARGO;
            } else {
                periodoActual = Periodo.DESCANSO_CORTO;
            }
        } else {
            periodoActual = Periodo.TRABAJO;
        }
        segundosRestantes = periodoActual.getSegundos();
    }

    public void tick() {
        if (enMarcha) {
            segundosRestantes--;
            if (segundosRestantes == 0) {
                completarPeriodo();
            }
        }
    }

    public void finalizarSesionActual() {
        enMarcha = false;
        segundosRestantes = periodoActual.getSegundos();
    }
}
