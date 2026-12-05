package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Tests web de la vista de calendario y de la fecha límite de las tareas
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CalendarioTareasWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private UsuarioService usuarioService;

    // Moqueamos el managerUserSession para poder moquear el usuario logeado
    @MockBean
    private ManagerUserSession managerUserSession;

    private Long registrarUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private String urlCalendario(Long usuarioId) {
        return "/usuarios/" + usuarioId + "/tareas/calendario";
    }

    // Título del mes tal y como lo muestra la vista, p. ej. "Diciembre 2026"
    private String tituloMes(YearMonth mes) {
        String nombre = mes.getMonth().getDisplayName(TextStyle.FULL, new Locale("es", "ES"));
        return nombre.substring(0, 1).toUpperCase() + nombre.substring(1) + " " + mes.getYear();
    }

    @Test
    public void crearTareaConFechaLimiteLaGuardaYLaMuestraEnLaDescripcion() throws Exception {
        // GIVEN: un usuario logeado
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN: crea una tarea indicando una fecha límite desde el formulario
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Entregar práctica")
                        .param("estado", "Pendiente")
                        .param("fechaLimite", "2026-12-15"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/usuarios/" + usuarioId + "/tareas"));

        // THEN: la fecha se guarda en la BD y aparece en la descripción de la tarea
        TareaData tarea = tareaService.buscarTareaPorTitulo(usuarioId, "Entregar práctica");
        assertThat(tarea.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 15));

        this.mockMvc.perform(get("/tareas/" + tarea.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Fecha límite"),
                        containsString("15/12/2026"))));
    }

    @Test
    public void formularioDeEdicionMuestraLaFechaLimiteActual() throws Exception {
        // GIVEN: un usuario con una tarea con fecha límite
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: el formulario de edición tiene el campo de fecha relleno con su valor
        this.mockMvc.perform(get("/tareas/" + tarea.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("type=\"date\""),
                        containsString("value=\"2026-12-15\""))));
    }

    @Test
    public void calendarioMuestraLaTareaEnElDiaDeSuFechaLimite() throws Exception {
        // GIVEN: un usuario con una tarea en diciembre y otra en enero
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        TareaData diciembre = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2026, 12, 15));
        tareaService.nuevaTareaUsuario(usuarioId, "Preparar examen",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2027, 1, 10));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: el calendario de diciembre muestra solo la tarea de diciembre,
        // en el día 15 y enlazando a su descripción
        this.mockMvc.perform(get(urlCalendario(usuarioId)).param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Diciembre 2026"),
                        containsString("data-fecha=\"2026-12-15\""),
                        containsString("Entregar práctica"),
                        containsString("href=\"/tareas/" + diciembre.getId() + "?origen=calendario&amp;mes=2026-12\""),
                        not(containsString("Preparar examen")))));
    }

    @Test
    public void editarLaFechaLimiteDesplazaLaTareaEnElCalendario() throws Exception {
        // GIVEN: un usuario con una tarea con fecha límite en diciembre
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN: la edita y le pone una fecha de enero
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Entregar práctica")
                        .param("estado", "Pendiente")
                        .param("fechaLimite", "2027-01-10"))
                .andExpect(status().is3xxRedirection());

        // THEN: la tarea desaparece de diciembre y aparece el día 10 de enero
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite()).isEqualTo(LocalDate.of(2027, 1, 10));
        this.mockMvc.perform(get(urlCalendario(usuarioId)).param("mes", "2026-12"))
                .andExpect(content().string(not(containsString("Entregar práctica"))));
        this.mockMvc.perform(get(urlCalendario(usuarioId)).param("mes", "2027-01"))
                .andExpect(content().string(allOf(
                        containsString("Enero 2027"),
                        containsString("Entregar práctica"))));
    }

    @Test
    public void editarSinEnviarFechaLaConservaYEnviarlaVaciaLaElimina() throws Exception {
        // GIVEN: un usuario con una tarea con fecha límite
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN: se edita sin enviar el campo de fecha
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Entregar práctica final"))
                .andExpect(status().is3xxRedirection());

        // THEN: la fecha se conserva
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 15));

        // WHEN: se edita enviando el campo de fecha vacío
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Entregar práctica final")
                        .param("fechaLimite", ""))
                .andExpect(status().is3xxRedirection());

        // THEN: la tarea se queda sin fecha
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite()).isNull();
    }

    @Test
    public void calendarioPermiteNavegarEntreMeses() throws Exception {
        // GIVEN: un usuario logeado
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        String url = urlCalendario(usuarioId);

        // WHEN, THEN: en diciembre de 2026 hay enlaces a noviembre, a enero y al mes actual
        this.mockMvc.perform(get(url).param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Diciembre 2026"),
                        containsString("href=\"" + url + "?mes=2026-11\""),
                        containsString("href=\"" + url + "?mes=2027-01\""),
                        containsString("id=\"btnMesActual\""))));

        // WHEN, THEN: el cambio de año funciona en ambos sentidos
        this.mockMvc.perform(get(url).param("mes", "2027-01"))
                .andExpect(content().string(allOf(
                        containsString("Enero 2027"),
                        containsString("href=\"" + url + "?mes=2026-12\""),
                        containsString("href=\"" + url + "?mes=2027-02\""))));
    }

    @Test
    public void calendarioSinMesOConMesInvalidoMuestraElMesActualYMarcaHoy() throws Exception {
        // GIVEN: un usuario logeado
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        String mesActual = tituloMes(YearMonth.now());

        // WHEN, THEN: sin parámetro se muestra el mes actual con el día de hoy resaltado
        this.mockMvc.perform(get(urlCalendario(usuarioId)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString(mesActual),
                        containsString("td-cal-hoy"))));

        // WHEN, THEN: un mes con formato incorrecto no provoca error y muestra el mes actual
        this.mockMvc.perform(get(urlCalendario(usuarioId)).param("mes", "no-es-un-mes"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(mesActual)));
    }

    @Test
    public void calendarioIncluyeTareasDeEquipoEnlazandoAlEquipo() throws Exception {
        // GIVEN: un usuario propietario de un equipo con una tarea de equipo con fecha
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        EquipoData equipo = equipoService.crearEquipo("Equipo MADS", usuarioId);
        tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Reunión de sprint",
                "Pendiente", "Baja", "Medium", 45, usuarioId, LocalDate.of(2026, 12, 18));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: la tarea aparece diferenciada como tarea de equipo y enlaza a las tareas del equipo
        this.mockMvc.perform(get(urlCalendario(usuarioId)).param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Reunión de sprint"),
                        containsString("td-cal-tarea-equipo"),
                        containsString("Equipo Equipo MADS"),
                        containsString("href=\"/equipos/" + equipo.getId() + "/tareas\""))));
    }

    @Test
    public void tareasSinFechaNoProvocanErroresYSeListanAparte() throws Exception {
        // GIVEN: un usuario con tareas sin fecha límite
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche", "Pendiente", "Trivial", "Low", 0);
        tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI", "Pendiente", "Trivial", "Low", 0);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: el calendario carga, indica que el mes no tiene tareas con fecha
        // y muestra las tareas en el apartado de tareas sin fecha
        this.mockMvc.perform(get(urlCalendario(usuarioId)).param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No hay tareas con fecha límite en este mes."),
                        containsString("Tareas sin fecha"),
                        containsString("Lavar coche"),
                        containsString("Renovar DNI"))));
    }

    @Test
    public void detalleAbiertoDesdeElCalendarioPermiteVolverAlCalendario() throws Exception {
        // GIVEN: un usuario con una tarea con fecha límite
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: abierta desde el calendario, la descripción enlaza de vuelta al mes
        // y mantiene el origen al ir a editar
        this.mockMvc.perform(get("/tareas/" + tarea.getId())
                        .param("origen", "calendario")
                        .param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Volver al calendario"),
                        containsString("href=\"" + urlCalendario(usuarioId) + "?mes=2026-12\""),
                        containsString("href=\"/tareas/" + tarea.getId() + "/editar?origen=calendario&amp;mes=2026-12\""),
                        not(containsString("Volver al listado")))));

        // WHEN, THEN: abierta desde el listado, la descripción sigue volviendo al listado
        this.mockMvc.perform(get("/tareas/" + tarea.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Volver al listado"),
                        not(containsString("Volver al calendario")))));
    }

    @Test
    public void editarDesdeElCalendarioRedirigeAlMesDeLaNuevaFecha() throws Exception {
        // GIVEN: un usuario con una tarea con fecha límite en diciembre
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, "Entregar práctica",
                "Pendiente", "Alta", "High", 60, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: el formulario abierto desde el calendario conserva el origen y vuelve al calendario
        this.mockMvc.perform(get("/tareas/" + tarea.getId() + "/editar")
                        .param("origen", "calendario")
                        .param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("name=\"origen\" value=\"calendario\""),
                        containsString("name=\"mes\" value=\"2026-12\""),
                        containsString("Volver al calendario"))));

        // WHEN: se guarda la tarea con una fecha de enero
        // THEN: se redirige al calendario del mes de la nueva fecha
        this.mockMvc.perform(post("/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Entregar práctica")
                        .param("fechaLimite", "2027-01-10")
                        .param("origen", "calendario")
                        .param("mes", "2026-12"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(urlCalendario(usuarioId) + "?mes=2027-01"))
                .andExpect(flash().attribute("mensaje", "Tarea modificada correctamente"));
    }

    @Test
    public void crearYEditarTareaDeEquipoGuardaLaFechaLimite() throws Exception {
        // GIVEN: el propietario de un equipo logeado
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        EquipoData equipo = equipoService.crearEquipo("Equipo MADS", usuarioId);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN: crea una tarea de equipo con fecha límite
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/nueva")
                        .param("titulo", "Reunión de sprint")
                        .param("fechaLimite", "2026-12-18"))
                .andExpect(status().is3xxRedirection());

        // THEN: la fecha se guarda
        TareaData tarea = tareaService.tareasEquipo(equipo.getId(), usuarioId).get(0);
        assertThat(tarea.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 18));

        // WHEN: la modifica con otra fecha
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/" + tarea.getId() + "/editar")
                        .param("titulo", "Reunión de sprint")
                        .param("fechaLimite", "2026-12-22"))
                .andExpect(status().is3xxRedirection());

        // THEN: la nueva fecha se guarda
        assertThat(tareaService.findById(tarea.getId()).getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 22));
    }

    @Test
    public void calendarioAccesibleDesdeLaNavegacionYElSelectorDeVista() throws Exception {
        // GIVEN: un usuario logeado
        Long usuarioId = registrarUsuario("user@ua", "Usuario calendario");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // WHEN, THEN: el listado de tareas enlaza al calendario desde la barra lateral y el selector de vista
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"" + urlCalendario(usuarioId) + "\">Calendario</a>"),
                        containsString("id=\"btnVistaCalendario\""))));
    }

    @Test
    public void usuarioNoPuedeVerElCalendarioDeOtroUsuario() throws Exception {
        // GIVEN: dos usuarios, logeado el segundo
        Long propietarioId = registrarUsuario("user@ua", "Usuario calendario");
        Long otroId = registrarUsuario("otro@ua", "Otro usuario");
        when(managerUserSession.usuarioLogeado()).thenReturn(otroId);

        // WHEN, THEN: no puede acceder al calendario del primero
        this.mockMvc.perform(get(urlCalendario(propietarioId)))
                .andExpect(status().isUnauthorized());
    }
}
