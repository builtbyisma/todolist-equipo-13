package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

public class PomodoroTimerTest {

    @Test
    public void iniciaConUnaSesionDeTrabajoDe25Minutos() {
        PomodoroTimer temporizador = new PomodoroTimer();

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.TRABAJO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
    }

    @Test
    public void iniciaLaCuentaAtras() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.iniciar();
        temporizador.tick();

        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60 - 1);
    }

    @Test
    public void pausaLaCuentaAtras() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.iniciar();
        temporizador.tick();
        temporizador.pausar();
        temporizador.tick();

        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60 - 1);
    }

    @Test
    public void reanudaLaCuentaAtras() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.iniciar();
        temporizador.tick();
        temporizador.pausar();
        temporizador.reanudar();
        temporizador.tick();

        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60 - 2);
    }

    @Test
    public void completaElTrabajoYOfreceDescansoCorto() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.completarPeriodo();

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.DESCANSO_CORTO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(5 * 60);
    }

    @Test
    public void completaElDescansoCortoYOfreceTrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.completarPeriodo();
        temporizador.completarPeriodo();

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.TRABAJO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
    }

    @Test
    public void ofreceDescansoLargoTrasCuatroSesionesDeTrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        for (int i = 0; i < 4; i++) {
            temporizador.completarPeriodo();
            if (i < 3) {
                temporizador.completarPeriodo();
            }
        }

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.DESCANSO_LARGO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(15 * 60);
    }

    @Test
    public void alLlegarACeroCompletaElPeriodoDeTrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.iniciar();
        for (int i = 0; i < 25 * 60; i++) {
            temporizador.tick();
        }

        assertThat(temporizador.getSegundosRestantes()).isEqualTo(5 * 60);
        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.DESCANSO_CORTO);
    }

    @Test
    public void finalizarManualmenteDetieneLaSesionActual() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.iniciar();
        temporizador.tick();
        temporizador.finalizarSesionActual();

        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.TRABAJO);
    }

    @Test
    public void cuentaLasSesionesDeTrabajoCompletadas() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.completarPeriodo();
        temporizador.completarPeriodo();
        temporizador.completarPeriodo();

        assertThat(temporizador.getSesionesCompletadas()).isEqualTo(2);
    }

    @Test
    public void completaElDescansoLargoYOfreceTrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        for (int i = 0; i < 4; i++) {
            temporizador.completarPeriodo();
            if (i < 3) {
                temporizador.completarPeriodo();
            }
        }
        temporizador.completarPeriodo();

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.TRABAJO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
    }

    @Test
    public void finalizarDescansoCortoNoCompletaUnaSesionDeTrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.completarPeriodo();
        temporizador.finalizarSesionActual();

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.DESCANSO_CORTO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(5 * 60);
        assertThat(temporizador.getSesionesCompletadas()).isEqualTo(1);
    }

    @Test
    public void alFinalizarElDescansoCortoVuelveATrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.completarPeriodo();
        temporizador.iniciar();
        for (int i = 0; i < 5 * 60; i++) {
            temporizador.tick();
        }

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.TRABAJO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
        assertThat(temporizador.getSesionesCompletadas()).isEqualTo(1);
    }

    @Test
    public void alFinalizarElDescansoLargoVuelveATrabajo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        for (int i = 0; i < 4; i++) {
            temporizador.completarPeriodo();
            if (i < 3) {
                temporizador.completarPeriodo();
            }
        }
        temporizador.completarPeriodo();

        assertThat(temporizador.getPeriodoActual()).isEqualTo(PomodoroTimer.Periodo.TRABAJO);
        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
        assertThat(temporizador.getSesionesCompletadas()).isEqualTo(4);
    }

    @Test
    public void variosTicksPausadosNoModificanElTiempo() {
        PomodoroTimer temporizador = new PomodoroTimer();

        temporizador.iniciar();
        temporizador.pausar();
        for (int i = 0; i < 10; i++) {
            temporizador.tick();
        }

        assertThat(temporizador.getSegundosRestantes()).isEqualTo(25 * 60);
    }
}
