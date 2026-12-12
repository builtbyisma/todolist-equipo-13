package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.PomodoroTimer;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class PomodoroWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private UsuarioData registrarUsuario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("pomodoro@ua.es");
        usuario.setNombre("Usuario Pomodoro");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        return usuario;
    }

    @Test
    public void muestraElTemporizadorInicial() throws Exception {
        UsuarioData usuario = registrarUsuario();
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/usuarios/" + usuario.getId() + "/pomodoro").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pomodoro")))
                .andExpect(content().string(containsString("25:00")))
                .andExpect(content().string(containsString("bi-stopwatch")))
                .andExpect(content().string(containsString("href=\"/usuarios/" + usuario.getId() + "/pomodoro\"")))
                .andExpect(content().string(not(containsString("class=\"td-pomodoro-widget\""))))
                .andExpect(content().string(not(containsString("td-pomodoro-widget-link"))))
                .andExpect(content().string(containsString("Sesiones completadas: 0")));
    }

    @Test
    public void fueraDelTimerMuestraElWidgetEnLaBarraLateral() throws Exception {
        UsuarioData usuario = registrarUsuario();
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/about").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("class=\"td-pomodoro-widget\""))));

        mockMvc.perform(post("/usuarios/" + usuario.getId() + "/pomodoro/iniciar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(true));

        mockMvc.perform(get("/about").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"td-pomodoro-widget\"")))
                .andExpect(content().string(containsString("25:00")))
                .andExpect(content().string(containsString("data-tick-url=\"/usuarios/" + usuario.getId() + "/pomodoro/tick\"")));
    }

    @Test
    public void iniciarYPausarElTemporizadorRedirigeALaVista() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post(ruta + "/iniciar").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ruta));

        mockMvc.perform(post(ruta + "/tick").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ruta));

        mockMvc.perform(post(ruta + "/pausar").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ruta));

        mockMvc.perform(get(ruta).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reanudar")));
    }

    @Test
    public void finalizarRestableceLaSesionActual() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post(ruta + "/iniciar").session(session))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post(ruta + "/tick").session(session))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post(ruta + "/finalizar").session(session))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get(ruta).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("25:00")));
    }

    @Test
    public void otroUsuarioNoPuedeAbrirElTemporizador() throws Exception {
        UsuarioData usuario = registrarUsuario();

        mockMvc.perform(get("/usuarios/" + (usuario.getId() + 1000) + "/pomodoro"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void lasAccionesAjaxDelWidgetNoRedirigen() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post(ruta + "/iniciar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(true))
                .andExpect(jsonPath("$.segundosRestantes").value(1500));

        mockMvc.perform(post(ruta + "/pausar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(false));

        mockMvc.perform(post(ruta + "/finalizar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundosRestantes").value(1500));
    }

    @Test
    public void tickIndicaCuandoCambiaDeSesion() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        PomodoroTimer temporizador = new PomodoroTimer();
        temporizador.iniciar();
        for (int i = 0; i < 1499; i++) {
            temporizador.tick();
        }
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cambioSesion").value(true))
                .andExpect(jsonPath("$.periodo").value("DESCANSO_CORTO"))
                .andExpect(jsonPath("$.mensajeSesion").value(
                        "Periodo de trabajo terminado. Es hora de descansar."));
    }

    @Test
    public void tickSinCompletarPeriodoNoInformaCambioDeSesion() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        PomodoroTimer temporizador = new PomodoroTimer();
        temporizador.iniciar();
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cambioSesion").value(false))
                .andExpect(jsonPath("$.periodo").value("TRABAJO"))
                .andExpect(jsonPath("$.segundosRestantes").value(1499));
    }

    @Test
    public void completarDescansoCortoNotificaVueltaAlTrabajo() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        PomodoroTimer temporizador = new PomodoroTimer();
        temporizador.completarPeriodo();
        temporizador.iniciar();
        for (int i = 0; i < 299; i++) {
            temporizador.tick();
        }
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cambioSesion").value(true))
                .andExpect(jsonPath("$.periodo").value("TRABAJO"))
                .andExpect(jsonPath("$.segundosRestantes").value(1500))
                .andExpect(jsonPath("$.mensajeSesion").value(
                        "Descanso terminado. Es hora de volver al trabajo."));
    }

    @Test
    public void tickPausadoNoModificaElTemporizadorNiInformaCambio() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        PomodoroTimer temporizador = new PomodoroTimer();
        temporizador.iniciar();
        temporizador.tick();
        temporizador.pausar();
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(false))
                .andExpect(jsonPath("$.cambioSesion").value(false))
                .andExpect(jsonPath("$.segundosRestantes").value(1499));
    }

    @Test
    public void cuartoPeriodoDeTrabajoOfreceDescansoLargo() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        PomodoroTimer temporizador = new PomodoroTimer();
        for (int i = 0; i < 4; i++) {
            temporizador.completarPeriodo();
            if (i < 3) {
                temporizador.completarPeriodo();
            }
        }
        temporizador.iniciar();
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value("DESCANSO_LARGO"))
                .andExpect(jsonPath("$.segundosRestantes").value(899))
                .andExpect(jsonPath("$.cambioSesion").value(false));
    }

    @Test
    public void sinUsuarioLogeadoNoPermiteAbrirNiControlarElTemporizador() throws Exception {
        mockMvc.perform(get("/pomodoro"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/pomodoro/iniciar")
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void reanudarUnaSesionPausadaContinuaLaCuentaAtras() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post(ruta + "/iniciar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk());

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk());

        mockMvc.perform(post(ruta + "/pausar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(false));

        mockMvc.perform(post(ruta + "/reanudar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(true));

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundosRestantes").value(1498));
    }

    @Test
    public void finalizarDescansoLargoVuelveATrabajoSinAlterarSesionesCompletadas() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        PomodoroTimer temporizador = new PomodoroTimer();
        for (int i = 0; i < 4; i++) {
            temporizador.completarPeriodo();
            if (i < 3) {
                temporizador.completarPeriodo();
            }
        }
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(post(ruta + "/finalizar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value("DESCANSO_LARGO"))
                .andExpect(jsonPath("$.segundosRestantes").value(900))
                .andExpect(jsonPath("$.sesionesCompletadas").value(4))
                .andExpect(jsonPath("$.enMarcha").value(false));

        temporizador.completarPeriodo();
        session.setAttribute("pomodoroTimer", temporizador);

        mockMvc.perform(get(ruta).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("25:00")))
                .andExpect(content().string(containsString("Sesiones completadas: 4")));
    }

    @Test
    public void pausarOcultaElWidgetPeroMantieneLaPestañaPomodoro() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post(ruta + "/iniciar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk());

        mockMvc.perform(post(ruta + "/pausar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(false));

        mockMvc.perform(get("/about").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/usuarios/" + usuario.getId() + "/pomodoro\"")))
                .andExpect(content().string(not(containsString("class=\"td-pomodoro-widget\""))));
    }

    @Test
    public void finalizarPeriodoDeTrabajoNoCuentaSesionCompletada() throws Exception {
        UsuarioData usuario = registrarUsuario();
        String ruta = "/usuarios/" + usuario.getId() + "/pomodoro";
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post(ruta + "/iniciar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk());

        mockMvc.perform(post(ruta + "/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk());

        mockMvc.perform(post(ruta + "/finalizar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value("TRABAJO"))
                .andExpect(jsonPath("$.segundosRestantes").value(1500))
                .andExpect(jsonPath("$.sesionesCompletadas").value(0))
                .andExpect(jsonPath("$.enMarcha").value(false));
    }

    @Test
    public void rutaPomodoroSinUsuarioEnURLDevuelveEstadoAjax() throws Exception {
        UsuarioData usuario = registrarUsuario();
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/pomodoro/iniciar")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enMarcha").value(true))
                .andExpect(jsonPath("$.segundosRestantes").value(1500));

        mockMvc.perform(post("/pomodoro/tick")
                        .session(session)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cambioSesion").value(false))
                .andExpect(jsonPath("$.segundosRestantes").value(1499));

        mockMvc.perform(get("/pomodoro").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("24:59")))
                .andExpect(content().string(containsString("Sesiones completadas: 0")));
    }
}
